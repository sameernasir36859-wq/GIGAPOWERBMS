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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import com.solarwatch.bmspro.ui.theme.GigaPowerPalette
import com.solarwatch.bmspro.ui.theme.GigaPowerThemeId
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val DEFAULT_ENERGY_FLOW_DEADBAND_A = EnergyAnalyticsEvaluator.CURRENT_ACTIVE_DEADBAND_A

/**
 * Operating mode resolved strictly from genuine JK BMS telemetry, gateway health,
 * and freshness state with a configurable current deadband.
 */
enum class LiveFlowOperatingMode(
    val shortBadge: String,
    val statusWord: String
) {
    CHARGING("CHG", "LIVE"),
    DISCHARGING("DSG", "LIVE"),
    IDLE("IDLE", "LIVE"),
    STALE("STALE", "STALE"),
    OFFLINE("OFF", "OFFLINE"),
    WAITING("--", "WAIT")
}

/**
 * Pure-JVM evaluator and formatter for [LiveEnergyFlowHeroCard].
 * Zero Android/Compose dependencies so every branch is directly unit-testable.
 */
object LiveEnergyFlowEvaluator {

    fun resolveOperatingMode(
        telemetry: RemoteTelemetryFrame?,
        gatewayOnline: Boolean,
        freshnessState: TelemetryFreshnessState,
        deadbandA: Double = DEFAULT_ENERGY_FLOW_DEADBAND_A
    ): LiveFlowOperatingMode {
        val safeDeadband = if (deadbandA.isFinite() && deadbandA >= 0.0) {
            deadbandA
        } else {
            DEFAULT_ENERGY_FLOW_DEADBAND_A
        }
        val isOffline = !gatewayOnline || freshnessState == TelemetryFreshnessState.DISCONNECTED
        if (isOffline) return LiveFlowOperatingMode.OFFLINE
        if (telemetry == null || freshnessState == TelemetryFreshnessState.WAITING) {
            return LiveFlowOperatingMode.WAITING
        }
        if (freshnessState == TelemetryFreshnessState.STALE) return LiveFlowOperatingMode.STALE
        val current = telemetry.packCurrentA
        if (!current.isFinite()) return LiveFlowOperatingMode.WAITING
        return when {
            current > safeDeadband -> LiveFlowOperatingMode.CHARGING
            current < -safeDeadband -> LiveFlowOperatingMode.DISCHARGING
            else -> LiveFlowOperatingMode.IDLE
        }
    }

    /**
     * Resolves genuine pack power in watts from [RemoteTelemetryFrame.packPowerW],
     * falling back to `packVoltageV * packCurrentA` only when both are finite.
     */
    fun resolveEffectivePowerW(telemetry: RemoteTelemetryFrame?): Double? {
        if (telemetry == null) return null
        if (telemetry.packPowerW.isFinite()) return telemetry.packPowerW
        val v = telemetry.packVoltageV
        val i = telemetry.packCurrentA
        if (v.isFinite() && i.isFinite()) {
            val product = v * i
            if (product.isFinite()) return product
        }
        return null
    }

    fun formatVoltage(voltageV: Double?): String {
        if (voltageV == null || !voltageV.isFinite()) return "--"
        return String.format(Locale.US, "%.2f V", voltageV)
    }

    fun formatCurrent(
        currentA: Double?,
        includePositiveSign: Boolean = true,
        compactIdleZero: Boolean = false
    ): String {
        if (currentA == null || !currentA.isFinite()) return "--"
        val magnitude = abs(currentA)
        if (compactIdleZero && magnitude < 0.005) return "0.00 A"
        val sign = when {
            currentA > 0.0 && includePositiveSign -> "+"
            currentA < 0.0 -> "-"
            else -> ""
        }
        return if (magnitude in 0.001..0.0999) {
            val ma = (magnitude * 1000.0).roundToInt()
            "$sign$ma mA"
        } else {
            val formatted = String.format(Locale.US, "%.2f", magnitude)
            "$sign$formatted A"
        }
    }

    fun formatPower(
        powerW: Double?,
        includeSign: Boolean = false,
        useAbsolute: Boolean = true
    ): String {
        if (powerW == null || !powerW.isFinite()) return "--"
        val raw = if (useAbsolute) abs(powerW) else powerW
        val magnitude = abs(raw)
        val sign = when {
            includeSign && powerW > 0.5 -> "+"
            includeSign && powerW < -0.5 -> "-"
            !useAbsolute && raw < -0.5 -> "-"
            else -> ""
        }
        return if (magnitude >= 1000.0) {
            val formatted = String.format(Locale.US, "%.2f", magnitude / 1000.0)
            "$sign$formatted kW"
        } else {
            val rounded = magnitude.roundToInt()
            "$sign$rounded W"
        }
    }

    /**
     * Extracts up to [maxPoints] genuine finite values ordered chronologically.
     * Returns an empty list when fewer than 2 real points exist so sparklines never fabricate data.
     */
    fun extractGenuineSparklineSeries(
        samples: List<TelemetryHistorySample>,
        maxPoints: Int = 36,
        selector: (TelemetryHistorySample) -> Double
    ): List<Double> {
        if (samples.size < 2 || maxPoints < 2) return emptyList()
        val finitePoints = ArrayList<Pair<Long, Double>>(minOf(samples.size, maxPoints * 2))
        for (i in samples.indices) {
            val s = samples[i]
            if (s.timestampMs <= 0L) continue
            val value = selector(s)
            if (value.isFinite()) {
                finitePoints.add(s.timestampMs to value)
            }
        }
        if (finitePoints.size < 2) return emptyList()
        finitePoints.sortBy { it.first }
        val startIdx = (finitePoints.size - maxPoints).coerceAtLeast(0)
        val result = ArrayList<Double>(finitePoints.size - startIdx)
        for (i in startIdx until finitePoints.size) {
            result.add(finitePoints[i].second)
        }
        return if (result.size >= 2) result else emptyList()
    }
}

/**
 * Dynamic, theme-aware Live Energy Flow visualization for GIGAPOWERBMS.
 *
 * Physical central battery enclosure reproduces the GigaPower white front casing,
 * black right-side enclosure, blue digital LCD, vertical lower ventilation slots,
 * metallic top handles, red/black side terminals, and prominent GigaPower branding
 * using lightweight Compose Canvas vector geometry.
 *
 * Hardware integrity:
 * - Driven strictly by genuine JK BMS telemetry via [RemoteTelemetryFrame] and optional
 *   genuine [historySamples].
 * - Left (Grid/Solar) and Right (Home Load) cards represent the JK BMS charge and discharge
 *   paths ONLY — no solar generation, grid wattage, or inverter load sensors are fabricated.
 * - Directional dual-wire flow animations run ONLY while telemetry is live and active
 *   (|packCurrentA| > [currentDeadbandA]); idle, stale, offline, waiting, and collapsed
 *   states run zero continuous animation loops.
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
    modifier: Modifier = Modifier,
    historySamples: List<TelemetryHistorySample> = emptyList(),
    currentDeadbandA: Double = DEFAULT_ENERGY_FLOW_DEADBAND_A
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val safeDeadband = remember(currentDeadbandA) {
        if (currentDeadbandA.isFinite() && currentDeadbandA >= 0.0) {
            currentDeadbandA
        } else {
            DEFAULT_ENERGY_FLOW_DEADBAND_A
        }
    }

    val operatingMode = LiveEnergyFlowEvaluator.resolveOperatingMode(
        telemetry = telemetry,
        gatewayOnline = gatewayHealth.isOnline,
        freshnessState = freshness.state,
        deadbandA = safeDeadband
    )
    val isCharging = operatingMode == LiveFlowOperatingMode.CHARGING
    val isDischarging = operatingMode == LiveFlowOperatingMode.DISCHARGING
    val isIdle = operatingMode == LiveFlowOperatingMode.IDLE
    val isStale = operatingMode == LiveFlowOperatingMode.STALE
    val isOffline = operatingMode == LiveFlowOperatingMode.OFFLINE
    val isWaiting = operatingMode == LiveFlowOperatingMode.WAITING
    val isLive = isCharging || isDischarging || isIdle
    val hasFault = (telemetry?.alarmCount ?: 0) > 0

    // Theme-derived semantic tones (distinct charge vs discharge across all 4 themes).
    val chargeColor = p.positive
    val dischargeColor = resolveDischargeAccent(p)
    val voltageColor = if (p.id == GigaPowerThemeId.CYBER_PURPLE) p.accent2 else p.accent
    val warningColor = p.warning
    val dangerColor = p.danger
    val mutedColor = p.textMuted

    val stateAccent by animateColorAsState(
        targetValue = when {
            hasFault -> dangerColor
            isOffline -> mutedColor
            isStale -> warningColor
            isCharging -> chargeColor
            isDischarging -> dischargeColor
            isIdle -> p.accent
            else -> mutedColor
        },
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "gigaFlowStateAccent"
    )

    val liveBadgeColor = when {
        hasFault -> dangerColor
        isLive -> chargeColor
        isStale -> warningColor
        isWaiting -> dischargeColor
        else -> mutedColor
    }

    val socInt = telemetry?.socPercent
        ?.takeIf { it.isFinite() }
        ?.roundToInt()
        ?.coerceIn(0, 100)
    val effectivePowerW = LiveEnergyFlowEvaluator.resolveEffectivePowerW(telemetry)
    val currentA = telemetry?.packCurrentA?.takeIf { it.isFinite() }
    val voltageV = telemetry?.packVoltageV?.takeIf { it.isFinite() }

    // Genuine sparkline series extracted strictly from recorded TelemetryHistorySample values.
    val voltageSeries = remember(historySamples) {
        LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(historySamples) { it.packVoltageV }
    }
    val currentSeries = remember(historySamples) {
        LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(historySamples) { it.packCurrentA }
    }
    val powerSeries = remember(historySamples) {
        LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(historySamples) { s ->
            if (s.packPowerW.isFinite()) abs(s.packPowerW)
            else if (s.packVoltageV.isFinite() && s.packCurrentA.isFinite()) {
                abs(s.packVoltageV * s.packCurrentA)
            } else {
                Double.NaN
            }
        }
    }

    // Single lightweight infinite transition ONLY while actively charging or discharging live.
    val isFlowAnimating = isLive && (isCharging || isDischarging)
    val flowPhase = if (isFlowAnimating) {
        val transition = rememberInfiniteTransition(label = "giga_energy_flow_transition")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1650, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "giga_energy_flow_phase"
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

    val outerBgTop = if (isDark) p.surface else p.surface
    val outerBgBottom = if (isDark) p.inset else p.canvas
    val cardBorder = when {
        hasFault -> dangerColor.copy(alpha = 0.65f)
        isStale -> warningColor.copy(alpha = 0.55f)
        isFlowAnimating -> stateAccent.copy(alpha = if (isDark) 0.42f else 0.36f)
        else -> p.border
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 1.dp else 3.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(outerBgTop, outerBgBottom)))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. TOP STATUS STRIP (Theme-aware header banner matching reference hierarchy)
            FlowStatusHeaderStrip(
                statusWord = operatingMode.statusWord,
                badgeText = if (hasFault) "${telemetry?.alarmCount ?: 0} FLT" else operatingMode.shortBadge,
                liveBadgeColor = liveBadgeColor,
                stateAccent = stateAccent,
                timestampText = lastTimestampText,
                ageText = ageText,
                rtdbConnected = rtdbConnected,
                isCharging = isCharging,
                isDischarging = isDischarging,
                socInt = socInt
            )

            // Optional stale / offline notice strip
            AnimatedVisibility(
                visible = isStale || isOffline,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val warnColor = if (isStale) warningColor else dangerColor
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(warnColor.copy(alpha = if (isDark) 0.14f else 0.10f))
                        .border(1.dp, warnColor.copy(alpha = 0.44f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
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
                            "Stale telemetry (${freshness.label}) — directional flow paused until fresh packet arrives."
                        } else {
                            "Gateway offline (${gatewayHealth.bmsLinkLabel}) — displaying last received values."
                        },
                        color = if (isDark) p.textPrimary else warnColor,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. MAIN DYNAMIC ENERGY FLOW STAGE
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            if (isDark) {
                                listOf(
                                    p.inset,
                                    p.canvas,
                                    p.inset
                                )
                            } else {
                                listOf(
                                    p.inset.copy(alpha = 0.85f),
                                    p.surface,
                                    p.inset.copy(alpha = 0.72f)
                                )
                            }
                        )
                    )
                    .border(1.dp, p.border.copy(alpha = if (isDark) 0.9f else 0.85f), RoundedCornerShape(20.dp))
            ) {
                val compact = maxWidth < 338.dp
                val nodeCardWidth = if (compact) 76.dp else 88.dp
                val nodeCardHeight = if (compact) 142.dp else 158.dp
                val wireWidth = if (compact) 28.dp else 36.dp
                val batteryHeight = if (compact) 168.dp else 188.dp

                val ambientGlowColor = when {
                    hasFault -> dangerColor
                    isCharging -> chargeColor
                    isDischarging -> dischargeColor
                    isStale -> warningColor
                    isOffline -> mutedColor
                    else -> p.accent
                }

                // Subtle background radial illumination & floor ring beneath the GigaPower battery
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val phase = flowPhase.value
                    val pulse = if (isFlowAnimating) {
                        0.88f + 0.12f * sin(phase * 2.0 * PI).toFloat()
                    } else {
                        1f
                    }
                    val centerX = size.width * 0.5f
                    val centerY = size.height * 0.44f
                    val glowRadius = (size.width * 0.42f).coerceAtLeast(1f)
                    val baseAlpha = when {
                        isFlowAnimating -> if (isDark) 0.22f else 0.16f
                        isIdle -> if (isDark) 0.11f else 0.08f
                        else -> if (isDark) 0.08f else 0.05f
                    } * pulse

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ambientGlowColor.copy(alpha = baseAlpha),
                                p.accent.copy(alpha = baseAlpha * 0.35f),
                                Color.Transparent
                            ),
                            center = Offset(centerX, centerY),
                            radius = glowRadius
                        ),
                        center = Offset(centerX, centerY),
                        radius = glowRadius
                    )

                    // subtle grid horizon lines (very light, futuristic depth)
                    val gridLineColor = p.grid.copy(alpha = if (isDark) 0.22f else 0.28f)
                    val horizonY = size.height * 0.60f
                    drawLine(
                        color = gridLineColor,
                        start = Offset(0f, horizonY),
                        end = Offset(size.width, horizonY),
                        strokeWidth = 1f
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (compact) 6.dp else 10.dp,
                            vertical = if (compact) 12.dp else 14.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Horizontal 3-node diagram with dual-wire electrical pathways
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val chargeMosOn = telemetry?.chargeMosfetOn
                        val dischargeMosOn = telemetry?.dischargeMosfetOn

                        // LEFT NODE: GRID + Solar (BMS Charge Path)
                        EnergyEndpointNodeCard(
                            title = "GRID",
                            subtitle = "+ Solar",
                            readingLabel = when {
                                isCharging -> "Charging"
                                chargeMosOn == false -> "MOS OFF"
                                chargeMosOn == true -> "MOS ON"
                                else -> "Charge Path"
                            },
                            currentText = if (isCharging) {
                                LiveEnergyFlowEvaluator.formatCurrent(currentA, includePositiveSign = true)
                            } else {
                                "--"
                            },
                            powerText = if (isCharging) {
                                LiveEnergyFlowEvaluator.formatPower(effectivePowerW, includeSign = true, useAbsolute = true)
                            } else {
                                "--"
                            },
                            accentColor = chargeColor,
                            isActive = isCharging,
                            isMosOff = chargeMosOn == false,
                            compact = compact,
                            modifier = Modifier
                                .width(nodeCardWidth)
                                .height(nodeCardHeight),
                            illustration = {
                                GridSolarIllustration(
                                    primaryColor = if (isCharging) chargeColor else if (isDark) p.textPrimary else p.accent2,
                                    secondaryColor = if (isCharging) p.positive else p.accent,
                                    sunColor = p.warning,
                                    mutedColor = p.textMuted,
                                    isDim = chargeMosOn == false || isOffline,
                                    modifier = Modifier.size(if (compact) 46.dp else 54.dp)
                                )
                            }
                        )

                        // LEFT DUAL-WIRE PATHWAY: Grid/Solar -> GigaPower Battery
                        DualRailEnergyPathway(
                            active = isCharging,
                            enabled = chargeMosOn != false && !isOffline,
                            isRightSide = false,
                            activeColor = chargeColor,
                            inactiveColor = p.border.copy(alpha = if (isDark) 0.9f else 1f),
                            badgeSurfaceColor = if (isDark) p.inset else p.surface,
                            phaseProvider = { flowPhase.value },
                            modifier = Modifier
                                .width(wireWidth)
                                .height(batteryHeight * 0.80f)
                        )

                        // CENTER: REALISTIC 3D GIGAPOWER BATTERY ENCLOSURE
                        GigaPowerBatteryEnclosure(
                            socPercent = socInt,
                            operatingMode = operatingMode,
                            hasFault = hasFault,
                            voltageV = voltageV,
                            ringColor = ambientGlowColor,
                            isFlowAnimating = isFlowAnimating,
                            phaseProvider = { flowPhase.value },
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .height(batteryHeight)
                        )

                        // RIGHT DUAL-WIRE PATHWAY: GigaPower Battery -> Home Load
                        DualRailEnergyPathway(
                            active = isDischarging,
                            enabled = dischargeMosOn != false && !isOffline,
                            isRightSide = true,
                            activeColor = dischargeColor,
                            inactiveColor = p.border.copy(alpha = if (isDark) 0.9f else 1f),
                            badgeSurfaceColor = if (isDark) p.inset else p.surface,
                            phaseProvider = { flowPhase.value },
                            modifier = Modifier
                                .width(wireWidth)
                                .height(batteryHeight * 0.80f)
                        )

                        // RIGHT NODE: Home Load (BMS Discharge Path)
                        EnergyEndpointNodeCard(
                            title = "Home Load",
                            subtitle = null,
                            readingLabel = when {
                                isDischarging -> "Discharging"
                                dischargeMosOn == false -> "MOS OFF"
                                dischargeMosOn == true -> "MOS ON"
                                else -> "Load Path"
                            },
                            currentText = if (isDischarging) {
                                LiveEnergyFlowEvaluator.formatCurrent(currentA, includePositiveSign = false)
                            } else {
                                "--"
                            },
                            powerText = if (isDischarging) {
                                LiveEnergyFlowEvaluator.formatPower(effectivePowerW, includeSign = false, useAbsolute = true)
                            } else {
                                "--"
                            },
                            accentColor = dischargeColor,
                            isActive = isDischarging,
                            isMosOff = dischargeMosOn == false,
                            compact = compact,
                            modifier = Modifier
                                .width(nodeCardWidth)
                                .height(nodeCardHeight),
                            illustration = {
                                HomeLoadHouseIllustration(
                                    roofColor = if (isDischarging) dischargeColor else p.accent2,
                                    wallColor = if (isDark) Color(0xFFD8E4F0) else Color(0xFFF1F5F9),
                                    windowGlowColor = p.warning,
                                    foliageColor = p.positive,
                                    outlineColor = if (isDark) p.border else p.textMuted.copy(alpha = 0.55f),
                                    lightsOn = dischargeMosOn == true && !isOffline,
                                    isDim = dischargeMosOn == false || isOffline,
                                    modifier = Modifier.size(if (compact) 46.dp else 54.dp)
                                )
                            }
                        )
                    }

                    // 3. CENTER OPERATING-STATE BANNER PILL
                    val deadbandLabel = String.format(Locale.US, "%.2f", safeDeadband)
                    val bannerText = when {
                        hasFault -> "Protection fault active · ${telemetry?.alarmCount ?: 0} alarm(s)"
                        isOffline -> "Gateway offline · flow paused"
                        isStale -> "Telemetry stale · flow paused"
                        isCharging -> "Charging battery (BMS) · ${LiveEnergyFlowEvaluator.formatPower(effectivePowerW)}"
                        isDischarging -> "Discharging to load (BMS) · ${LiveEnergyFlowEvaluator.formatPower(effectivePowerW)}"
                        isIdle -> "Standby · Idle (±$deadbandLabel A deadband)"
                        else -> "Awaiting live JK BMS telemetry"
                    }
                    val bannerIcon = when {
                        hasFault -> Icons.Rounded.WarningAmber
                        isOffline -> Icons.Rounded.ErrorOutline
                        isStale -> Icons.Rounded.Schedule
                        isCharging -> Icons.Rounded.Bolt
                        isDischarging -> Icons.Rounded.Power
                        isIdle -> Icons.Rounded.VerifiedUser
                        else -> Icons.Rounded.Info
                    }
                    OperatingStateBannerPill(
                        text = bannerText,
                        icon = bannerIcon,
                        accentColor = stateAccent,
                        compact = compact
                    )
                }
            }

            // 4. THREE LIVE METRIC CARDS (VOLTAGE, CURRENT, POWER) WITH GENUINE SPARKLINES
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveMetricSparkCard(
                    icon = Icons.Rounded.Speed,
                    label = "VOLTAGE",
                    value = LiveEnergyFlowEvaluator.formatVoltage(voltageV),
                    accentColor = voltageColor,
                    valueColor = if (isOffline && voltageV == null) p.textMuted else voltageColor,
                    series = voltageSeries,
                    modifier = Modifier.weight(1f)
                )
                LiveMetricSparkCard(
                    icon = Icons.Rounded.ShowChart,
                    label = "CURRENT",
                    value = LiveEnergyFlowEvaluator.formatCurrent(currentA, includePositiveSign = true, compactIdleZero = true),
                    accentColor = when {
                        isCharging -> chargeColor
                        isDischarging -> dischargeColor
                        else -> p.accent
                    },
                    valueColor = when {
                        hasFault -> dangerColor
                        isCharging -> chargeColor
                        isDischarging -> dischargeColor
                        else -> p.textPrimary
                    },
                    series = currentSeries,
                    modifier = Modifier.weight(1f)
                )
                LiveMetricSparkCard(
                    icon = Icons.Rounded.Bolt,
                    label = "POWER",
                    value = LiveEnergyFlowEvaluator.formatPower(effectivePowerW, includeSign = false, useAbsolute = true),
                    accentColor = when {
                        hasFault -> dangerColor
                        isCharging -> chargeColor
                        isDischarging -> dischargeColor
                        else -> voltageColor
                    },
                    valueColor = when {
                        hasFault -> dangerColor
                        isCharging -> chargeColor
                        isDischarging -> dischargeColor
                        else -> p.textPrimary
                    },
                    series = powerSeries,
                    modifier = Modifier.weight(1f)
                )
            }

            // 5. Optional compact BMS diagnostics strip (strictly genuine fields if available)
            val cellSpreadMv = telemetry?.cellDiffMv?.takeIf { it.isFinite() && it >= 0.0 }
            val mosTempC = telemetry?.mosfetTempC?.takeIf { it.isFinite() }
            if (cellSpreadMv != null || mosTempC != null || cycleDisplay.value != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.inset.copy(alpha = if (isDark) 0.72f else 0.75f))
                        .border(1.dp, p.border.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cellSpreadMv != null) {
                        val spreadText = "${cellSpreadMv.roundToInt()} mV"
                        MiniDiagItem(
                            label = "CELL Δ",
                            value = spreadText,
                            valueColor = if (cellSpreadMv >= 60.0) warningColor else p.textPrimary
                        )
                    }
                    if (mosTempC != null) {
                        val mosText = String.format(Locale.US, "%.1f°C", mosTempC)
                        MiniDiagItem(
                            label = "MOS",
                            value = mosText,
                            valueColor = if (mosTempC >= 65.0) dangerColor else p.textPrimary
                        )
                    }
                    if (cycleDisplay.value != null) {
                        MiniDiagItem(
                            label = "CYCLES",
                            value = cycleDisplay.valueText,
                            valueColor = p.textPrimary
                        )
                    }
                }
            }

            // 6. BOTTOM PATH LEGEND
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.inset.copy(alpha = if (isDark) 0.80f else 0.80f))
                    .border(1.dp, p.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(
                    dotColor = chargeColor,
                    label = "Charge → Batt",
                    active = isCharging
                )
                LegendChip(
                    dotColor = dischargeColor,
                    label = "Batt → Load",
                    active = isDischarging
                )
                LegendChip(
                    dotColor = mutedColor,
                    label = "Idle / Standby",
                    active = isIdle
                )
            }

            // 7. HONEST TELEMETRY DISCLAIMER STRIP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.inset.copy(alpha = if (isDark) 0.68f else 0.65f))
                    .border(1.dp, p.border.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Sensor scope notice",
                    tint = p.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "JK BMS charge & discharge paths only · No solar/grid/inverter sensors reported",
                    color = p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun resolveDischargeAccent(palette: GigaPowerPalette): Color {
    return when (palette.id) {
        GigaPowerThemeId.CYBER_PURPLE -> palette.accent2
        GigaPowerThemeId.EMERALD_PRO -> Color(0xFF38BDF8)
        GigaPowerThemeId.MIDNIGHT_BLUE -> palette.accent2
        GigaPowerThemeId.ARCTIC_LIGHT -> palette.accent
    }
}

@Composable
private fun FlowStatusHeaderStrip(
    statusWord: String,
    badgeText: String,
    liveBadgeColor: Color,
    stateAccent: Color,
    timestampText: String,
    ageText: String,
    rtdbConnected: Boolean,
    isCharging: Boolean,
    isDischarging: Boolean,
    socInt: Int?
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    if (isDark) {
                        listOf(p.surface, p.inset, p.surface)
                    } else {
                        listOf(p.inset.copy(alpha = 0.72f), p.surface, p.inset.copy(alpha = 0.60f))
                    }
                )
            )
            .border(1.dp, p.border, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            // Glowing circular battery status ring
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(liveBadgeColor.copy(alpha = if (isDark) 0.14f else 0.12f))
                    .border(2.dp, liveBadgeColor.copy(alpha = 0.85f), CircleShape)
                    .semantics {
                        contentDescription = "Telemetry status: $statusWord, operating state: $badgeText"
                    },
                contentAlignment = Alignment.Center
            ) {
                MiniBatteryGlyph(
                    fillRatio = ((socInt ?: 0) / 100f).coerceIn(0f, 1f),
                    hasSoc = socInt != null,
                    tint = liveBadgeColor,
                    isCharging = isCharging,
                    isDischarging = isDischarging,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Live Energy Flow",
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = statusWord,
                        color = liveBadgeColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "· $timestampText · $ageText",
                        color = p.textMuted,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (rtdbConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                contentDescription = if (rtdbConnected) "Cloud connected" else "Cloud offline",
                tint = if (rtdbConnected) p.positive else p.textMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(21.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(stateAccent.copy(alpha = if (isDark) 0.16f else 0.12f))
                    .border(1.3.dp, stateAccent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    color = stateAccent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MiniBatteryGlyph(
    fillRatio: Float,
    hasSoc: Boolean,
    tint: Color,
    isCharging: Boolean,
    isDischarging: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val bodyLeft = w * 0.22f
        val bodyTop = h * 0.18f
        val bodyW = w * 0.56f
        val bodyH = h * 0.74f

        // Cap
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.08f),
            size = Size(w * 0.28f, h * 0.10f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        // Outer shell
        drawRoundRect(
            color = tint,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(3f, 3f),
            style = Stroke(width = 1.6.dp.toPx())
        )
        if (hasSoc && fillRatio.isFinite()) {
            val innerPad = 2.2.dp.toPx()
            val innerW = (bodyW - innerPad * 2f).coerceAtLeast(1f)
            val innerMaxH = (bodyH - innerPad * 2f).coerceAtLeast(1f)
            val fillH = (innerMaxH * fillRatio.coerceIn(0.08f, 1f))
            drawRoundRect(
                color = tint.copy(alpha = if (isCharging || isDischarging) 0.90f else 0.65f),
                topLeft = Offset(bodyLeft + innerPad, bodyTop + innerPad + (innerMaxH - fillH)),
                size = Size(innerW, fillH),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
        }
    }
}

@Composable
private fun EnergyEndpointNodeCard(
    title: String,
    subtitle: String?,
    readingLabel: String,
    currentText: String,
    powerText: String,
    accentColor: Color,
    isActive: Boolean,
    isMosOff: Boolean,
    compact: Boolean,
    illustration: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val borderColor = when {
        isActive -> accentColor
        isMosOff -> p.danger.copy(alpha = 0.60f)
        else -> p.border.copy(alpha = if (isDark) 0.95f else 1f)
    }
    val cardTop = if (isDark) p.surface else p.surface
    val cardBottom = if (isDark) p.inset else p.inset.copy(alpha = 0.65f)
    val metricBg = if (isDark) {
        p.canvas.copy(alpha = 0.85f)
    } else {
        p.inset.copy(alpha = 0.92f)
    }
    val valueTint = when {
        isActive -> accentColor
        isMosOff -> p.danger
        else -> p.textMuted
    }

    Column(
        modifier = modifier
            .shadow(
                elevation = if (isActive && !isDark) 5.dp else if (!isDark) 2.dp else 0.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = borderColor.copy(alpha = 0.35f),
                spotColor = borderColor.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
            .background(
                if (isActive) accentColor.copy(alpha = if (isDark) 0.11f else 0.06f)
                else Color.Transparent
            )
            .border(
                width = if (isActive) 1.7.dp else 1.1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        illustration()

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = p.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 9.5.sp else 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = if (isActive) accentColor else p.textMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 8.sp else 9.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Inner reading box (strictly genuine BMS readings when active, "--" otherwise)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(metricBg)
                .border(
                    width = 0.9.dp,
                    color = if (isActive) accentColor.copy(alpha = 0.45f) else p.border.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = readingLabel,
                color = if (isActive) accentColor else if (isMosOff) p.danger else p.textMuted,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 7.5.sp else 8.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = currentText,
                color = valueTint,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 9.sp else 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = powerText,
                color = if (isActive) p.textPrimary else p.textMuted,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 7.8.sp else 8.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dual-rail rounded electrical pathway connecting Left/Right nodes to the central GigaPower battery.
 * Displays circular (+) and (-) badges and animates directional chevrons ONLY when [active] is true.
 */
@Composable
private fun DualRailEnergyPathway(
    active: Boolean,
    enabled: Boolean,
    isRightSide: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    badgeSurfaceColor: Color,
    phaseProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val railColor = when {
        active -> activeColor
        enabled -> inactiveColor
        else -> inactiveColor.copy(alpha = 0.45f)
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val midY = h * 0.50f
            val topRailY = h * 0.14f
            val botRailY = h * 0.86f
            val innerTopY = midY - h * 0.08f
            val innerBotY = midY + h * 0.08f
            val leftX = 0f
            val rightX = w
            val padX = (w * 0.24f).coerceAtLeast(5.dp.toPx())
            val bendX1 = if (!isRightSide) padX else rightX - padX
            val bendX2 = if (!isRightSide) rightX - padX else padX

            // Upper positive rail points (always ordered left -> right so flow matches direction!)
            val topPoints = if (!isRightSide) {
                listOf(
                    Offset(leftX, innerTopY),
                    Offset(bendX1, innerTopY),
                    Offset(bendX1, topRailY),
                    Offset(bendX2, topRailY),
                    Offset(bendX2, innerTopY),
                    Offset(rightX, innerTopY)
                )
            } else {
                listOf(
                    Offset(leftX, innerTopY),
                    Offset(bendX2, innerTopY),
                    Offset(bendX2, topRailY),
                    Offset(bendX1, topRailY),
                    Offset(bendX1, innerTopY),
                    Offset(rightX, innerTopY)
                )
            }

            // Lower negative rail points (always ordered left -> right!)
            val botPoints = if (!isRightSide) {
                listOf(
                    Offset(leftX, innerBotY),
                    Offset(bendX1, innerBotY),
                    Offset(bendX1, botRailY),
                    Offset(bendX2, botRailY),
                    Offset(bendX2, innerBotY),
                    Offset(rightX, innerBotY)
                )
            } else {
                listOf(
                    Offset(leftX, innerBotY),
                    Offset(bendX2, innerBotY),
                    Offset(bendX2, botRailY),
                    Offset(bendX1, botRailY),
                    Offset(bendX1, innerBotY),
                    Offset(rightX, innerBotY)
                )
            }

            val topPath = buildPolylinePath(topPoints)
            val botPath = buildPolylinePath(botPoints)

            // Outer glow rail when active
            if (active) {
                drawPath(
                    path = topPath,
                    color = railColor.copy(alpha = 0.28f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = botPath,
                    color = railColor.copy(alpha = 0.28f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Primary rail strokes
            val strokeW = if (active) 2.4.dp.toPx() else 1.8.dp.toPx()
            drawPath(
                path = topPath,
                color = railColor.copy(alpha = if (active) 0.92f else 0.55f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = botPath,
                color = railColor.copy(alpha = if (active) 0.92f else 0.55f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Animated glowing particles + directional chevrons along the rails ONLY when active
            if (active) {
                val phase = phaseProvider().coerceIn(0f, 1f)
                val particleCount = 3
                for (i in 0 until particleCount) {
                    val t = (phase + i.toFloat() / particleCount.toFloat()) % 1f
                    drawPointAndChevronOnPolyline(
                        points = topPoints,
                        fraction = t,
                        color = railColor,
                        arrowSize = 3.6.dp.toPx()
                    )
                    drawPointAndChevronOnPolyline(
                        points = botPoints,
                        fraction = (t + 0.16f) % 1f,
                        color = railColor,
                        arrowSize = 3.6.dp.toPx()
                    )
                }
            }

            // Circular (+) and (-) polarity terminal badges on the battery-side vertical bus rails
            val badgeRadius = 6.2.dp.toPx()
            val badgeX = bendX2
            val posBadgeCenter = Offset(badgeX, topRailY + (innerTopY - topRailY) * 0.42f)
            val negBadgeCenter = Offset(badgeX, botRailY - (botRailY - innerBotY) * 0.42f)

            drawPolarityBadge(
                center = posBadgeCenter,
                radius = badgeRadius,
                isPositive = true,
                strokeColor = railColor,
                fillColor = badgeSurfaceColor
            )
            drawPolarityBadge(
                center = negBadgeCenter,
                radius = badgeRadius,
                isPositive = false,
                strokeColor = railColor,
                fillColor = badgeSurfaceColor
            )
        }
    }
}

private fun buildPolylinePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        path.lineTo(points[i].x, points[i].y)
    }
    return path
}

private fun DrawScope.drawPointAndChevronOnPolyline(
    points: List<Offset>,
    fraction: Float,
    color: Color,
    arrowSize: Float
) {
    if (points.size < 2 || !fraction.isFinite()) return
    var totalLen = 0f
    val segLens = FloatArray(points.size - 1)
    for (i in 0 until points.size - 1) {
        val len = hypot(points[i + 1].x - points[i].x, points[i + 1].y - points[i].y)
        segLens[i] = len
        totalLen += len
    }
    if (totalLen <= 0.5f) return

    var remaining = fraction.coerceIn(0f, 1f) * totalLen
    for (i in segLens.indices) {
        val seg = segLens[i]
        if (remaining <= seg || i == segLens.lastIndex) {
            val localT = if (seg > 0.01f) (remaining / seg).coerceIn(0f, 1f) else 0f
            val a = points[i]
            val b = points[i + 1]
            val px = a.x + (b.x - a.x) * localT
            val py = a.y + (b.y - a.y) * localT
            val angle = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())

            // Glowing dot core
            drawCircle(
                color = color.copy(alpha = 0.45f),
                radius = arrowSize * 1.45f,
                center = Offset(px, py)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = arrowSize * 0.55f,
                center = Offset(px, py)
            )

            // Crisp directional chevron pointing along travel direction
            val backAngle1 = angle + 2.45
            val backAngle2 = angle - 2.45
            val p1 = Offset(
                px + (cos(backAngle1) * arrowSize).toFloat(),
                py + (sin(backAngle1) * arrowSize).toFloat()
            )
            val p2 = Offset(
                px + (cos(backAngle2) * arrowSize).toFloat(),
                py + (sin(backAngle2) * arrowSize).toFloat()
            )
            val chevron = Path().apply {
                moveTo(p1.x, p1.y)
                lineTo(px, py)
                lineTo(p2.x, p2.y)
            }
            drawPath(
                path = chevron,
                color = Color.White.copy(alpha = 0.92f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            return
        }
        remaining -= seg
    }
}

private fun DrawScope.drawPolarityBadge(
    center: Offset,
    radius: Float,
    isPositive: Boolean,
    strokeColor: Color,
    fillColor: Color
) {
    drawCircle(color = fillColor, radius = radius, center = center)
    drawCircle(
        color = strokeColor,
        radius = radius,
        center = center,
        style = Stroke(width = 1.3.dp.toPx())
    )
    val arm = radius * 0.48f
    drawLine(
        color = strokeColor,
        start = Offset(center.x - arm, center.y),
        end = Offset(center.x + arm, center.y),
        strokeWidth = 1.3.dp.toPx(),
        cap = StrokeCap.Round
    )
    if (isPositive) {
        drawLine(
            color = strokeColor,
            start = Offset(center.x, center.y - arm),
            end = Offset(center.x, center.y + arm),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Central 3D-perspective GigaPower battery enclosure matching the supplied physical hardware design:
 * - White beveled front casing with GigaPower® branding & prominent live SOC %
 * - Black matte right-side enclosure with depth perspective & cable gland details
 * - Metallic top carry handles (left & right)
 * - Blue digital LCD display on the upper-right black front panel
 * - Crisp vertical black ventilation slots on the lower-right front panel
 * - Red positive (+) and black negative (−) side terminal lugs
 * - Theme & state-reactive glowing floor ring underneath the battery
 */
@Composable
private fun GigaPowerBatteryEnclosure(
    socPercent: Int?,
    operatingMode: LiveFlowOperatingMode,
    hasFault: Boolean,
    voltageV: Double?,
    ringColor: Color,
    isFlowAnimating: Boolean,
    phaseProvider: () -> Float,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark
    val isOffline = operatingMode == LiveFlowOperatingMode.OFFLINE
    val isStale = operatingMode == LiveFlowOperatingMode.STALE
    val isCharging = operatingMode == LiveFlowOperatingMode.CHARGING
    val isDischarging = operatingMode == LiveFlowOperatingMode.DISCHARGING
    val hasValidSoc = socPercent != null

    val socFillTarget = ((socPercent ?: 0) / 100f).coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = socFillTarget,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "gigaBatterySocBar"
    )

    val socTextColor = when {
        hasFault -> Color(0xFFB91C1C)
        isOffline -> Color(0xFF475569)
        isStale -> Color(0xFFB45309)
        isCharging -> Color(0xFF065F46)
        else -> Color(0xFF0F2B46)
    }
    val socBadgeBg = when {
        hasFault -> Color(0xFFDC2626)
        isOffline -> Color(0xFF64748B)
        isStale -> Color(0xFFD97706)
        isCharging -> Color(0xFF059669)
        isDischarging -> Color(0xFF0284C7)
        else -> Color(0xFF0F766E)
    }
    val lcdGlowColor = when {
        hasFault -> Color(0xFFEF4444)
        isOffline -> Color(0xFF334155)
        isStale -> Color(0xFFF59E0B)
        else -> Color(0xFF0EA5E9)
    }

    val socLabel = when {
        hasFault -> "FAULT"
        isOffline -> "OFFLINE"
        isStale -> "STALE"
        hasValidSoc -> "SOC"
        else -> "WAIT"
    }

    BoxWithConstraints(
        modifier = modifier.semantics {
            contentDescription = "GigaPower battery enclosure, SOC ${socPercent?.let { "$it%" } ?: "unavailable"}, state $socLabel"
        },
        contentAlignment = Alignment.Center
    ) {
        val boxW = maxWidth
        val boxH = maxHeight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val phase = if (isFlowAnimating) phaseProvider() else 0f
            val pulse = if (isFlowAnimating) 0.85f + 0.15f * sin(phase * 2.0 * PI).toFloat() else 1f

            // --- 1. Glowing concentric floor ring beneath the battery ---
            val ringCenterY = h * 0.905f
            val outerRingW = w * 0.96f
            val outerRingH = h * 0.14f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = (if (isDark) 0.36f else 0.24f) * pulse),
                        ringColor.copy(alpha = (if (isDark) 0.14f else 0.08f) * pulse),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.49f, ringCenterY),
                    radius = (outerRingW * 0.56f).coerceAtLeast(1f)
                ),
                topLeft = Offset((w - outerRingW) * 0.48f, ringCenterY - outerRingH * 0.65f),
                size = Size(outerRingW, outerRingH * 1.3f)
            )
            // Crisp glowing ellipse rings
            drawOval(
                color = ringColor.copy(alpha = (if (isFlowAnimating) 0.72f else 0.38f) * pulse),
                topLeft = Offset(w * 0.05f, ringCenterY - h * 0.052f),
                size = Size(w * 0.90f, h * 0.105f),
                style = Stroke(width = 1.9.dp.toPx())
            )
            drawOval(
                color = ringColor.copy(alpha = (if (isFlowAnimating) 0.40f else 0.20f) * pulse),
                topLeft = Offset(w * 0.14f, ringCenterY - h * 0.036f),
                size = Size(w * 0.72f, h * 0.072f),
                style = Stroke(width = 1.1.dp.toPx())
            )

            // --- 2. 3D enclosure geometry coordinates ---
            val frontLeft = w * 0.10f
            val frontTop = h * 0.145f
            val frontRight = w * 0.72f
            val frontBottom = h * 0.855f
            val frontW = frontRight - frontLeft
            val frontH = frontBottom - frontTop

            val backRight = w * 0.90f
            val backTopY = h * 0.108f
            val backBottomY = h * 0.795f
            val topBackLeft = w * 0.27f

            // Grounded shadow beneath chassis
            drawOval(
                color = Color(0x55020617),
                topLeft = Offset(frontLeft - w * 0.02f, frontBottom - h * 0.035f),
                size = Size(backRight - frontLeft + w * 0.03f, h * 0.09f)
            )

            // --- 3. Metallic top carry handles (back-right & front-left) ---
            val handleStroke = (w * 0.024f).coerceAtLeast(2.dp.toPx())
            // Left handle
            drawRoundRect(
                color = Color(0xFF1F2937),
                topLeft = Offset(frontLeft + frontW * 0.16f, frontTop - h * 0.042f),
                size = Size(frontW * 0.28f, h * 0.052f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8))),
                topLeft = Offset(frontLeft + frontW * 0.18f, frontTop - h * 0.038f),
                size = Size(frontW * 0.24f, h * 0.018f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            // Right handle
            drawRoundRect(
                color = Color(0xFF1F2937),
                topLeft = Offset(frontRight - frontW * 0.26f, backTopY - h * 0.008f),
                size = Size(frontW * 0.28f, h * 0.048f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8))),
                topLeft = Offset(frontRight - frontW * 0.24f, backTopY - h * 0.004f),
                size = Size(frontW * 0.24f, h * 0.017f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // --- 4. Top slanted lid (3D perspective dark-rimmed white cap) ---
            val topLidPath = Path().apply {
                moveTo(frontLeft, frontTop)
                lineTo(topBackLeft, backTopY)
                lineTo(backRight, backTopY)
                lineTo(frontRight, frontTop)
                close()
            }
            drawPath(
                path = topLidPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF334155)),
                    start = Offset(frontLeft, backTopY),
                    end = Offset(backRight, frontTop)
                )
            )
            drawPath(
                path = topLidPath,
                color = Color(0x8894A3B8),
                style = Stroke(width = handleStroke * 0.3f)
            )

            // --- 5. Matte black right-side 3D enclosure panel ---
            val sidePanelPath = Path().apply {
                moveTo(frontRight, frontTop)
                lineTo(backRight, backTopY)
                lineTo(backRight, backBottomY)
                lineTo(frontRight, frontBottom)
                close()
            }
            drawPath(
                path = sidePanelPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF27303C), Color(0xFF121821), Color(0xFF090D14)),
                    start = Offset(frontRight, frontTop),
                    end = Offset(backRight, backBottomY)
                )
            )
            drawPath(
                path = sidePanelPath,
                color = Color(0x66475569),
                style = Stroke(width = 1.dp.toPx())
            )

            // Small side indicator / breaker switch & green status dot on right enclosure
            drawRect(
                color = if (isOffline) Color(0xFF475569) else Color(0xFF22C55E),
                topLeft = Offset(frontRight + (backRight - frontRight) * 0.25f, frontTop + frontH * 0.14f),
                size = Size((backRight - frontRight) * 0.30f, frontH * 0.055f)
            )
            drawRect(
                color = Color(0xFF020617),
                topLeft = Offset(frontRight + (backRight - frontRight) * 0.25f, frontTop + frontH * 0.25f),
                size = Size((backRight - frontRight) * 0.42f, frontH * 0.13f)
            )

            // Red Positive (+) side terminal lug
            val lugX = frontRight + (backRight - frontRight) * 0.48f
            val posLugY = frontTop + frontH * 0.56f
            val negLugY = frontTop + frontH * 0.72f
            val lugR = (w * 0.048f).coerceAtLeast(4.5.dp.toPx())
            // Red terminal (+)
            drawCircle(color = Color(0xFF7F1D1D), radius = lugR * 1.18f, center = Offset(lugX + 1.5f, posLugY + 1.5f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C)),
                    center = Offset(lugX - lugR * 0.3f, posLugY - lugR * 0.3f),
                    radius = lugR * 1.3f
                ),
                radius = lugR,
                center = Offset(lugX, posLugY)
            )
            drawCircle(color = Color(0xFFFCA5A5), radius = lugR * 0.30f, center = Offset(lugX, posLugY))

            // Black terminal (−)
            drawCircle(color = Color(0xFF020617), radius = lugR * 1.18f, center = Offset(lugX + 1.5f, negLugY + 1.5f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF475569), Color(0xFF0F172A)),
                    center = Offset(lugX - lugR * 0.3f, negLugY - lugR * 0.3f),
                    radius = lugR * 1.3f
                ),
                radius = lugR,
                center = Offset(lugX, negLugY)
            )
            drawCircle(color = Color(0xFF94A3B8), radius = lugR * 0.30f, center = Offset(lugX, negLugY))

            // --- 6. White Front Casing (signature GigaPower hardware look) ---
            val frontCorner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF1F5F9),
                        Color(0xFFE2E8F0)
                    ),
                    startY = frontTop,
                    endY = frontBottom
                ),
                topLeft = Offset(frontLeft, frontTop),
                size = Size(frontW, frontH),
                cornerRadius = frontCorner
            )
            // Subtle crisp border so white casing pops sharply on Arctic Light as well as dark themes
            drawRoundRect(
                color = if (isDark) Color(0x55FFFFFF) else Color(0xFF94A3B8),
                topLeft = Offset(frontLeft, frontTop),
                size = Size(frontW, frontH),
                cornerRadius = frontCorner,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // --- 7. Right-side black fascia strip on front face (holds Blue LCD + Lower Vent Pattern) ---
            val fasciaLeft = frontLeft + frontW * 0.62f
            val fasciaW = frontW * 0.33f
            val fasciaTop = frontTop + frontH * 0.055f
            val fasciaH = frontH * 0.89f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1F2937), Color(0xFF0F172A), Color(0xFF111827))
                ),
                topLeft = Offset(fasciaLeft, fasciaTop),
                size = Size(fasciaW, fasciaH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )

            // Blue Digital LCD Display at upper end of black fascia
            val lcdPadX = fasciaW * 0.14f
            val lcdLeft = fasciaLeft + lcdPadX
            val lcdTop = fasciaTop + fasciaH * 0.06f
            val lcdW = fasciaW - lcdPadX * 2f
            val lcdH = fasciaH * 0.16f
            // Soft screen glow
            drawRoundRect(
                color = lcdGlowColor.copy(alpha = if (isOffline) 0.08f else 0.30f),
                topLeft = Offset(lcdLeft - 2.dp.toPx(), lcdTop - 2.dp.toPx()),
                size = Size(lcdW + 4.dp.toPx(), lcdH + 4.dp.toPx()),
                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    if (isOffline) {
                        listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                    } else if (isStale) {
                        listOf(Color(0xFF78350F), Color(0xFF451A03))
                    } else if (hasFault) {
                        listOf(Color(0xFF991B1B), Color(0xFF450A0A))
                    } else {
                        listOf(Color(0xFF0284C7), Color(0xFF1D4ED8))
                    }
                ),
                topLeft = Offset(lcdLeft, lcdTop),
                size = Size(lcdW, lcdH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            // Tiny crisp LCD telemetry bars (driven by genuine SOC fill!)
            val barCount = 4
            val barGap = 1.4.dp.toPx()
            val barW = ((lcdW - 5.dp.toPx() - barGap * (barCount - 1)) / barCount).coerceAtLeast(1f)
            val litBars = if (hasValidSoc) (animatedFill * barCount).roundToInt().coerceIn(0, barCount) else 0
            for (i in 0 until barCount) {
                val bx = lcdLeft + 2.5.dp.toPx() + i * (barW + barGap)
                val bh = lcdH * (0.28f + i * 0.08f)
                val by = lcdTop + lcdH - 2.5.dp.toPx() - bh
                drawRect(
                    color = if (i < litBars && !isOffline) {
                        Color(0xFFE0F2FE).copy(alpha = 0.92f)
                    } else {
                        Color(0x33FFFFFF)
                    },
                    topLeft = Offset(bx, by),
                    size = Size(barW, bh)
                )
            }
            // Tiny LCD voltage line indicator when voltage is finite
            if (voltageV != null && !isOffline) {
                drawLine(
                    color = Color(0xCCBAE6FD),
                    start = Offset(lcdLeft + 2.5.dp.toPx(), lcdTop + 3.2.dp.toPx()),
                    end = Offset(lcdLeft + lcdW * 0.72f, lcdTop + 3.2.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // --- 8. Black Vertical-Bar Ventilation Pattern on lower front fascia ---
            val ventStartY = fasciaTop + fasciaH * 0.56f
            val ventEndY = fasciaTop + fasciaH * 0.95f
            val ventAreaH = ventEndY - ventStartY
            val slotCols = 7
            val colStep = (fasciaW - 4.dp.toPx()) / slotCols
            val slotW = (colStep * 0.44f).coerceAtLeast(1.1.dp.toPx())
            for (c in 0 until slotCols) {
                val sx = fasciaLeft + 2.dp.toPx() + c * colStep + (colStep - slotW) * 0.5f
                val heightRatio = when (c % 3) {
                    0 -> 0.88f
                    1 -> 0.66f
                    else -> 0.95f
                }
                val sh = ventAreaH * heightRatio
                val sy = ventEndY - sh
                drawRoundRect(
                    color = Color(0xFF020617),
                    topLeft = Offset(sx, sy),
                    size = Size(slotW, sh),
                    cornerRadius = CornerRadius(slotW * 0.5f, slotW * 0.5f)
                )
                drawRoundRect(
                    color = Color(0x33475569),
                    topLeft = Offset(sx, sy),
                    size = Size(slotW * 0.45f, sh * 0.4f),
                    cornerRadius = CornerRadius(slotW * 0.5f, slotW * 0.5f)
                )
            }

            // Bottom subtle live SOC progress bar etched along the bottom white front bezel
            val barLeft = frontLeft + frontW * 0.08f
            val barTrackW = frontW * 0.48f
            val barTrackH = 3.2.dp.toPx()
            val barY = frontBottom - frontH * 0.09f
            drawRoundRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(barLeft, barY),
                size = Size(barTrackW, barTrackH),
                cornerRadius = CornerRadius(barTrackH * 0.5f, barTrackH * 0.5f)
            )
            if (hasValidSoc && animatedFill > 0.01f) {
                drawRoundRect(
                    color = socBadgeBg,
                    topLeft = Offset(barLeft, barY),
                    size = Size((barTrackW * animatedFill).coerceAtLeast(barTrackH), barTrackH),
                    cornerRadius = CornerRadius(barTrackH * 0.5f, barTrackH * 0.5f)
                )
            }
        }

        // Crisp text overlays aligned proportionally inside the white front casing left zone
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = boxW * 0.11f,
                    end = boxW * 0.51f,
                    top = boxH * 0.17f,
                    bottom = boxH * 0.22f
                )
        ) {
            // GigaPower® branding at upper-left of white casing
            Text(
                text = "GigaPower®",
                color = Color(0xFF0F172A),
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 7.4.sp else 8.4.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
            )

            // Prominent live SOC readout + green/state SOC pill
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = socPercent?.let { "$it%" } ?: "--%",
                    color = socTextColor,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 17.sp else 21.sp,
                    maxLines = 1
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(socBadgeBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    LeafGlyph(
                        color = Color.White,
                        modifier = Modifier.size(if (compact) 7.dp else 8.dp)
                    )
                    Text(
                        text = socLabel,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 6.5.sp else 7.2.sp,
                        letterSpacing = 0.3.sp,
                        maxLines = 1
                    )
                }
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
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val leafPath = Path().apply {
            moveTo(w * 0.16f, h * 0.86f)
            cubicTo(w * 0.12f, h * 0.38f, w * 0.44f, h * 0.14f, w * 0.88f, h * 0.14f)
            cubicTo(w * 0.88f, h * 0.56f, w * 0.62f, h * 0.88f, w * 0.16f, h * 0.86f)
            close()
        }
        drawPath(path = leafPath, color = color)
    }
}

/**
 * Crisp power transmission tower + miniature solar panel icon for the Left (Charge) node.
 */
@Composable
private fun GridSolarIllustration(
    primaryColor: Color,
    secondaryColor: Color,
    sunColor: Color,
    mutedColor: Color,
    isDim: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val stroke = (w * 0.038f).coerceAtLeast(1.3.dp.toPx())
        val towerColor = if (isDim) mutedColor.copy(alpha = 0.55f) else primaryColor
        val panelColor = if (isDim) mutedColor.copy(alpha = 0.50f) else secondaryColor

        // Transmission tower
        val tx = w * 0.30f
        val topY = h * 0.08f
        val arm1Y = h * 0.24f
        val arm2Y = h * 0.38f
        val baseY = h * 0.62f
        val baseHalf = w * 0.14f

        drawLine(towerColor, Offset(tx, topY), Offset(tx - baseHalf, baseY), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(towerColor, Offset(tx, topY), Offset(tx + baseHalf, baseY), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(towerColor, Offset(tx - w * 0.20f, arm1Y), Offset(tx + w * 0.20f, arm1Y), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(towerColor, Offset(tx - w * 0.23f, arm2Y), Offset(tx + w * 0.23f, arm2Y), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(towerColor, Offset(tx - w * 0.09f, arm1Y), Offset(tx + w * 0.11f, arm2Y), strokeWidth = stroke * 0.7f)
        drawLine(towerColor, Offset(tx + w * 0.09f, arm1Y), Offset(tx - w * 0.11f, arm2Y), strokeWidth = stroke * 0.7f)
        drawLine(towerColor, Offset(tx - baseHalf * 0.78f, arm2Y + (baseY - arm2Y) * 0.45f), Offset(tx + baseHalf * 0.78f, baseY), strokeWidth = stroke * 0.65f)
        drawLine(towerColor, Offset(tx + baseHalf * 0.78f, arm2Y + (baseY - arm2Y) * 0.45f), Offset(tx - baseHalf * 0.78f, baseY), strokeWidth = stroke * 0.65f)

        // Small glowing sun accent
        if (!isDim) {
            drawCircle(
                color = sunColor.copy(alpha = 0.26f),
                radius = w * 0.13f,
                center = Offset(w * 0.77f, h * 0.45f)
            )
        }
        drawCircle(
            color = if (isDim) mutedColor.copy(alpha = 0.4f) else sunColor,
            radius = w * 0.08f,
            center = Offset(w * 0.77f, h * 0.45f)
        )

        // Tilted miniature solar panel
        val panelPath = Path().apply {
            moveTo(w * 0.20f, h * 0.68f)
            lineTo(w * 0.76f, h * 0.68f)
            lineTo(w * 0.88f, h * 0.90f)
            lineTo(w * 0.10f, h * 0.90f)
            close()
        }
        drawPath(panelPath, color = panelColor.copy(alpha = 0.22f))
        drawPath(panelPath, color = panelColor, style = Stroke(width = stroke * 0.85f, join = StrokeJoin.Round))
        drawLine(panelColor, Offset(w * 0.15f, h * 0.79f), Offset(w * 0.82f, h * 0.79f), strokeWidth = stroke * 0.55f)
        drawLine(panelColor, Offset(w * 0.39f, h * 0.68f), Offset(w * 0.35f, h * 0.90f), strokeWidth = stroke * 0.55f)
        drawLine(panelColor, Offset(w * 0.58f, h * 0.68f), Offset(w * 0.62f, h * 0.90f), strokeWidth = stroke * 0.55f)
    }
}

/**
 * Crisp modern house illustration for the Right (Home Load / Discharge MOS) node.
 */
@Composable
private fun HomeLoadHouseIllustration(
    roofColor: Color,
    wallColor: Color,
    windowGlowColor: Color,
    foliageColor: Color,
    outlineColor: Color,
    lightsOn: Boolean,
    isDim: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val alpha = if (isDim) 0.45f else 1f

        // Chimney
        drawRect(
            color = roofColor.copy(alpha = 0.75f * alpha),
            topLeft = Offset(w * 0.64f, h * 0.20f),
            size = Size(w * 0.10f, h * 0.18f)
        )

        // House walls
        drawRoundRect(
            color = wallColor.copy(alpha = alpha),
            topLeft = Offset(w * 0.20f, h * 0.46f),
            size = Size(w * 0.60f, h * 0.40f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawRoundRect(
            color = outlineColor.copy(alpha = 0.75f * alpha),
            topLeft = Offset(w * 0.20f, h * 0.46f),
            size = Size(w * 0.60f, h * 0.40f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Pitched roof
        val roofPath = Path().apply {
            moveTo(w * 0.11f, h * 0.49f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.89f, h * 0.49f)
            close()
        }
        drawPath(roofPath, color = roofColor.copy(alpha = alpha))

        // Front door
        drawRoundRect(
            color = outlineColor.copy(alpha = 0.85f * alpha),
            topLeft = Offset(w * 0.43f, h * 0.63f),
            size = Size(w * 0.14f, h * 0.23f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // Windows (warm glow ONLY when discharge MOS is enabled & online)
        val winColor = if (lightsOn && !isDim) windowGlowColor else Color(0xFF64748B).copy(alpha = 0.45f)
        drawRoundRect(
            color = winColor,
            topLeft = Offset(w * 0.27f, h * 0.55f),
            size = Size(w * 0.12f, h * 0.12f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )
        drawRoundRect(
            color = winColor,
            topLeft = Offset(w * 0.61f, h * 0.55f),
            size = Size(w * 0.12f, h * 0.12f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )

        // Subtle base bushes
        drawCircle(
            color = foliageColor.copy(alpha = 0.72f * alpha),
            radius = w * 0.10f,
            center = Offset(w * 0.17f, h * 0.80f)
        )
        drawCircle(
            color = foliageColor.copy(alpha = 0.72f * alpha),
            radius = w * 0.09f,
            center = Offset(w * 0.83f, h * 0.81f)
        )
        // Ground hairline
        drawLine(
            color = outlineColor.copy(alpha = 0.45f),
            start = Offset(w * 0.08f, h * 0.87f),
            end = Offset(w * 0.92f, h * 0.87f),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun OperatingStateBannerPill(
    text: String,
    icon: ImageVector,
    accentColor: Color,
    compact: Boolean
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left fading glowing hairline
        Box(
            modifier = Modifier
                .weight(0.14f)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, accentColor.copy(alpha = if (isDark) 0.75f else 0.55f))
                    )
                )
        )

        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        if (isDark) {
                            listOf(
                                p.surface,
                                accentColor.copy(alpha = 0.16f),
                                p.surface
                            )
                        } else {
                            listOf(
                                p.surface,
                                accentColor.copy(alpha = 0.10f),
                                p.surface
                            )
                        }
                    )
                )
                .border(1.2.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(50))
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = text,
                color = p.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 10.sp else 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right fading glowing hairline
        Box(
            modifier = Modifier
                .weight(0.14f)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = if (isDark) 0.75f else 0.55f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun LiveMetricSparkCard(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    valueColor: Color,
    series: List<Double>,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    if (isDark) listOf(p.surface, p.inset)
                    else listOf(p.surface, p.inset.copy(alpha = 0.60f))
                )
            )
            .border(1.1.dp, p.border, RoundedCornerShape(16.dp))
            .padding(top = 9.dp, bottom = 6.dp, start = 6.dp, end = 6.dp)
            .semantics { contentDescription = "$label $value" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = p.textMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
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
            fontSize = 15.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Lightweight genuine sparkline (renders flat dashed placeholder when < 2 real samples exist)
        GenuineSparklineCanvas(
            series = series,
            lineColor = accentColor,
            placeholderColor = p.border,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun GenuineSparklineCanvas(
    series: List<Double>,
    lineColor: Color,
    placeholderColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val finite = series.filter { it.isFinite() }
        if (finite.size < 2) {
            // Honest empty-history hairline (no fabricated sine waves!)
            val midY = h * 0.65f
            drawLine(
                color = placeholderColor.copy(alpha = 0.65f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
            )
            return@Canvas
        }

        val minVal = finite.minOrNull() ?: return@Canvas
        val maxVal = finite.maxOrNull() ?: return@Canvas
        val range = (maxVal - minVal)
        val topPad = 2.dp.toPx()
        val botPad = 2.dp.toPx()
        val drawH = (h - topPad - botPad).coerceAtLeast(1f)
        val stepX = w / (finite.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        var lastX = 0f
        var lastY = h * 0.5f

        for (i in finite.indices) {
            val x = i * stepX
            val normalized = if (range > 1e-6) {
                ((finite[i] - minVal) / range).toFloat().coerceIn(0f, 1f)
            } else {
                0.5f
            }
            val y = topPad + drawH * (1f - normalized)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }

        fillPath.lineTo(lastX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent),
                startY = topPad,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = lineColor,
            radius = 2.1.dp.toPx(),
            center = Offset(lastX, lastY)
        )
    }
}

@Composable
private fun MiniDiagItem(
    label: String,
    value: String,
    valueColor: Color
) {
    val p = LocalGigaPowerPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = p.textMuted,
            fontSize = 8.8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendChip(
    dotColor: Color,
    label: String,
    active: Boolean
) {
    val p = LocalGigaPowerPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (active) 8.5.dp else 7.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (active) 1f else 0.55f))
        )
        Text(
            text = label,
            color = if (active) p.textPrimary else p.textMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 9.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
