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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.GigaPowerThemeId
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hero Live Energy Flow card for the main GIGAPOWERBMS Dashboard Overview.
 *
 * Visual design: Grid Tower (Charge MOS) -> Lithium Battery (SOC) -> Home Load (Load MOS)
 * on a premium soft blue-and-white energy surface with V / A / W cards below.
 *
 * Strictly driven by genuine JK BMS telemetry via [RemoteTelemetryFrame]:
 * - The Grid Tower and Home illustrations represent the JK BMS charge and discharge paths only.
 *   No solar, grid voltage, inverter output, or household load sensors are fabricated.
 * - Directional arrow and internal battery animations run ONLY while live telemetry confirms
 *   active charging or discharging; idle, stale, and offline states stop all flow motion.
 */
@Suppress("UNUSED_PARAMETER")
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

    val cardBg = p.surface
    val outerBorder = p.border
    val titleColor = p.textPrimary
    val subtitleColor = p.textMuted
    val mutedColor = p.textMuted

    val emeraldDeep = if (isDark) p.positive else Color(0xFF047857)
    val emeraldBright = if (isDark) Color(0xFF34D399) else Color(0xFF22C55E)
    val cyan = if (isDark) Color(0xFF38BDF8) else Color(0xFF0EA5E9)
    val cyanDeep = if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
    val tealValue = if (isDark) p.accent else Color(0xFF0E7490)
    val amber = p.warning
    val danger = p.danger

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

    val liveBadgeColor = when {
        isLive -> if (isDark) p.positive else Color(0xFF15803D)
        isStale -> amber
        freshness.state == TelemetryFreshnessState.WAITING -> cyanDeep
        else -> mutedColor
    }
    val liveBadgeBg = if (isDark) {
        liveBadgeColor.copy(alpha = 0.16f)
    } else {
        when {
            isLive -> Color(0xFFD8F7E6)
            isStale -> Color(0xFFFEF3C7)
            freshness.state == TelemetryFreshnessState.WAITING -> Color(0xFFE0F2FE)
            else -> Color(0xFFF1F5F9)
        }
    }
    val liveBadgeBorder = if (isDark) {
        liveBadgeColor.copy(alpha = 0.48f)
    } else {
        when {
            isLive -> Color(0xFF6EE7B7)
            isStale -> Color(0xFFFCD34D)
            freshness.state == TelemetryFreshnessState.WAITING -> Color(0xFF7DD3FC)
            else -> Color(0xFFCBD5E1)
        }
    }
    val liveBadgeText = when {
        isLive -> "LIVE"
        isStale -> "STALE"
        freshness.state == TelemetryFreshnessState.WAITING -> "WAIT"
        else -> "OFFLINE"
    }

    val stateAccent by animateColorAsState(
        targetValue = when {
            hasFault -> danger
            isOffline -> mutedColor
            isStale -> amber
            isCharging -> emeraldDeep
            isDischarging -> cyanDeep
            else -> tealValue
        },
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "liveFlowStateAccent"
    )

    val statusPillBg = if (isDark) {
        stateAccent.copy(alpha = 0.16f)
    } else {
        when {
            hasFault -> Color(0xFFFEE2E2)
            isOffline -> Color(0xFFF1F5F9)
            isStale -> Color(0xFFFEF3C7)
            isCharging -> Color(0xFFDCFCE7)
            else -> Color(0xFFE0F2FE)
        }
    }
    val statusPillBorder = if (isDark) {
        stateAccent.copy(alpha = 0.48f)
    } else {
        when {
            hasFault -> Color(0xFFFCA5A5)
            isOffline -> Color(0xFFCBD5E1)
            isStale -> Color(0xFFFCD34D)
            isCharging -> Color(0xFF6EE7B7)
            else -> Color(0xFF7DD3FC)
        }
    }
    val statusPillText = when {
        hasFault -> "${telemetry?.alarmCount} FAULT"
        isCharging -> "CHG"
        isDischarging -> "DSG"
        socInt != null -> "IDLE"
        else -> "--"
    }

    // Run continuous directional animations ONLY on live active charging or discharging.
    val animateFlow = isLive && (isCharging || isDischarging)
    val flowPhase = if (animateFlow) {
        val inf = rememberInfiniteTransition(label = "live_energy_flow_phase")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1550, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "flow_arrow_phase"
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

    val cardBorderColor = when {
        hasFault -> danger.copy(alpha = 0.55f)
        isStale -> amber.copy(alpha = 0.5f)
        else -> outerBorder
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 1.dp else 3.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Row: LIVE dot badge + Title/Timestamp + Cloud sync + Operating state pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(liveBadgeBg)
                            .border(1.5.dp, liveBadgeBorder, RoundedCornerShape(13.dp))
                            .semantics { contentDescription = "Telemetry status: $liveBadgeText" },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(liveBadgeColor)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Live Energy Flow",
                            color = titleColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = liveBadgeText,
                                color = liveBadgeColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.4.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "· $lastTimestampText · $ageText",
                                color = subtitleColor,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (rtdbConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = if (rtdbConnected) "Firebase cloud connected" else "Firebase cloud offline",
                        tint = if (rtdbConnected) emeraldDeep else mutedColor.copy(alpha = 0.65f),
                        modifier = Modifier.size(23.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusPillBg)
                            .border(1.4.dp, statusPillBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statusPillText,
                            color = stateAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 0.4.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // Stale / Offline Warning Strip (shown only when telemetry is stale or gateway offline)
            AnimatedVisibility(
                visible = isStale || isOffline,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val warnColor = if (isDark) {
                    if (isStale) amber else danger
                } else {
                    if (isStale) Color(0xFFB45309) else Color(0xFFB91C1C)
                }
                val warnBg = if (isDark) {
                    warnColor.copy(alpha = 0.14f)
                } else {
                    if (isStale) Color(0xFFFFFBEB) else Color(0xFFFEF2F2)
                }
                val warnBorder = if (isDark) {
                    warnColor.copy(alpha = 0.42f)
                } else {
                    if (isStale) Color(0xFFFCD34D) else Color(0xFFFCA5A5)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(warnBg)
                        .border(1.dp, warnBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isStale) Icons.Rounded.Schedule else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = warnColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isStale) {
                            "Stale telemetry (${freshness.label}) — flow animations paused until fresh data arrives."
                        } else {
                            "Gateway offline — ${gatewayHealth.bmsLinkLabel}. Values reflect last received packet."
                        },
                        color = warnColor,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. Theme-Adaptive Visualization Surface
            val vizBorder = if (isDark) p.border else Color(0xFFC8E0F4)
            val vizTop = if (isDark) p.inset else Color(0xFFD9EEFF)
            val vizMid = if (isDark) p.canvas else Color(0xFFEAF5FF)
            val vizBottom = if (isDark) p.inset else Color(0xFFF3F9FF)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, vizBorder, RoundedCornerShape(22.dp))
            ) {
                val compact = maxWidth < 330.dp
                val batteryWidth = if (compact) 92.dp else 108.dp
                val batteryHeight = if (compact) 152.dp else 174.dp
                val arrowWidth = if (compact) 26.dp else 32.dp
                val nodeHeight = if (compact) 128.dp else 142.dp

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(vizTop, vizMid, vizBottom)
                            )
                        )
                ) {
                    // Ambient theme-aware glow beneath the central battery
                    val glowPrimary = when {
                        hasFault -> danger.copy(alpha = if (isDark) 0.22f else 0.24f)
                        isDark -> p.positive.copy(alpha = 0.16f)
                        else -> Color(0x4234D399)
                    }
                    val glowSecondary = when {
                        isDark -> p.accent.copy(alpha = 0.12f)
                        else -> Color(0x1838BDF8)
                    }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glowPrimary,
                                    glowSecondary,
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.42f),
                                radius = size.width * 0.42f
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.width * 0.42f
                        )
                        // Subtle glowing floor arc beneath battery base
                        val arcW = size.width * 0.52f
                        val arcLeft = (size.width - arcW) * 0.5f
                        val arcTop = if (compact) 126.dp.toPx() else 146.dp.toPx()
                        drawArc(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    p.positive.copy(alpha = if (isDark) 0.35f else 0.40f),
                                    emeraldBright.copy(alpha = if (isDark) 0.55f else 0.66f),
                                    p.accent.copy(alpha = if (isDark) 0.35f else 0.40f),
                                    Color.Transparent
                                ),
                                startX = arcLeft,
                                endX = arcLeft + arcW
                            ),
                            startAngle = 20f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(arcLeft, arcTop),
                            size = Size(arcW, 38.dp.toPx()),
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (compact) 8.dp else 12.dp,
                                vertical = if (compact) 12.dp else 16.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Horizontal 3-node energy flow: Grid Tower -> Lithium Battery -> Home Load
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // LEFT — GRID TOWER (Charge MOS path)
                            val chargeMosOn = telemetry?.chargeMosfetOn
                            GridTowerNodeCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(nodeHeight),
                                chargeMosOn = chargeMosOn,
                                isCharging = isCharging && isLive,
                                currentText = if (isCharging && telemetry != null) {
                                    String.format(Locale.US, "+%.1f A", telemetry.packCurrentA)
                                } else null,
                                compact = compact
                            )

                            // LEFT WIRE: Grid Tower -> Lithium Battery
                            DirectionalFlowArrow(
                                modifier = Modifier
                                    .width(arrowWidth)
                                    .height(34.dp),
                                active = isCharging && isLive,
                                enabled = chargeMosOn != false && !isOffline,
                                phaseProvider = { flowPhase.value },
                                activeColor = emeraldBright,
                                idleColor = if (chargeMosOn == true) {
                                    if (isDark) p.positive.copy(alpha = 0.65f) else Color(0xFF4ADE80)
                                } else {
                                    if (isDark) p.border else Color(0xFFCBD5E1)
                                }
                            )

                            // CENTER — PREMIUM EMERALD LITHIUM BATTERY
                            PremiumLithiumBatteryGraphic(
                                socPercent = socInt,
                                flowState = flowState,
                                hasFault = hasFault,
                                isOffline = isOffline,
                                isStale = isStale,
                                isLive = isLive,
                                phaseProvider = { flowPhase.value },
                                modifier = Modifier.size(width = batteryWidth, height = batteryHeight)
                            )

                            // RIGHT WIRE: Lithium Battery -> Home Load
                            val dischargeMosOn = telemetry?.dischargeMosfetOn
                            DirectionalFlowArrow(
                                modifier = Modifier
                                    .width(arrowWidth)
                                    .height(34.dp),
                                active = isDischarging && isLive,
                                enabled = dischargeMosOn != false && !isOffline,
                                phaseProvider = { flowPhase.value },
                                activeColor = cyan,
                                idleColor = if (dischargeMosOn == true) {
                                    if (isDark) cyan.copy(alpha = 0.65f) else Color(0xFF38BDF8)
                                } else {
                                    if (isDark) p.border else Color(0xFFCBD5E1)
                                }
                            )

                            // RIGHT — HOME LOAD (Discharge MOS path)
                            HomeLoadNodeCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(nodeHeight),
                                dischargeMosOn = dischargeMosOn,
                                isDischarging = isDischarging && isLive,
                                currentText = if (isDischarging && telemetry != null) {
                                    String.format(Locale.US, "%.1f A", telemetry.packCurrentA)
                                } else null,
                                compact = compact
                            )
                        }

                        // Operating Status Pill
                        val statusCaptionAccent = when {
                            hasFault -> danger
                            isCharging -> emeraldDeep
                            isStale -> amber
                            isOffline -> mutedColor
                            isDischarging -> cyanDeep
                            else -> tealValue
                        }
                        val statusCaptionBg = if (isDark) {
                            statusCaptionAccent.copy(alpha = 0.16f)
                        } else {
                            when {
                                hasFault -> Color(0xFFFEE2E2)
                                isCharging -> Color(0xFFECFDF5)
                                isStale -> Color(0xFFFFFBEB)
                                isOffline -> Color(0xFFF1F5F9)
                                else -> Color(0xFFEDF7FF)
                            }
                        }
                        val statusCaptionBorder = if (isDark) {
                            statusCaptionAccent.copy(alpha = 0.48f)
                        } else {
                            when {
                                hasFault -> Color(0xFFFCA5A5)
                                isCharging -> Color(0xFF6EE7B7)
                                isStale -> Color(0xFFFCD34D)
                                isOffline -> Color(0xFFCBD5E1)
                                else -> Color(0xFF93C5FD)
                            }
                        }
                        val statusIconTint = when {
                            hasFault -> danger
                            isCharging -> if (isDark) p.positive else Color(0xFF16A34A)
                            isDischarging -> cyanDeep
                            isStale -> amber
                            isOffline -> mutedColor
                            else -> if (isDark) p.positive else Color(0xFF16A34A)
                        }
                        val statusIcon = when {
                            hasFault -> Icons.Rounded.WarningAmber
                            isCharging -> Icons.Rounded.BatteryChargingFull
                            isDischarging -> Icons.Rounded.Power
                            isStale -> Icons.Rounded.Schedule
                            isOffline -> Icons.Rounded.ErrorOutline
                            else -> Icons.Rounded.VerifiedUser
                        }
                        val statusMessage = when {
                            hasFault -> "Protection fault active · ${telemetry?.alarmCount} alarm(s)"
                            isCharging -> "Charging battery core · ${telemetry?.packPowerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--"}"
                            isDischarging -> "Supplying load · ${telemetry?.packPowerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--"}"
                            flowState == EnergyFlowState.IDLE -> "Standby / Idle · minimal current flow"
                            else -> "Awaiting live JK BMS telemetry"
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isDark) p.surface else Color.Transparent)
                                .background(statusCaptionBg)
                                .border(1.1.dp, statusCaptionBorder, RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = statusIconTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusMessage,
                                color = if (isDark) {
                                    when {
                                        hasFault -> Color(0xFFFCA5A5)
                                        isStale -> amber
                                        isOffline -> subtitleColor
                                        isCharging -> p.positive
                                        else -> p.textPrimary
                                    }
                                } else {
                                    when {
                                        hasFault -> Color(0xFFB91C1C)
                                        isStale -> Color(0xFFB45309)
                                        isOffline -> subtitleColor
                                        isCharging -> emeraldDeep
                                        else -> tealValue
                                    }
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (compact) 10.5.sp else 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 3. Voltage, Current, and Power Cards beneath the visualization
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                        ) {
                            EnergyMetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Speed,
                                iconTint = if (isDark) p.accent else Color(0xFF0284C7),
                                label = "VOLTAGE",
                                value = telemetry?.let {
                                    String.format(Locale.US, "%.2f V", it.packVoltageV)
                                } ?: "--",
                                valueColor = if (isDark) {
                                    if (p.id == GigaPowerThemeId.CYBER_PURPLE) p.accent2 else p.accent
                                } else {
                                    tealValue
                                },
                                compact = compact
                            )
                            EnergyMetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.ShowChart,
                                iconTint = if (isDark) p.accent else Color(0xFF0284C7),
                                label = "CURRENT",
                                value = telemetry?.let {
                                    val sign = if (it.packCurrentA > 0) "+" else ""
                                    String.format(Locale.US, "%s%.2f A", sign, it.packCurrentA)
                                } ?: "--",
                                valueColor = when {
                                    isCharging -> emeraldDeep
                                    isDischarging -> cyanDeep
                                    else -> titleColor
                                },
                                compact = compact
                            )
                            EnergyMetricCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Bolt,
                                iconTint = if (isDark) p.accent else Color(0xFF0284C7),
                                label = "POWER",
                                value = telemetry?.let {
                                    String.format(Locale.US, "%.0f W", abs(it.packPowerW))
                                } ?: "--",
                                valueColor = when {
                                    hasFault -> danger
                                    isCharging -> emeraldDeep
                                    isDark -> p.textPrimary
                                    else -> tealValue
                                },
                                compact = compact
                            )
                        }

                        // 4. Honest telemetry source footer
                        Text(
                            text = "JK BMS charge & discharge paths only · No solar/grid/inverter sensors reported",
                            color = subtitleColor,
                            fontSize = if (compact) 9.5.sp else 10.5.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GridTowerNodeCard(
    chargeMosOn: Boolean?,
    isCharging: Boolean,
    currentText: String?,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val borderColor = if (isDark) {
        when (chargeMosOn) {
            true -> if (isCharging) p.positive else p.positive.copy(alpha = 0.55f)
            false -> p.danger.copy(alpha = 0.65f)
            null -> p.border
        }
    } else {
        when (chargeMosOn) {
            true -> if (isCharging) Color(0xFF10B981) else Color(0xFF5EE3A0)
            false -> Color(0xFFFCA5A5)
            null -> Color(0xFFCBD5E1)
        }
    }
    val topBg = if (isDark) {
        p.surface
    } else {
        when (chargeMosOn) {
            true -> Color(0xFFF6FFFA)
            false -> Color(0xFFFFF7F7)
            null -> Color(0xFFF8FAFC)
        }
    }
    val bottomBg = if (isDark) {
        p.inset
    } else {
        when (chargeMosOn) {
            true -> if (isCharging) Color(0xFFD2F8E6) else Color(0xFFE3FBF0)
            false -> Color(0xFFFEE8E8)
            null -> Color(0xFFEEF2F6)
        }
    }
    val overlayTint = if (isDark) {
        when (chargeMosOn) {
            true -> p.positive.copy(alpha = if (isCharging) 0.16f else 0.08f)
            false -> p.danger.copy(alpha = 0.12f)
            null -> Color.Transparent
        }
    } else {
        Color.Transparent
    }
    val labelColor = if (isDark) {
        when (chargeMosOn) {
            true -> p.positive
            false -> Color(0xFFF87171)
            null -> p.textMuted
        }
    } else {
        when (chargeMosOn) {
            true -> Color(0xFF047857)
            false -> Color(0xFFB91C1C)
            null -> Color(0xFF475569)
        }
    }
    val badgeColor = when (chargeMosOn) {
        true -> if (isDark) p.positive else Color(0xFF16A34A)
        false -> p.danger
        null -> p.textMuted
    }
    val labelText = when (chargeMosOn) {
        true -> "CHARGE\nMOS ON"
        false -> "CHARGE\nMOS OFF"
        null -> "CHARGE\nMOS --"
    }

    Column(
        modifier = modifier
            .shadow(
                elevation = if (!isDark && isCharging) 5.dp else if (!isDark) 2.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = borderColor.copy(alpha = 0.35f),
                spotColor = borderColor.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            .background(overlayTint)
            .border(
                width = if (isCharging) 1.8.dp else 1.4.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        GridTowerIllustration(
            badgeColor = badgeColor,
            haloColor = if (isDark) p.surface else Color.White,
            isDark = isDark,
            isOff = chargeMosOn == false,
            modifier = Modifier.size(if (compact) 48.dp else 56.dp)
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = labelText,
                color = labelColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 10.sp else 11.5.sp,
                lineHeight = if (compact) 11.5.sp else 13.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                text = currentText ?: "From Grid",
                color = if (currentText != null) {
                    if (isDark) p.positive else Color(0xFF047857)
                } else {
                    if (isDark) p.textMuted else Color(0xFF475569)
                },
                fontWeight = if (currentText != null) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = if (compact) 9.sp else 10.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun HomeLoadNodeCard(
    dischargeMosOn: Boolean?,
    isDischarging: Boolean,
    currentText: String?,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark
    val dischargeTone = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)

    val borderColor = if (isDark) {
        when (dischargeMosOn) {
            true -> if (isDischarging) dischargeTone else dischargeTone.copy(alpha = 0.55f)
            false -> p.danger.copy(alpha = 0.65f)
            null -> p.border
        }
    } else {
        when (dischargeMosOn) {
            true -> if (isDischarging) Color(0xFF0284C7) else Color(0xFF60B6F5)
            false -> Color(0xFFFCA5A5)
            null -> Color(0xFFCBD5E1)
        }
    }
    val topBg = if (isDark) {
        p.surface
    } else {
        when (dischargeMosOn) {
            true -> Color(0xFFF3FAFF)
            false -> Color(0xFFFFF7F7)
            null -> Color(0xFFF8FAFC)
        }
    }
    val bottomBg = if (isDark) {
        p.inset
    } else {
        when (dischargeMosOn) {
            true -> if (isDischarging) Color(0xFFCEE8FD) else Color(0xFFDCF0FE)
            false -> Color(0xFFFEE8E8)
            null -> Color(0xFFEEF2F6)
        }
    }
    val overlayTint = if (isDark) {
        when (dischargeMosOn) {
            true -> dischargeTone.copy(alpha = if (isDischarging) 0.16f else 0.08f)
            false -> p.danger.copy(alpha = 0.12f)
            null -> Color.Transparent
        }
    } else {
        Color.Transparent
    }
    val labelColor = if (isDark) {
        when (dischargeMosOn) {
            true -> dischargeTone
            false -> Color(0xFFF87171)
            null -> p.textMuted
        }
    } else {
        when (dischargeMosOn) {
            true -> Color(0xFF0369A1)
            false -> Color(0xFFB91C1C)
            null -> Color(0xFF475569)
        }
    }
    val badgeColor = when (dischargeMosOn) {
        true -> if (isDark) p.positive else Color(0xFF16A34A)
        false -> p.danger
        null -> p.textMuted
    }
    val labelText = when (dischargeMosOn) {
        true -> "LOAD\nMOS ON"
        false -> "LOAD\nMOS OFF"
        null -> "LOAD\nMOS --"
    }

    Column(
        modifier = modifier
            .shadow(
                elevation = if (!isDark && isDischarging) 5.dp else if (!isDark) 2.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = borderColor.copy(alpha = 0.35f),
                spotColor = borderColor.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            .background(overlayTint)
            .border(
                width = if (isDischarging) 1.8.dp else 1.4.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        ModernHouseIllustration(
            badgeColor = badgeColor,
            haloColor = if (isDark) p.surface else Color.White,
            isDark = isDark,
            lightsOn = dischargeMosOn == true,
            isOff = dischargeMosOn == false,
            modifier = Modifier.size(if (compact) 48.dp else 56.dp)
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = labelText,
                color = labelColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 10.sp else 11.5.sp,
                lineHeight = if (compact) 11.5.sp else 13.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                text = currentText ?: "Home Load",
                color = if (currentText != null) {
                    if (isDark) dischargeTone else Color(0xFF0369A1)
                } else {
                    if (isDark) p.textMuted else Color(0xFF475569)
                },
                fontWeight = if (currentText != null) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = if (compact) 9.sp else 10.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * Crisp modern electricity transmission tower illustration with lattice bracing
 * and a live circular power-status badge.
 */
@Composable
private fun GridTowerIllustration(
    badgeColor: Color,
    haloColor: Color,
    isDark: Boolean,
    isOff: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val steelDark = if (isDark) Color(0xFFCBD5E1) else Color(0xFF123552)
        val steelMid = if (isDark) Color(0xFF94A3B8) else Color(0xFF2B567A)
        val haze = if (isDark) Color(0x3294A3B8) else Color(0x2864748B)
        val strokeMain = (w * 0.036f).coerceAtLeast(1.4f)
        val strokeBrace = (w * 0.023f).coerceAtLeast(1.0f)

        // Faint distant substation silhouette for soft depth
        drawRoundRect(
            color = haze,
            topLeft = Offset(w * 0.08f, h * 0.56f),
            size = Size(w * 0.24f, h * 0.26f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawLine(
            color = haze,
            start = Offset(w * 0.04f, h * 0.82f),
            end = Offset(w * 0.82f, h * 0.82f),
            strokeWidth = strokeBrace,
            cap = StrokeCap.Round
        )

        val cx = w * 0.44f
        val topY = h * 0.12f
        val arm1Y = h * 0.29f
        val arm2Y = h * 0.47f
        val waistY = h * 0.64f
        val baseY = h * 0.82f

        val topHalfW = w * 0.06f
        val midHalfW = w * 0.10f
        val waistHalfW = w * 0.145f
        val baseHalfW = w * 0.23f

        // Upper crown peak
        drawLine(steelDark, Offset(cx, h * 0.06f), Offset(cx - topHalfW, arm1Y), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx, h * 0.06f), Offset(cx + topHalfW, arm1Y), strokeMain, StrokeCap.Round)

        // Main tapered lattice legs
        drawLine(steelDark, Offset(cx - topHalfW, arm1Y), Offset(cx - midHalfW, arm2Y), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx + topHalfW, arm1Y), Offset(cx + midHalfW, arm2Y), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx - midHalfW, arm2Y), Offset(cx - waistHalfW, waistY), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx + midHalfW, arm2Y), Offset(cx + waistHalfW, waistY), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx - waistHalfW, waistY), Offset(cx - baseHalfW, baseY), strokeMain, StrokeCap.Round)
        drawLine(steelDark, Offset(cx + waistHalfW, waistY), Offset(cx + baseHalfW, baseY), strokeMain, StrokeCap.Round)

        // Two horizontal cross-arms + diagonal supports
        val arm1HalfW = w * 0.29f
        val arm2HalfW = w * 0.34f
        drawLine(steelDark, Offset(cx - arm1HalfW, arm1Y), Offset(cx + arm1HalfW, arm1Y), strokeMain * 0.95f, StrokeCap.Round)
        drawLine(steelMid, Offset(cx - arm1HalfW, arm1Y), Offset(cx - topHalfW * 0.4f, topY + h * 0.09f), strokeBrace, StrokeCap.Round)
        drawLine(steelMid, Offset(cx + arm1HalfW, arm1Y), Offset(cx + topHalfW * 0.4f, topY + h * 0.09f), strokeBrace, StrokeCap.Round)

        drawLine(steelDark, Offset(cx - arm2HalfW, arm2Y), Offset(cx + arm2HalfW, arm2Y), strokeMain * 0.95f, StrokeCap.Round)
        drawLine(steelMid, Offset(cx - arm2HalfW, arm2Y), Offset(cx - topHalfW, arm1Y + h * 0.08f), strokeBrace, StrokeCap.Round)
        drawLine(steelMid, Offset(cx + arm2HalfW, arm2Y), Offset(cx + topHalfW, arm1Y + h * 0.08f), strokeBrace, StrokeCap.Round)

        // Ceramic insulator drops on cross-arm tips
        val insLen = h * 0.06f
        for (ix in listOf(cx - arm1HalfW + 1f, cx + arm1HalfW - 1f)) {
            drawLine(steelMid, Offset(ix, arm1Y), Offset(ix, arm1Y + insLen), strokeBrace, StrokeCap.Round)
        }
        for (ix in listOf(cx - arm2HalfW + 1f, cx + arm2HalfW - 1f)) {
            drawLine(steelMid, Offset(ix, arm2Y), Offset(ix, arm2Y + insLen), strokeBrace, StrokeCap.Round)
        }

        // Cross-bracing X-trusses
        drawLine(steelMid, Offset(cx - topHalfW, arm1Y), Offset(cx + midHalfW, arm2Y), strokeBrace)
        drawLine(steelMid, Offset(cx + topHalfW, arm1Y), Offset(cx - midHalfW, arm2Y), strokeBrace)
        drawLine(steelMid, Offset(cx - midHalfW, arm2Y), Offset(cx + waistHalfW, waistY), strokeBrace)
        drawLine(steelMid, Offset(cx + midHalfW, arm2Y), Offset(cx - waistHalfW, waistY), strokeBrace)
        drawLine(steelMid, Offset(cx - waistHalfW, waistY), Offset(cx + baseHalfW, baseY), strokeBrace)
        drawLine(steelMid, Offset(cx + waistHalfW, waistY), Offset(cx - baseHalfW, baseY), strokeBrace)
        drawLine(steelMid, Offset(cx - waistHalfW, waistY), Offset(cx + waistHalfW, waistY), strokeBrace)

        // Base anchor bar
        drawLine(steelDark, Offset(cx - baseHalfW - w * 0.04f, baseY), Offset(cx + baseHalfW + w * 0.04f, baseY), strokeMain, StrokeCap.Round)

        // Power status badge in bottom-right corner
        drawEnergyBadge(
            center = Offset(w * 0.80f, h * 0.67f),
            radius = w * 0.17f,
            badgeColor = badgeColor,
            haloColor = haloColor,
            isOff = isOff
        )
    }
}

/**
 * Crisp modern architectural house illustration with warm lit windows (when Load MOS is ON)
 * and a live circular power-status badge.
 */
@Composable
private fun ModernHouseIllustration(
    badgeColor: Color,
    haloColor: Color,
    isDark: Boolean,
    lightsOn: Boolean,
    isOff: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Soft sky glow behind house
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (lightsOn) Color(0x3838BDF8) else Color(0x1864748B),
                    Color.Transparent
                ),
                center = Offset(w * 0.44f, h * 0.50f),
                radius = w * 0.45f
            ),
            center = Offset(w * 0.44f, h * 0.50f),
            radius = w * 0.45f
        )

        val wallLeft = w * 0.17f
        val wallRight = w * 0.72f
        val wallTop = h * 0.42f
        val wallBottom = h * 0.82f
        val wallW = wallRight - wallLeft
        val wallH = wallBottom - wallTop
        val roofPeakX = (wallLeft + wallRight) * 0.5f

        // House main facade
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8))
                } else {
                    listOf(Color(0xFF94A8BC), Color(0xFF647B92))
                },
                startY = wallTop,
                endY = wallBottom
            ),
            topLeft = Offset(wallLeft, wallTop),
            size = Size(wallW, wallH),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // Subtle warm gable triangle under roof
        val gablePath = Path().apply {
            moveTo(roofPeakX, h * 0.19f)
            lineTo(wallRight, wallTop + 2f)
            lineTo(wallLeft, wallTop + 2f)
            close()
        }
        drawPath(
            path = gablePath,
            brush = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color(0xFF94A3B8), Color(0xFF64748B))
                } else {
                    listOf(Color(0xFF7B93AB), Color(0xFF5A7188))
                },
                startY = h * 0.19f,
                endY = wallTop
            )
        )

        // Overhanging pitched modern roof
        val roofPath = Path().apply {
            moveTo(roofPeakX, h * 0.10f)
            lineTo(w * 0.82f, h * 0.42f)
            lineTo(w * 0.75f, h * 0.46f)
            lineTo(roofPeakX, h * 0.21f)
            lineTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.07f, h * 0.42f)
            close()
        }
        drawPath(
            path = roofPath,
            brush = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(Color(0xFF334155), Color(0xFF64748B), Color(0xFF475569))
                } else {
                    listOf(Color(0xFF102A43), Color(0xFF2B4C6F), Color(0xFF1E3A5F))
                },
                start = Offset(w * 0.1f, h * 0.1f),
                end = Offset(w * 0.8f, h * 0.45f)
            )
        )

        val windowTopBrush = if (lightsOn) {
            Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF94A3B8), Color(0xFF64748B)))
        }

        // Upper 2x2 gable window
        val uwW = w * 0.15f
        val uwH = h * 0.15f
        val uwX = roofPeakX - uwW * 0.5f
        val uwY = h * 0.31f
        if (lightsOn) {
            drawCircle(
                color = Color(0x45FBBF24),
                radius = w * 0.14f,
                center = Offset(roofPeakX, uwY + uwH * 0.5f)
            )
        }
        drawRoundRect(
            brush = windowTopBrush,
            topLeft = Offset(uwX, uwY),
            size = Size(uwW, uwH),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawLine(Color(0xFF334155), Offset(roofPeakX, uwY), Offset(roofPeakX, uwY + uwH), strokeWidth = 1.5f)
        drawLine(Color(0xFF334155), Offset(uwX, uwY + uwH * 0.5f), Offset(uwX + uwW, uwY + uwH * 0.5f), strokeWidth = 1.5f)

        // Centered front door
        val doorW = w * 0.14f
        val doorH = h * 0.21f
        val doorX = roofPeakX - doorW * 0.5f
        val doorY = wallBottom - doorH
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(doorX, doorY),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawCircle(
            color = if (lightsOn) Color(0xFFFCD34D) else Color(0xFF94A3B8),
            radius = 1.6.dp.toPx(),
            center = Offset(doorX + doorW * 0.76f, doorY + doorH * 0.55f)
        )

        // Side lower lit windows
        val lwW = w * 0.105f
        val lwH = h * 0.115f
        val lwY = h * 0.60f
        for (lx in listOf(wallLeft + w * 0.045f, wallRight - w * 0.045f - lwW)) {
            if (lightsOn) {
                drawCircle(
                    color = Color(0x38FBBF24),
                    radius = w * 0.095f,
                    center = Offset(lx + lwW * 0.5f, lwY + lwH * 0.5f)
                )
            }
            drawRoundRect(
                brush = windowTopBrush,
                topLeft = Offset(lx, lwY),
                size = Size(lwW, lwH),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(lx, lwY),
                size = Size(lwW, lwH),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(width = 1.1f)
            )
        }

        // Clean base foundation line
        drawLine(
            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF334155),
            start = Offset(wallLeft - w * 0.06f, wallBottom),
            end = Offset(wallRight + w * 0.06f, wallBottom),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Power status badge in bottom-right corner
        drawEnergyBadge(
            center = Offset(w * 0.80f, h * 0.67f),
            radius = w * 0.17f,
            badgeColor = badgeColor,
            haloColor = haloColor,
            isOff = isOff
        )
    }
}

private fun DrawScope.drawEnergyBadge(
    center: Offset,
    radius: Float,
    badgeColor: Color,
    haloColor: Color,
    isOff: Boolean
) {
    // Crisp theme-matched outer halo ring
    drawCircle(
        color = haloColor,
        radius = radius + 1.8.dp.toPx(),
        center = center
    )
    drawCircle(
        color = badgeColor,
        radius = radius,
        center = center
    )
    // Lightning bolt icon inside badge
    val bolt = Path().apply {
        moveTo(center.x + radius * 0.12f, center.y - radius * 0.56f)
        lineTo(center.x - radius * 0.34f, center.y + radius * 0.08f)
        lineTo(center.x + radius * 0.02f, center.y + radius * 0.08f)
        lineTo(center.x - radius * 0.12f, center.y + radius * 0.56f)
        lineTo(center.x + radius * 0.34f, center.y - radius * 0.08f)
        lineTo(center.x - radius * 0.02f, center.y - radius * 0.08f)
        close()
    }
    drawPath(path = bolt, color = Color.White)

    if (isOff) {
        drawLine(
            color = Color.White,
            start = Offset(center.x - radius * 0.55f, center.y - radius * 0.55f),
            end = Offset(center.x + radius * 0.55f, center.y + radius * 0.55f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Realistic insulated power wire conduit and directional arrowhead
 * (Grid Tower -> Battery or Battery -> Home Load).
 * Remains completely stationary and subdued unless active live telemetry confirms flow.
 * Reads animation phase exclusively inside Canvas DrawScope to avoid Compose recompositions.
 */
@Composable
private fun DirectionalFlowArrow(
    active: Boolean,
    enabled: Boolean,
    phaseProvider: () -> Float,
    activeColor: Color,
    idleColor: Color,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f

        val wireStartX = 1.dp.toPx()
        val tipX = w - 2.dp.toPx()
        val wireEndX = (tipX - 4.5.dp.toPx()).coerceAtLeast(wireStartX + 4.dp.toPx())
        val headBackX = (tipX - 6.5.dp.toPx()).coerceAtLeast(wireStartX + 2.dp.toPx())
        val headHalfH = 5.5.dp.toPx()

        val conduitColor = when {
            active -> activeColor.copy(alpha = if (isDark) 0.28f else 0.22f)
            enabled -> if (isDark) p.border else Color(0xFFDCE6F0)
            else -> if (isDark) p.border.copy(alpha = 0.55f) else Color(0xFFE2E8F0)
        }
        val conductorColor = when {
            active -> activeColor
            enabled -> idleColor
            else -> if (isDark) p.textMuted.copy(alpha = 0.30f) else Color(0xFFCBD5E1)
        }

        // Outer insulated cable sheath
        drawLine(
            color = conduitColor,
            start = Offset(wireStartX, cy),
            end = Offset(wireEndX, cy),
            strokeWidth = 6.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Inner conductor track
        drawLine(
            color = conductorColor,
            start = Offset(wireStartX, cy),
            end = Offset(wireEndX, cy),
            strokeWidth = if (active) 2.8.dp.toPx() else 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Terminal solder/connector caps at wire entry
        drawCircle(
            color = conductorColor,
            radius = 2.0.dp.toPx(),
            center = Offset(wireStartX + 1.dp.toPx(), cy)
        )

        // Directional traveling energy pulses ONLY while active live power flows
        if (active) {
            val phase = phaseProvider()
            val span = (wireEndX - wireStartX).coerceAtLeast(1f)
            val pulseAuraAlpha = 0.18f + 0.16f * sin(phase * 2.0 * PI).toFloat().coerceAtLeast(0f)

            drawLine(
                color = activeColor.copy(alpha = pulseAuraAlpha),
                start = Offset(wireStartX, cy),
                end = Offset(tipX, cy),
                strokeWidth = 9.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Three evenly spaced energy packets gliding in the true flow direction
            val packetCount = 3
            for (i in 0 until packetCount) {
                val u = (phase + i.toFloat() / packetCount.toFloat()) % 1f
                val fade = sin(u * PI).toFloat().coerceIn(0f, 1f)
                val px = wireStartX + u * span
                drawCircle(
                    color = activeColor.copy(alpha = 0.50f * fade),
                    radius = 3.8.dp.toPx(),
                    center = Offset(px, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f * fade),
                    radius = 1.8.dp.toPx(),
                    center = Offset(px, cy)
                )
            }
        }

        // Crisp stationary directional chevron arrowhead
        val headPath = Path().apply {
            moveTo(headBackX, cy - headHalfH)
            lineTo(tipX, cy)
            lineTo(headBackX, cy + headHalfH)
        }
        drawPath(
            path = headPath,
            color = conductorColor,
            style = Stroke(
                width = if (active) 3.0.dp.toPx() else 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Premium 3D metallic cylindrical emerald-green Lithium Battery visualization.
 *
 * Fill level is accurately driven by actual JK BMS SOC (0..100%).
 * Motion (meniscus wave and energy particles) runs ONLY when live charging/discharging is confirmed.
 */
@Composable
private fun PremiumLithiumBatteryGraphic(
    socPercent: Int?,
    flowState: EnergyFlowState,
    hasFault: Boolean,
    isOffline: Boolean,
    isStale: Boolean,
    isLive: Boolean,
    phaseProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val hasValidSoc = socPercent != null && socPercent in 0..100
    val targetFraction = if (hasValidSoc) (socPercent!!.coerceIn(0, 100) / 100f) else 0f
    val animatedFill by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "lithiumBatteryFill"
    )
    val isCharging = flowState == EnergyFlowState.CHARGING && isLive
    val isDischarging = flowState == EnergyFlowState.DISCHARGING && isLive
    val animateMotion = hasValidSoc && (isCharging || isDischarging)

    val capBaseDark = when {
        hasFault -> Color(0xFF7F1D1D)
        isOffline || !hasValidSoc -> Color(0xFF334155)
        isStale -> Color(0xFF92400E)
        else -> Color(0xFF065F46)
    }
    val capHighlight = when {
        hasFault -> Color(0xFFFCA5A5)
        isOffline || !hasValidSoc -> Color(0xFF94A3B8)
        isStale -> Color(0xFFFCD34D)
        else -> Color(0xFF86EFAC)
    }
    val capMid = when {
        hasFault -> Color(0xFFDC2626)
        isOffline || !hasValidSoc -> Color(0xFF64748B)
        isStale -> Color(0xFFD97706)
        else -> Color(0xFF10B981)
    }

    val fillLight = when {
        !hasValidSoc || isOffline -> Color(0xFF64748B)
        hasFault -> Color(0xFFEF4444)
        isStale -> Color(0xFFF59E0B)
        else -> Color(0xFF4ADE80)
    }
    val fillMid = when {
        !hasValidSoc || isOffline -> Color(0xFF475569)
        hasFault -> Color(0xFFDC2626)
        isStale -> Color(0xFFD97706)
        else -> Color(0xFF16A34A)
    }
    val fillDeep = when {
        !hasValidSoc || isOffline -> Color(0xFF1E293B)
        hasFault -> Color(0xFF7F1D1D)
        isStale -> Color(0xFF78350F)
        else -> Color(0xFF065F46)
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft contact shadow directly under battery base
            drawOval(
                color = Color(0x38052E16),
                topLeft = Offset(w * 0.14f, h * 0.91f),
                size = Size(w * 0.72f, h * 0.08f)
            )

            // 1. Machined dark-chrome top positive terminal button
            val termW = w * 0.44f
            val termH = 12.dp.toPx()
            val termLeft = (w - termW) * 0.5f
            val termTop = 2.dp.toPx()
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF0F172A),
                        Color(0xFF334155),
                        Color(0xFF94A3B8),
                        Color(0xFF334155),
                        Color(0xFF0F172A)
                    ),
                    startX = termLeft,
                    endX = termLeft + termW
                ),
                topLeft = Offset(termLeft, termTop),
                size = Size(termW, termH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Specular top ridge on positive terminal
            drawOval(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF1E293B)),
                    startX = termLeft + 2.dp.toPx(),
                    endX = termLeft + termW - 2.dp.toPx()
                ),
                topLeft = Offset(termLeft + 2.dp.toPx(), termTop + 1.dp.toPx()),
                size = Size(termW - 4.dp.toPx(), 4.5.dp.toPx())
            )

            // 2. Outer cylindrical emerald battery shell
            val bodyLeft = 4.dp.toPx()
            val bodyW = w - bodyLeft * 2f
            val bodyTop = termTop + termH - 2.dp.toPx()
            val bodyH = h - bodyTop - 7.dp.toPx()
            val outerCorner = CornerRadius(14.dp.toPx(), 14.dp.toPx())

            // Metallic rim shell gradient (gives 3D cylindrical depth)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(capBaseDark, capMid, capHighlight, capMid, capBaseDark),
                    startX = bodyLeft,
                    endX = bodyLeft + bodyW
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = outerCorner
            )

            // Deep dark emerald glass inner chamber
            val rimPad = 3.2.dp.toPx()
            val capBandH = 11.dp.toPx()
            val cLeft = bodyLeft + rimPad
            val cTop = bodyTop + capBandH
            val cW = (bodyW - rimPad * 2f).coerceAtLeast(1f)
            val cH = (bodyH - capBandH - 8.dp.toPx()).coerceAtLeast(1f)
            val chamberCorner = CornerRadius(9.dp.toPx(), 9.dp.toPx())

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (isOffline || !hasValidSoc) {
                        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A))
                    } else if (hasFault) {
                        listOf(Color(0xFF2B0707), Color(0xFF450A0A), Color(0xFF2B0707))
                    } else {
                        listOf(Color(0xFF031E12), Color(0xFF073B23), Color(0xFF031E12))
                    },
                    startX = cLeft,
                    endX = cLeft + cW
                ),
                topLeft = Offset(cLeft, cTop),
                size = Size(cW, cH),
                cornerRadius = chamberCorner
            )

            // 3. Accurate SOC Fill inside chamber
            if (hasValidSoc && animatedFill > 0.005f) {
                val fillH = (cH * animatedFill).coerceIn(5.dp.toPx(), cH)
                val fillTop = cTop + cH - fillH
                val waveAmp = if (animateMotion) 2.6.dp.toPx() else 0f
                val animPhase = if (animateMotion) phaseProvider() else 0f

                val fillPath = Path().apply {
                    moveTo(cLeft, cTop + cH)
                    lineTo(cLeft, fillTop)
                    if (waveAmp > 0f) {
                        val segs = 14
                        for (i in 0..segs) {
                            val u = i.toFloat() / segs.toFloat()
                            val x = cLeft + cW * u
                            val wave = sin((u * 2.0 * PI) + (animPhase * 2.0 * PI)).toFloat() * waveAmp
                            val y = (fillTop + wave).coerceIn(cTop, cTop + cH)
                            lineTo(x, y)
                        }
                    } else {
                        lineTo(cLeft + cW, fillTop)
                    }
                    lineTo(cLeft + cW, cTop + cH)
                    close()
                }

                // Vertical body fill gradient
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(fillLight, fillMid, fillDeep),
                        startY = fillTop,
                        endY = cTop + cH
                    )
                )

                // Soft cylindrical side sheen overlay over the filled area
                drawPath(
                    path = fillPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0x55000000),
                            Color(0x28FFFFFF),
                            Color(0x00000000),
                            Color(0x22FFFFFF),
                            Color(0x55000000)
                        ),
                        startX = cLeft,
                        endX = cLeft + cW
                    )
                )

                // Luminous meniscus rim at exact SOC surface
                val rimY = fillTop.coerceIn(cTop + 1.5.dp.toPx(), cTop + cH - 1.5.dp.toPx())
                drawLine(
                    color = Color.White.copy(alpha = 0.65f),
                    start = Offset(cLeft + 3.dp.toPx(), rimY),
                    end = Offset(cLeft + cW - 3.dp.toPx(), rimY),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Rising (charge) / descending (discharge) energy bubbles ONLY while active
                if (animateMotion) {
                    val count = 5
                    for (i in 0 until count) {
                        val seed = (i * 0.21f + animPhase) % 1f
                        val travel = if (isCharging) (1f - seed) else seed
                        val py = fillTop + 5.dp.toPx() + travel * (fillH - 10.dp.toPx()).coerceAtLeast(1f)
                        val px = cLeft + cW * (0.20f + (i % 3) * 0.30f) +
                            sin((animPhase * 2.0 * PI) + i * 1.3).toFloat() * 2.2.dp.toPx()
                        val alpha = (sin(seed * PI).toFloat() * 0.72f).coerceIn(0f, 0.8f)
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = (1.6f + (i % 2) * 0.8f).dp.toPx(),
                            center = Offset(px.coerceIn(cLeft + 4.dp.toPx(), cLeft + cW - 4.dp.toPx()), py)
                        )
                    }
                }
            }

            // Glossy vertical glass reflections (left & right rails)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x52FFFFFF), Color(0x16FFFFFF), Color(0x00FFFFFF)),
                    startY = cTop,
                    endY = cTop + cH
                ),
                topLeft = Offset(cLeft + 4.5.dp.toPx(), cTop + 4.dp.toPx()),
                size = Size(3.5.dp.toPx(), cH - 8.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = Color(0x28FFFFFF),
                topLeft = Offset(cLeft + cW - 7.dp.toPx(), cTop + 8.dp.toPx()),
                size = Size(2.dp.toPx(), cH - 16.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )

            // Subtle outer specular rim border
            drawRoundRect(
                color = capHighlight.copy(alpha = 0.65f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = outerCorner,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Centered prominent SOC readout + bottom "Lithium Battery" badge
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp, bottom = 18.dp, start = 10.dp, end = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = socPercent?.let { "$it%" } ?: "--%",
                    color = Color.White,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = Color(0x99022C22),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    maxLines = 1
                )
                Text(
                    text = when {
                        hasFault -> "FAULT"
                        isOffline -> "OFFLINE"
                        isStale -> "STALE"
                        hasValidSoc -> "SOC"
                        else -> "WAIT"
                    },
                    color = Color(0xFFF0FDF4),
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0x88022C22),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f
                        )
                    ),
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
            }

            // Bottom glossy dark-green inset badge: Leaf icon + "Lithium Battery"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xCC042818))
                    .border(0.9.dp, Color(0x884ADE80), RoundedCornerShape(9.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                LeafGlyph(
                    color = if (hasFault) Color(0xFFFCA5A5) else Color(0xFF4ADE80),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Lithium\nBattery",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.2.sp,
                    lineHeight = 10.5.sp,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.padding(start = 4.dp),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun LeafGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val leafPath = Path().apply {
            moveTo(w * 0.18f, h * 0.84f)
            cubicTo(w * 0.14f, h * 0.40f, w * 0.44f, h * 0.16f, w * 0.86f, h * 0.16f)
            cubicTo(w * 0.86f, h * 0.56f, w * 0.62f, h * 0.86f, w * 0.18f, h * 0.84f)
            close()
        }
        drawPath(path = leafPath, color = color)
        // Subtle stem vein line
        drawLine(
            color = Color(0xAA052E16),
            start = Offset(w * 0.22f, h * 0.80f),
            end = Offset(w * 0.68f, h * 0.34f),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun EnergyMetricCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark
    val topBg = if (isDark) p.surface else Color(0xFFFBFEFF)
    val bottomBg = if (isDark) p.inset else Color(0xFFECF6FE)
    val borderColor = if (isDark) p.border else Color(0xFFBCDDF5)

    Column(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 0.dp else 1.5.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = if (isDark) Color.Transparent else Color(0x1E0284C7),
                spotColor = if (isDark) Color.Transparent else Color(0x1E0284C7)
            )
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(topBg, bottomBg)
                )
            )
            .border(1.2.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 9.dp else 11.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
            )
            Text(
                text = label,
                color = p.textMuted,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 9.sp else 10.5.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            color = valueColor,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 14.5.sp else 17.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
