package com.solarwatch.bmspro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Output
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.sync.RemoteFreshnessEvaluator
import com.solarwatch.bmspro.sync.RemoteFreshnessInfo
import com.solarwatch.bmspro.sync.RemoteGatewayHealth
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.BatteryCycleDisplayState
import com.solarwatch.bmspro.ui.BatteryCycleStatusKind
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hero Live Energy Flow & Modern Battery Centerpiece for the main Dashboard Overview.
 *
 * Strictly driven by genuine JK BMS telemetry via [RemoteTelemetryFrame]:
 * - Shows Charge Input (MOSFET) <-> Central Animated Battery <-> Load Output (MOSFET).
 * - Never invents Solar, Grid, or Inverter measurements that are absent from telemetry.
 * - Infinite directional particle/wave animations run ONLY when genuinely charging or
 *   discharging on live telemetry to conserve Android CPU and battery.
 */
@Composable
fun LiveEnergyFlowHeroCard(
    telemetry: RemoteTelemetryFrame?,
    gatewayHealth: RemoteGatewayHealth,
    freshness: RemoteFreshnessInfo,
    rtdbConnected: Boolean,
    cycleDisplay: BatteryCycleDisplayState,
    serverNowMs: Long,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val obsidianTop = if (isDark) Color(0xFF0C141D) else p.surface
    val obsidianBottom = if (isDark) Color(0xFF060B11) else p.inset
    val recessedBg = if (isDark) Color(0xFF050A10) else p.inset
    val hairline = if (isDark) Color(0xFF1D2B3A) else p.border

    val emerald = if (isDark) Color(0xFF10B981) else Color(0xFF059669)
    val emeraldBright = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val cyan = if (isDark) Color(0xFF06B6D4) else Color(0xFF0891B2)
    val cyanBright = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490)
    val amber = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val danger = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626)

    val flowState = EnergyAnalyticsEvaluator.resolveFlowState(
        telemetry = telemetry,
        gatewayOnline = gatewayHealth.isOnline,
        freshnessState = freshness.state
    )
    val isCharging = flowState == EnergyFlowState.CHARGING
    val isDischarging = flowState == EnergyFlowState.DISCHARGING
    val isOffline = !gatewayHealth.isOnline || freshness.state == TelemetryFreshnessState.DISCONNECTED
    val isStale = !isOffline && freshness.state == TelemetryFreshnessState.STALE
    val isLive = freshness.state == TelemetryFreshnessState.LIVE_DATA && gatewayHealth.isOnline
    val hasFault = (telemetry?.alarmCount ?: 0) > 0
    val socInt = telemetry?.socPercent?.roundToInt()?.coerceIn(0, 100)

    val stateAccent by animateColorAsState(
        targetValue = when {
            hasFault -> danger
            isOffline -> p.textMuted
            isStale -> amber
            isCharging -> emeraldBright
            isDischarging -> cyanBright
            else -> cyan
        },
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "heroStateAccent"
    )

    val cardBorder = when {
        hasFault -> danger.copy(alpha = 0.7f)
        isLive && isCharging -> emerald.copy(alpha = 0.45f)
        isLive && isDischarging -> cyan.copy(alpha = 0.45f)
        isStale -> amber.copy(alpha = 0.50f)
        else -> hairline
    }

    // Run continuous energy particles ONLY during active live charging or discharging.
    val animateFlow = isLive && (isCharging || isDischarging)
    val flowPhase = if (animateFlow) {
        val inf = rememberInfiniteTransition(label = "live_energy_flow_hero")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "flow_hero_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val lastTimestampText = remember(telemetry?.updatedAtMs) {
        telemetry?.updatedAtMs?.takeIf { it > 0L }?.let {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it))
        } ?: "--:--:--"
    }
    val ageText = remember(telemetry?.updatedAtMs, serverNowMs / 5000L) {
        telemetry?.updatedAtMs?.takeIf { it > 0L }?.let { ts ->
            val ageMs = (serverNowMs - ts).coerceAtLeast(0L)
            "${RemoteFreshnessEvaluator.formatAge(ageMs)} ago"
        } ?: "No timestamp"
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(obsidianTop, obsidianBottom)))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // 1. Live Experience Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        val liveBadgeColor = when {
                            isLive -> emeraldBright
                            isStale -> amber
                            freshness.state == TelemetryFreshnessState.WAITING -> cyanBright
                            else -> p.textMuted
                        }
                        val liveBadgeText = when {
                            isLive -> "LIVE"
                            isStale -> "STALE"
                            freshness.state == TelemetryFreshnessState.WAITING -> "WAIT"
                            else -> "OFFLINE"
                        }
                        HeroPillBadge(
                            text = liveBadgeText,
                            color = liveBadgeColor,
                            leadingDot = true
                        )
                        Column {
                            Text(
                                text = "Live Energy Flow",
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$lastTimestampText · $ageText",
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (rtdbConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = if (rtdbConnected) "Cloud connected" else "Cloud offline",
                            tint = if (rtdbConnected) emeraldBright else p.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        HeroPillBadge(
                            text = when {
                                hasFault -> "${telemetry?.alarmCount} FAULT"
                                isCharging -> "CHG"
                                isDischarging -> "DSG"
                                socInt != null -> "IDLE"
                                else -> "--"
                            },
                            color = stateAccent
                        )
                    }
                }

                // Stale / Offline Warning Strip
                AnimatedVisibility(
                    visible = isStale || isOffline,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val warnColor = if (isStale) amber else danger
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(warnColor.copy(alpha = if (isDark) 0.12f else 0.09f))
                            .border(1.dp, warnColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (isStale) Icons.Rounded.Schedule else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = warnColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isStale) {
                                "Stale telemetry (${freshness.label}) — animations paused until a fresh packet arrives."
                            } else {
                                "Gateway offline — ${gatewayHealth.bmsLinkLabel}. Values reflect last received packet."
                            },
                            color = warnColor,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Central Interactive Energy Flow Diagram (Charge <-> Battery Core <-> Load)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val compact = maxWidth < 330.dp
                    val batteryWidth = if (compact) 86.dp else 104.dp
                    val batteryHeight = if (compact) 142.dp else 164.dp
                    val conduitWidth = if (compact) 28.dp else 40.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(recessedBg)
                            .border(1.dp, hairline, RoundedCornerShape(18.dp))
                            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // LEFT NODE: Charge Input (MOSFET)
                            FlowEndpointNode(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Bolt,
                                title = "CHARGE",
                                powerText = when {
                                    isCharging && telemetry != null -> String.format(Locale.US, "%.0f W", abs(telemetry.packPowerW))
                                    telemetry?.chargeMosfetOn == true -> "MOS ON"
                                    telemetry?.chargeMosfetOn == false -> "MOS OFF"
                                    else -> "--"
                                },
                                detailText = when {
                                    isCharging && telemetry != null -> String.format(Locale.US, "+%.1f A", telemetry.packCurrentA)
                                    telemetry?.chargeMosfetOn == true -> "Ready"
                                    telemetry?.chargeMosfetOn == false -> "Blocked"
                                    else -> "Waiting"
                                },
                                accent = when {
                                    isCharging -> emeraldBright
                                    telemetry?.chargeMosfetOn == false -> danger
                                    telemetry?.chargeMosfetOn == true -> emerald.copy(alpha = 0.8f)
                                    else -> p.textMuted
                                },
                                active = isCharging,
                                recessedBg = if (isDark) Color(0xFF0A121A) else p.surface,
                                hairline = hairline,
                                textPrimary = p.textPrimary,
                                textMuted = p.textMuted,
                                compact = compact
                            )

                            // LEFT CONDUIT: Charge -> Battery
                            EnergyFlowConduit(
                                modifier = Modifier
                                    .width(conduitWidth)
                                    .height(26.dp),
                                active = isCharging && isLive,
                                flowRight = true,
                                phase = flowPhase.value,
                                activeColor = emeraldBright,
                                idleColor = hairline
                            )

                            // CENTERPIECE: Prominent Animated Battery Core
                            ModernHeroBatteryGraphic(
                                socPercent = socInt,
                                flowState = flowState,
                                hasFault = hasFault,
                                isOffline = isOffline,
                                isStale = isStale,
                                phase = flowPhase.value,
                                emerald = emerald,
                                emeraldBright = emeraldBright,
                                cyan = cyan,
                                cyanBright = cyanBright,
                                amber = amber,
                                danger = danger,
                                isDark = isDark,
                                modifier = Modifier.size(width = batteryWidth, height = batteryHeight)
                            )

                            // RIGHT CONDUIT: Battery -> Load
                            EnergyFlowConduit(
                                modifier = Modifier
                                    .width(conduitWidth)
                                    .height(26.dp),
                                active = isDischarging && isLive,
                                flowRight = true,
                                phase = flowPhase.value,
                                activeColor = cyanBright,
                                idleColor = hairline
                            )

                            // RIGHT NODE: Load Output (MOSFET)
                            FlowEndpointNode(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Output,
                                title = "LOAD",
                                powerText = when {
                                    isDischarging && telemetry != null -> String.format(Locale.US, "%.0f W", abs(telemetry.packPowerW))
                                    telemetry?.dischargeMosfetOn == true -> "MOS ON"
                                    telemetry?.dischargeMosfetOn == false -> "MOS OFF"
                                    else -> "--"
                                },
                                detailText = when {
                                    isDischarging && telemetry != null -> String.format(Locale.US, "%.1f A", telemetry.packCurrentA)
                                    telemetry?.dischargeMosfetOn == true -> "Ready"
                                    telemetry?.dischargeMosfetOn == false -> "Blocked"
                                    else -> "Waiting"
                                },
                                accent = when {
                                    isDischarging -> cyanBright
                                    telemetry?.dischargeMosfetOn == false -> danger
                                    telemetry?.dischargeMosfetOn == true -> cyan.copy(alpha = 0.8f)
                                    else -> p.textMuted
                                },
                                active = isDischarging,
                                recessedBg = if (isDark) Color(0xFF0A121A) else p.surface,
                                hairline = hairline,
                                textPrimary = p.textPrimary,
                                textMuted = p.textMuted,
                                compact = compact
                            )
                        }

                        // Operating state caption & honest source note
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    hasFault -> Icons.Rounded.WarningAmber
                                    isCharging -> Icons.Rounded.BatteryChargingFull
                                    isDischarging -> Icons.Rounded.Power
                                    else -> Icons.Rounded.Shield
                                },
                                contentDescription = null,
                                tint = stateAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = when {
                                    hasFault -> "Protection fault active · ${telemetry?.alarmCount} alarm(s)"
                                    isCharging -> "Charging battery core · ${telemetry?.packPowerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--"}"
                                    isDischarging -> "Supplying load · ${telemetry?.packPowerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--"}"
                                    flowState == EnergyFlowState.IDLE -> "Standby / Idle · minimal current flow"
                                    else -> "Awaiting live JK BMS telemetry"
                                },
                                color = stateAccent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "JK BMS charge & discharge paths only · No solar/grid/inverter sensors reported",
                            color = p.textMuted.copy(alpha = 0.82f),
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }

                // 3. Primary Real-Time Telemetry KPIs (V / A / W / SOC)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroTelemetryTile(
                        modifier = Modifier.weight(1f),
                        label = "VOLTAGE",
                        value = telemetry?.let { String.format(Locale.US, "%.2f V", it.packVoltageV) } ?: "--",
                        accent = cyanBright,
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                    HeroTelemetryTile(
                        modifier = Modifier.weight(1f),
                        label = "CURRENT",
                        value = telemetry?.let {
                            val sign = if (it.packCurrentA > 0) "+" else ""
                            String.format(Locale.US, "%s%.2f A", sign, it.packCurrentA)
                        } ?: "--",
                        accent = when {
                            isCharging -> emeraldBright
                            isDischarging -> cyanBright
                            else -> p.textPrimary
                        },
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                    HeroTelemetryTile(
                        modifier = Modifier.weight(1f),
                        label = "POWER",
                        value = telemetry?.let { String.format(Locale.US, "%.0f W", abs(it.packPowerW)) } ?: "--",
                        accent = stateAccent,
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                }

                // 4. Secondary Pack Metrics (Temp, SOH, Capacity, Spread, Cycles)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroCompactStatTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.DeviceThermostat,
                        label = "BATT TEMP",
                        value = telemetry?.batteryTemp1C?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                        accent = emeraldBright,
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                    HeroCompactStatTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.HealthAndSafety,
                        label = "SOH (BMS)",
                        value = telemetry?.sohPercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
                            ?.let { "${it.roundToInt()}%" } ?: "N/A",
                        accent = if (telemetry?.sohPercent != null) emeraldBright else p.textMuted,
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                    HeroCompactStatTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Shield,
                        label = "MOS TEMP",
                        value = telemetry?.mosfetTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                        accent = amber,
                        bg = recessedBg,
                        border = hairline,
                        labelColor = p.textMuted
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(recessedBg)
                        .border(1.dp, hairline, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val remCap = if (telemetry?.remainingCapacityAh != null) {
                        val nom = telemetry.nominalCapacityAh?.roundToInt()?.let { "/${it}Ah" } ?: " Ah"
                        String.format(Locale.US, "%.1f%s", telemetry.remainingCapacityAh, nom)
                    } else {
                        "--"
                    }
                    val spread = telemetry?.cellDiffMv?.let { "${it.roundToInt()} mV" } ?: "--"
                    val cycleLabel = when (cycleDisplay.statusKind) {
                        BatteryCycleStatusKind.ACTUAL_LIVE -> cycleDisplay.valueText
                        BatteryCycleStatusKind.LAST_KNOWN -> "${cycleDisplay.valueText}*"
                        else -> cycleDisplay.valueText
                    }

                    Text(
                        text = "CAP $remCap",
                        color = p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Δ $spread",
                        color = if ((telemetry?.cellDiffMv ?: 0.0) > 50.0) amber else cyanBright,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "CYC $cycleLabel",
                        color = p.textSecondaryOrPrimary(p.textPrimary),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun com.solarwatch.bmspro.ui.theme.GigaPowerPalette.textSecondaryOrPrimary(fallback: Color): Color =
    if (isDark) Color(0xFFCBD5E1) else fallback

@Composable
private fun ModernHeroBatteryGraphic(
    socPercent: Int?,
    flowState: EnergyFlowState,
    hasFault: Boolean,
    isOffline: Boolean,
    isStale: Boolean,
    phase: Float,
    emerald: Color,
    emeraldBright: Color,
    cyan: Color,
    cyanBright: Color,
    amber: Color,
    danger: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val hasValidSoc = socPercent != null && socPercent in 0..100
    val targetFraction = if (hasValidSoc) (socPercent!!.coerceIn(0, 100) / 100f) else 0f
    val animatedFill by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "heroBatteryFill"
    )
    val isCharging = flowState == EnergyFlowState.CHARGING && !isOffline && !isStale
    val isDischarging = flowState == EnergyFlowState.DISCHARGING && !isOffline && !isStale
    val animateParticles = hasValidSoc && (isCharging || isDischarging)

    val dynamicFillTop = when {
        !hasValidSoc -> Color(0xFF334155)
        isOffline -> Color(0xFF475569)
        isStale -> amber.copy(alpha = 0.72f)
        hasFault -> danger
        isCharging -> emeraldBright
        isDischarging -> cyanBright
        else -> SocGaugeColor.argbForSoc(socPercent!!.toDouble())?.let { Color(it) } ?: cyan
    }
    val dynamicFillBottom = when {
        !hasValidSoc || isOffline -> Color(0xFF1E293B)
        isStale -> Color(0xFF78350F)
        hasFault -> Color(0xFF7F1D1D)
        isCharging -> emerald.copy(alpha = 0.85f)
        isDischarging -> cyan.copy(alpha = 0.75f)
        else -> dynamicFillTop.copy(alpha = 0.68f)
    }
    val rimGlow = when {
        hasFault -> danger
        isOffline -> Color(0xFF475569)
        isStale -> amber
        isCharging -> emeraldBright
        isDischarging -> cyanBright
        else -> cyan.copy(alpha = 0.75f)
    }
    val chamberBg = if (isDark) Color(0xFF060E16) else Color(0xFF0F172A)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft ambient halo glow behind battery core
            if (hasValidSoc && !isOffline) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(rimGlow.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.54f),
                        radius = w * 0.75f
                    ),
                    topLeft = Offset(-w * 0.1f, h * 0.1f),
                    size = Size(w * 1.2f, h * 0.9f)
                )
            }

            // Machined top terminal cap
            val capW = w * 0.42f
            val capH = 9.dp.toPx()
            val capLeft = (w - capW) * 0.5f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF334155), Color(0xFF0F172A)),
                    startX = capLeft,
                    endX = capLeft + capW
                ),
                topLeft = Offset(capLeft, 1.dp.toPx()),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Outer battery casing
            val bodyTop = capH + 2.dp.toPx()
            val bodyLeft = 5.dp.toPx()
            val bodyW = w - bodyLeft * 2f
            val bodyH = h - bodyTop - 3.dp.toPx()
            val outerCorner = CornerRadius(16.dp.toPx(), 16.dp.toPx())

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0B1117)),
                    startX = bodyLeft,
                    endX = bodyLeft + bodyW
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = outerCorner
            )
            drawRoundRect(
                color = rimGlow.copy(alpha = 0.8f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = outerCorner,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Dark glass inner chamber
            val pad = 5.dp.toPx()
            val cLeft = bodyLeft + pad
            val cTop = bodyTop + pad
            val cW = (bodyW - pad * 2f).coerceAtLeast(1f)
            val cH = (bodyH - pad * 2f).coerceAtLeast(1f)
            val innerCorner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
            drawRoundRect(
                color = chamberBg,
                topLeft = Offset(cLeft, cTop),
                size = Size(cW, cH),
                cornerRadius = innerCorner
            )

            // Liquid SOC Fill with meniscus wave & directional energy particles
            if (hasValidSoc && animatedFill > 0.01f) {
                val fillH = (cH * animatedFill).coerceIn(6.dp.toPx(), cH)
                val fillTop = cTop + cH - fillH
                val waveAmp = if (animateParticles) 3.dp.toPx() else 0f

                val path = Path().apply {
                    moveTo(cLeft, cTop + cH)
                    lineTo(cLeft, fillTop)
                    val segs = 16
                    for (i in 0..segs) {
                        val u = i.toFloat() / segs.toFloat()
                        val x = cLeft + cW * u
                        val wave = if (waveAmp > 0f) {
                            sin((u * 2.0 * PI) + (phase * 2.0 * PI)).toFloat() * waveAmp
                        } else 0f
                        val y = (fillTop + wave).coerceIn(cTop, cTop + cH)
                        lineTo(x, y)
                    }
                    lineTo(cLeft + cW, cTop + cH)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(dynamicFillTop, dynamicFillBottom),
                        startY = fillTop,
                        endY = cTop + cH
                    )
                )

                // Specular meniscus edge highlight
                drawLine(
                    color = Color.White.copy(alpha = 0.52f),
                    start = Offset(cLeft + 4.dp.toPx(), fillTop.coerceIn(cTop + 2.dp.toPx(), cTop + cH - 2.dp.toPx())),
                    end = Offset(cLeft + cW - 4.dp.toPx(), fillTop.coerceIn(cTop + 2.dp.toPx(), cTop + cH - 2.dp.toPx())),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Rising (charge) / falling (discharge) energy particles
                if (animateParticles) {
                    val count = 6
                    for (i in 0 until count) {
                        val seed = (i * 0.17f + phase) % 1f
                        val travel = if (isCharging) (1f - seed) else seed
                        val py = fillTop + 5.dp.toPx() + travel * (fillH - 10.dp.toPx()).coerceAtLeast(1f)
                        val px = cLeft + cW * (0.20f + (i % 3) * 0.30f) +
                            sin((phase * 2.0 * PI) + i * 1.1).toFloat() * 3.dp.toPx()
                        val alpha = (sin(seed * PI).toFloat() * 0.78f).coerceIn(0f, 0.85f)
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = (2.0f + (i % 2) * 0.9f).dp.toPx() * 0.7f,
                            center = Offset(px.coerceIn(cLeft + 4.dp.toPx(), cLeft + cW - 4.dp.toPx()), py)
                        )
                    }
                }
            }

            // 20% horizontal measurement ticks
            for (step in 1..4) {
                val ty = cTop + cH * (step / 5f)
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(cLeft + 5.dp.toPx(), ty),
                    end = Offset(cLeft + cW - 5.dp.toPx(), ty),
                    strokeWidth = 1f
                )
            }

            // Subtle glass rail highlight
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(cLeft + 6.dp.toPx(), cTop + 8.dp.toPx()),
                end = Offset(cLeft + 6.dp.toPx(), cTop + cH - 8.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Crisp high-contrast SOC readout centered inside the battery core
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x9903070D))
                .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = socPercent?.let { "$it%" } ?: "--%",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                maxLines = 1
            )
            Text(
                text = when {
                    hasFault -> "FAULT"
                    isOffline -> "OFFLINE"
                    isStale -> "STALE"
                    isCharging -> "▲ CHG"
                    isDischarging -> "▼ DSG"
                    hasValidSoc -> "SOC"
                    else -> "WAIT"
                },
                color = when {
                    hasFault -> Color(0xFFFCA5A5)
                    isCharging -> Color(0xFF6EE7B7)
                    isDischarging -> Color(0xFF67E8F9)
                    isStale -> Color(0xFFFCD34D)
                    else -> Color(0xFFCBD5E1)
                },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                letterSpacing = 0.7.sp
            )
        }
    }
}

@Composable
private fun EnergyFlowConduit(
    modifier: Modifier,
    active: Boolean,
    flowRight: Boolean,
    phase: Float,
    activeColor: Color,
    idleColor: Color
) {
    Canvas(modifier = modifier) {
        val cy = size.height * 0.5f
        val lineColor = if (active) activeColor.copy(alpha = 0.55f) else idleColor.copy(alpha = 0.85f)
        drawLine(
            color = lineColor,
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = if (active) 2.5.dp.toPx() else 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
        if (active) {
            val particles = 2
            for (i in 0 until particles) {
                val p = (phase + i * 0.5f) % 1f
                val x = if (flowRight) p * size.width else (1f - p) * size.width
                val fade = sin(p * PI).toFloat().coerceIn(0.2f, 1f)
                drawCircle(
                    color = activeColor.copy(alpha = fade * 0.35f),
                    radius = 7.dp.toPx(),
                    center = Offset(x, cy)
                )
                drawCircle(
                    color = activeColor.copy(alpha = fade),
                    radius = 3.2.dp.toPx(),
                    center = Offset(x, cy)
                )
            }
        }
    }
}

@Composable
private fun FlowEndpointNode(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    powerText: String,
    detailText: String,
    accent: Color,
    active: Boolean,
    recessedBg: Color,
    hairline: Color,
    textPrimary: Color,
    textMuted: Color,
    compact: Boolean
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.11f) else recessedBg)
            .border(1.dp, if (active) accent.copy(alpha = 0.65f) else hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 26.dp else 30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(if (compact) 15.dp else 17.dp)
            )
        }
        Text(
            text = title,
            color = textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
        Text(
            text = powerText,
            color = if (active) accent else textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 11.sp else 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detailText,
            color = if (active) accent.copy(alpha = 0.85f) else textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroTelemetryTile(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    border: Color,
    labelColor: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(13.dp))
            .padding(horizontal = 9.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            color = labelColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroCompactStatTile(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    border: Color,
    labelColor: Color
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(11.dp))
            .padding(horizontal = 7.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = labelColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 7.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroPillBadge(
    text: String,
    color: Color,
    leadingDot: Boolean = false
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
    }
}
