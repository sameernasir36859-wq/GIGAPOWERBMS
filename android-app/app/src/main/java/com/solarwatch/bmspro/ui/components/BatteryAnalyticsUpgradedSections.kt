package com.solarwatch.bmspro.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.ui.theme.GigaPowerPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Upgraded commercial-grade UI sections for ONLY:
 * - Section A: Battery Overview & Estimated Battery Runtime
 * - Section B: Energy Analytics (Interactive Power / Voltage / Current / Consumption / Flow)
 * - Section E: SOC & Capacity Intelligence (Smooth SOC Chart / Capacity / Projections / Charge-Discharge / Health)
 *
 * Strictly reuses [GigaPowerPalette] (Midnight Blue, Emerald Pro, Cyber Purple, Arctic Light).
 * Zero Firebase calls, zero mock telemetry, lightweight Canvas animations.
 */

// =========================================================================
// SECTION A — BATTERY OVERVIEW & ESTIMATED BATTERY RUNTIME
// =========================================================================

@Composable
fun UpgradedBatteryOverviewSection(
    overview: BatteryOverviewIntelligence,
    p: GigaPowerPalette,
    modifier: Modifier = Modifier
) {
    val stateColor = when (overview.operatingState) {
        EnergyFlowState.CHARGING -> p.positive
        EnergyFlowState.DISCHARGING -> p.accent
        EnergyFlowState.IDLE -> p.accent2
        EnergyFlowState.UNAVAILABLE -> p.textMuted
    }
    val socColor = when {
        overview.socPercent == null -> p.textMuted
        overview.socPercent >= 60.0 -> p.positive
        overview.socPercent >= 30.0 -> p.accent
        overview.socPercent >= 15.0 -> p.warning
        else -> p.danger
    }
    val heroGradient = Brush.linearGradient(
        colors = if (p.isDark) {
            listOf(
                p.surface,
                Color(
                    red = (p.surface.red + stateColor.red * 0.08f).coerceAtMost(1f),
                    green = (p.surface.green + stateColor.green * 0.08f).coerceAtMost(1f),
                    blue = (p.surface.blue + stateColor.blue * 0.10f).coerceAtMost(1f),
                    alpha = 1f
                ),
                p.inset
            )
        } else {
            listOf(p.surface, p.inset)
        }
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // A.1 Battery Status Hero Card
        val heroSummary = buildString {
            append(overview.socPercent?.let { "${it.roundToInt()}% SOC" } ?: "SOC --")
            overview.packVoltageV?.let { append(" · ").append(String.format(Locale.US, "%.2fV", it)) }
            overview.instantaneousPowerW?.let { append(" · ").append(String.format(Locale.US, "%.0fW", abs(it))) }
        }
        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.ANALYTICS_OVERVIEW,
            title = "A. Battery Overview",
            summary = heroSummary,
            badgeText = overview.operatingState.label,
            badgeColor = stateColor,
            icon = Icons.Rounded.Bolt,
            iconTint = stateColor,
            borderColor = stateColor.copy(alpha = if (p.isDark) 0.40f else 0.28f),
            cornerRadius = 20.dp,
            contentPadding = 0.dp,
            persistentAlertContent = if (overview.isStale) {
                {
                    PersistentSectionAlert(
                        text = "Telemetry is stale (${overview.freshnessLabel}) — waiting for fresh JK BMS packet.",
                        accentColor = p.warning
                    )
                }
            } else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroGradient)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "A. BATTERY OVERVIEW",
                            color = stateColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Live Pack Intelligence",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusChipBadge(
                            text = overview.operatingState.label,
                            color = stateColor
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        overview.isLive -> p.positive
                                        overview.isStale -> p.warning
                                        else -> p.textMuted
                                    }
                                )
                        )
                    }
                }

                // Hero SOC Ring + Primary Live Readouts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AnimatedSocRingGauge(
                        socPercent = overview.socPercent,
                        arcColor = socColor,
                        trackColor = p.border.copy(alpha = 0.65f),
                        textPrimary = p.textPrimary,
                        textMuted = p.textMuted,
                        stateLabel = if (overview.isLive) "LIVE" else if (overview.isStale) "STALE" else "CACHED",
                        modifier = Modifier.size(122.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroInlineStat(
                            label = "PACK VOLTAGE",
                            value = overview.packVoltageV?.let { String.format(Locale.US, "%.2f V", it) } ?: "--",
                            valueColor = p.accent,
                            p = p
                        )
                        HeroInlineStat(
                            label = "CURRENT",
                            value = overview.packCurrentA?.let {
                                val sign = if (it > 0) "+" else ""
                                String.format(Locale.US, "%s%.2f A", sign, it)
                            } ?: "--",
                            valueColor = stateColor,
                            p = p
                        )
                        HeroInlineStat(
                            label = "LIVE POWER",
                            value = overview.instantaneousPowerW?.let {
                                String.format(Locale.US, "%.0f W", abs(it))
                            } ?: "--",
                            valueColor = p.textPrimary,
                            p = p
                        )
                        HeroInlineStat(
                            label = "REMAINING",
                            value = overview.remainingCapacityAh?.let {
                                String.format(Locale.US, "%.1f Ah", it)
                            } ?: "--",
                            valueColor = p.positive,
                            p = p
                        )
                    }
                }

                // Temperature + Freshness + C-rate footer strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.inset.copy(alpha = 0.85f))
                        .border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Thermostat,
                            contentDescription = "Battery temperature",
                            tint = p.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = overview.temperatureC?.let {
                                String.format(Locale.US, "%.1f°C", it)
                            } ?: "Temp --",
                            color = p.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = overview.cRate?.let {
                            String.format(Locale.US, "%.2f C", it)
                        } ?: "C-rate --",
                        color = p.accent2,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = overview.freshnessLabel,
                        color = when {
                            overview.isLive -> p.positive
                            overview.isStale -> p.warning
                            else -> p.textMuted
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // A.3 ESTIMATED BATTERY RUNTIME — Highest Priority Card
        EstimatedRuntimeHeroCard(
            prediction = overview.runtimePrediction,
            p = p
        )

        // A.2 Live Electrical Measurements (2x3 Distinct Grid)
        val measSummary = buildString {
            append(overview.packVoltageV?.let { String.format(Locale.US, "%.1fV", it) } ?: "--")
            append(" · ")
            append(overview.packCurrentA?.let { String.format(Locale.US, "%+.1fA", it) } ?: "--")
            append(" · ")
            append(overview.remainingCapacityAh?.let { String.format(Locale.US, "%.0fAh", it) } ?: "--")
        }
        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.ANALYTICS_MEASUREMENTS,
            title = "Live Electrical Measurements",
            summary = measSummary,
            badgeText = "JK BMS",
            badgeColor = p.positive,
            icon = Icons.Rounded.ElectricBolt,
            iconTint = p.accent,
            cornerRadius = 18.dp,
            contentPadding = 14.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(Icons.Rounded.ElectricBolt, contentDescription = null, tint = p.accent, modifier = Modifier.size(17.dp))
                        Text(
                            text = "Live Electrical Measurements",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    StatusChipBadge(text = "JK BMS", color = p.positive)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "VOLTAGE",
                        value = overview.packVoltageV?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        unit = "V",
                        tag = "MEAS",
                        accent = p.accent,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "CURRENT",
                        value = overview.packCurrentA?.let {
                            val s = if (it > 0) "+" else ""
                            String.format(Locale.US, "%s%.2f", s, it)
                        } ?: "--",
                        unit = "A",
                        tag = "MEAS",
                        accent = stateColor,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "POWER",
                        value = overview.instantaneousPowerW?.let {
                            String.format(Locale.US, "%.0f", abs(it))
                        } ?: "--",
                        unit = "W",
                        tag = "CALC",
                        accent = p.accent2,
                        p = p
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "SOC",
                        value = overview.socPercent?.let { "${it.roundToInt()}" } ?: "--",
                        unit = "%",
                        tag = "MEAS",
                        accent = socColor,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "REMAINING",
                        value = overview.remainingCapacityAh?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                        unit = "Ah",
                        tag = if (overview.remainingCapacityBasis.contains("EST")) "EST" else "MEAS",
                        accent = p.positive,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "AVAIL. ENERGY",
                        value = overview.estimatedRemainingEnergyWh?.let {
                            if (it >= 1000.0) String.format(Locale.US, "%.2f", it / 1000.0)
                            else String.format(Locale.US, "%.0f", it)
                        } ?: "--",
                        unit = if ((overview.estimatedRemainingEnergyWh ?: 0.0) >= 1000.0) "kWh" else "Wh",
                        tag = "EST",
                        accent = p.positive,
                        p = p
                    )
                }

                Text(
                    text = "Remaining Ah source: ${overview.remainingCapacityBasis}. Nominal pack voltage: ${overview.nominalPackVoltageV?.let { String.format(Locale.US, "%.1f V", it) } ?: "--"}. Configured cap: ${overview.configuredCapacityAh?.let { String.format(Locale.US, "%.0f Ah", it) } ?: "--"}.",
                    color = p.textMuted,
                    fontSize = 9.5.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
private fun AnimatedSocRingGauge(
    socPercent: Double?,
    arcColor: Color,
    trackColor: Color,
    textPrimary: Color,
    textMuted: Color,
    stateLabel: String,
    modifier: Modifier = Modifier
) {
    val safeSoc = socPercent?.takeIf { it.isFinite() }
    val targetFraction = ((safeSoc ?: 0.0) / 100.0).toFloat().let {
        if (it.isFinite()) it.coerceIn(0f, 1f) else 0f
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetFraction * 270f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "soc_ring_sweep"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f + 3.dp.toPx()
            val arcW = (size.width - inset * 2f).coerceAtLeast(1f)
            val arcH = (size.height - inset * 2f).coerceAtLeast(1f)
            val arcSize = Size(arcW, arcH)
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Subtle outer glow arc
            if (safeSoc != null && animatedSweep.isFinite() && animatedSweep > 0f) {
                drawArc(
                    color = arcColor.copy(alpha = 0.22f),
                    startAngle = 135f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = arcColor,
                    startAngle = 135f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = safeSoc?.let { "${it.roundToInt()}%" } ?: "--",
                color = textPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp
            )
            Text(
                text = "SOC · $stateLabel",
                color = textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
    }
}

@Composable
private fun HeroInlineStat(
    label: String,
    value: String,
    valueColor: Color,
    p: GigaPowerPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EstimatedRuntimeHeroCard(
    prediction: BatteryRuntimePrediction,
    p: GigaPowerPalette
) {
    val accent = when (prediction.status) {
        RuntimePredictionStatus.READY -> p.positive
        RuntimePredictionStatus.BELOW_RESERVE -> p.warning
        RuntimePredictionStatus.CHARGING -> p.positive
        RuntimePredictionStatus.IDLE -> p.accent2
        RuntimePredictionStatus.STALE, RuntimePredictionStatus.MISSING_DATA -> p.textMuted
    }
    val cardGradient = Brush.verticalGradient(
        colors = if (p.isDark) {
            listOf(
                Color(
                    red = (p.surface.red + accent.red * 0.10f).coerceAtMost(1f),
                    green = (p.surface.green + accent.green * 0.10f).coerceAtMost(1f),
                    blue = (p.surface.blue + accent.blue * 0.10f).coerceAtMost(1f),
                    alpha = 1f
                ),
                p.surface
            )
        } else {
            listOf(p.surface, p.inset)
        }
    )

    val rtSummary = buildString {
        append(prediction.headlineText)
        prediction.usableRemainingEnergyWh?.let {
            append(" · Usable ").append(BatteryAnalyticsEngine.formatEnergy(it))
        }
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ANALYTICS_RUNTIME_EST,
        title = "ESTIMATED BATTERY RUNTIME",
        summary = rtSummary,
        badgeText = prediction.status.label,
        badgeColor = accent,
        icon = Icons.Rounded.Schedule,
        iconTint = accent,
        borderColor = accent.copy(alpha = if (p.isDark) 0.50f else 0.35f),
        cornerRadius = 20.dp,
        contentPadding = 0.dp,
        persistentAlertContent = if (prediction.status == RuntimePredictionStatus.BELOW_RESERVE ||
            prediction.status == RuntimePredictionStatus.STALE
        ) {
            {
                PersistentSectionAlert(
                    text = prediction.explanationText,
                    accentColor = if (prediction.status == RuntimePredictionStatus.BELOW_RESERVE) p.warning else p.danger
                )
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "ESTIMATED BATTERY RUNTIME",
                        color = p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChipBadge(text = prediction.status.label, color = accent)
            }

            // Hero Runtime Value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prediction.headlineText,
                        color = if (prediction.status == RuntimePredictionStatus.READY ||
                            prediction.status == RuntimePredictionStatus.BELOW_RESERVE
                        ) accent else p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (prediction.status == RuntimePredictionStatus.READY ||
                            prediction.status == RuntimePredictionStatus.BELOW_RESERVE
                        ) 32.sp else 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val targetSub = when (prediction.status) {
                        RuntimePredictionStatus.READY -> {
                            val eta = BatteryIntelligenceEngine.formatEtaClockTime(prediction.estimatedLowSocEpochMs)
                            "To ${prediction.reserveSocPercent.roundToInt()}% reserve" + (eta?.let { " · ETA ~$it" } ?: "")
                        }
                        RuntimePredictionStatus.BELOW_RESERVE -> {
                            val eta = BatteryIntelligenceEngine.formatEtaClockTime(prediction.estimatedDepletionEpochMs)
                            "To full depletion (0%)" + (eta?.let { " · ETA ~$it" } ?: "")
                        }
                        else -> "Estimate only · Not guaranteed"
                    }
                    Text(
                        text = targetSub,
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "USABLE ENERGY",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = prediction.usableRemainingEnergyWh?.let {
                            BatteryAnalyticsEngine.formatEnergy(it)
                        } ?: "--",
                        color = p.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            // Key runtime breakdown row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.inset)
                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RuntimeBreakdownMini("LOAD NOW", prediction.currentDischargePowerW?.let { "${it.roundToInt()} W" } ?: "--", p.textPrimary, p)
                RuntimeBreakdownMini("AVG LOAD", prediction.averageDischargePowerW?.let { "${it.roundToInt()} W" } ?: "--", p.accent, p)
                RuntimeBreakdownMini("VOLTAGE", prediction.liveVoltageV?.let { String.format(Locale.US, "%.1f V", it) } ?: "--", p.accent2, p)
                RuntimeBreakdownMini("REM. Wh", prediction.remainingEnergyWh?.let {
                    if (it >= 1000.0) String.format(Locale.US, "%.2fkWh", it / 1000.0) else "${it.roundToInt()}Wh"
                } ?: "--", p.positive, p)
            }

            // Clear human-readable explanation
            Text(
                text = prediction.explanationText,
                color = p.textPrimary.copy(alpha = 0.90f),
                fontSize = 11.sp,
                lineHeight = 16.sp
            )

            // A.4 Three Runtime Scenarios
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                prediction.scenarios.forEach { sc ->
                    val scColor = when (sc.id) {
                        "current" -> p.accent
                        "average" -> p.positive
                        else -> p.warning
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.inset)
                            .border(1.dp, scColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sc.label,
                                color = p.textMuted,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = sc.tag,
                                color = scColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = sc.runtimeToReserveHours?.let {
                                BatteryAnalyticsEngine.formatRuntimeHours(it)
                            } ?: "--",
                            color = scColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = formatRuntimeScenarioSummary(
                                loadPowerW = sc.loadPowerW,
                                runtimeToDepletionHours = sc.runtimeToDepletionHours,
                                unavailableReason = sc.unavailableReason
                            ),
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 7.5.sp,
                            maxLines = 2,
                            lineHeight = 10.sp
                        )
                    }
                }
            }

            // Explicit disclaimer
            Text(
                text = "ESTIMATE ONLY · ${prediction.basisNote}",
                color = p.textMuted,
                fontSize = 9.sp,
                lineHeight = 12.5.sp
            )
        }
    }
}

@Composable
private fun RuntimeBreakdownMini(
    label: String,
    value: String,
    color: Color,
    p: GigaPowerPalette
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RefinedMeasurementCard(
    modifier: Modifier,
    label: String,
    value: String,
    unit: String,
    tag: String,
    accent: Color,
    p: GigaPowerPalette
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(13.dp))
            .padding(horizontal = 9.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = tag,
                color = accent.copy(alpha = 0.85f),
                fontFamily = FontFamily.Monospace,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = unit,
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                modifier = Modifier.padding(bottom = 1.dp)
            )
        }
    }
}

// =========================================================================
// SECTION B — ENERGY ANALYTICS (Interactive Charts + Flow + Daily Summary)
// =========================================================================

@Composable
fun UpgradedEnergyAnalyticsSection(
    overview: BatteryOverviewIntelligence,
    energyByRange: Map<AnalyticsTimeRange, EnergyRangeAnalytics>,
    p: GigaPowerPalette,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember { mutableStateOf(AnalyticsTimeRange.H24) }
    val energy = energyByRange[selectedRange] ?: energyByRange[AnalyticsTimeRange.H24]

    val energySummary = if (energy != null && energy.hasHistory) {
        "Today ${formatCompactEnergyNum(energy.consumedTodayWh)}${energyUnit(energy.consumedTodayWh)} out · ${formatCompactEnergyNum(energy.chargedTodayWh)}${energyUnit(energy.chargedTodayWh)} in"
    } else {
        "Range ${selectedRange.label} · Waiting for history"
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ANALYTICS_ENERGY,
        title = "B. Energy Analytics",
        summary = energySummary,
        badgeText = selectedRange.label,
        badgeColor = p.accent,
        icon = Icons.Rounded.Bolt,
        iconTint = p.accent,
        cornerRadius = 20.dp,
        contentPadding = 14.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.accent, modifier = Modifier.size(19.dp))
                    Column {
                        Text(
                            text = "B. Energy Analytics",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Interactive power, voltage, current & energy integration",
                            color = p.textMuted,
                            fontSize = 9.5.sp
                        )
                    }
                }
                StatusChipBadge(text = "INTERACTIVE", color = p.accent)
            }

            // B.4 Lightweight Animated Energy Flow Strip
            CompactEnergyFlowBanner(
                state = overview.operatingState,
                powerW = overview.instantaneousPowerW,
                currentA = overview.packCurrentA,
                p = p
            )

            // Time-range selector chips (1H / 6H / 24H / 7D / 30D)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalyticsTimeRange.entries.forEach { range ->
                    val label = if (range == AnalyticsTimeRange.D30 && energyByRange[range]?.hasSufficient30dHistory == false) {
                        "30D (low)"
                    } else {
                        range.label
                    }
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(label, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                    )
                }
            }

            if (energy == null || !energy.hasHistory) {
                InfoBannerBox(
                    text = energy?.emptyStateMessage
                        ?: "No historical telemetry samples available in this range yet.",
                    accent = p.textMuted,
                    p = p
                )
            } else {
                if (!energy.emptyStateMessage.isNullOrBlank()) {
                    InfoBannerBox(text = energy.emptyStateMessage, accent = p.warning, p = p)
                }

                // B.1 Interactive Power History Chart (Signed W with zero reference line)
                InteractiveDualLineChart(
                    title = "Power History (${selectedRange.label})",
                    unit = "W",
                    decimals = 0,
                    timestamps = energy.points.map { it.timestampMs },
                    values = energy.points.map { it.signedPowerW },
                    breaks = energy.points.map { it.breakBefore },
                    positiveColor = p.positive,
                    negativeColor = p.accent,
                    showZeroLine = true,
                    legendPositive = "CHG (+W)",
                    legendNegative = "DSG (−W)",
                    p = p
                )

                // B.2 Separate Interactive Voltage Trend Chart
                val voltageSubtitle = buildString {
                    append("Min ").append(energy.lowestVoltageV?.let { String.format(Locale.US, "%.2fV", it) } ?: "--")
                    append(" · Avg ").append(energy.avgVoltageV?.let { String.format(Locale.US, "%.2fV", it) } ?: "--")
                    append(" · Max ").append(energy.highestVoltageV?.let { String.format(Locale.US, "%.2fV", it) } ?: "--")
                }
                InteractiveDualLineChart(
                    title = "Voltage Trend",
                    subtitle = voltageSubtitle,
                    unit = "V",
                    decimals = 2,
                    timestamps = energy.points.map { it.timestampMs },
                    values = energy.points.map { it.voltageV },
                    breaks = energy.points.map { it.breakBefore },
                    positiveColor = p.accent2,
                    negativeColor = p.accent2,
                    showZeroLine = false,
                    legendPositive = "Pack V",
                    legendNegative = null,
                    p = p
                )

                // B.2 Separate Interactive Current Trend Chart
                val currentSubtitle = buildString {
                    append("Peak CHG ").append(energy.peakChargeCurrentA?.let { String.format(Locale.US, "+%.1fA", it) } ?: "--")
                    append(" · Peak DSG ").append(energy.peakDischargeCurrentA?.let { String.format(Locale.US, "−%.1fA", it) } ?: "--")
                }
                InteractiveDualLineChart(
                    title = "Current Trend (+CHG / −DSG)",
                    subtitle = currentSubtitle,
                    unit = "A",
                    decimals = 2,
                    timestamps = energy.points.map { it.timestampMs },
                    values = energy.points.map { it.signedCurrentA },
                    breaks = energy.points.map { it.breakBefore },
                    positiveColor = p.positive,
                    negativeColor = p.warning,
                    showZeroLine = true,
                    legendPositive = "CHG (+A)",
                    legendNegative = "DSG (−A)",
                    p = p
                )

                // B.3 Energy Consumption Analytics Bento
                Text(
                    text = "Energy Consumption Analytics",
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "CONSUMED TODAY",
                        value = formatCompactEnergyNum(energy.consumedTodayWh),
                        unit = energyUnit(energy.consumedTodayWh),
                        tag = "CALC",
                        accent = p.accent,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "CHARGED TODAY",
                        value = formatCompactEnergyNum(energy.chargedTodayWh),
                        unit = energyUnit(energy.chargedTodayWh),
                        tag = "CALC",
                        accent = p.positive,
                        p = p
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "AVG DSG POWER",
                        value = energy.avgDischargePowerW?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
                        unit = "W",
                        tag = "CALC",
                        accent = p.accent2,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "PEAK DSG POWER",
                        value = energy.peakDischargePowerW?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
                        unit = "W",
                        tag = "MEAS",
                        accent = p.warning,
                        p = p
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "LOWEST V",
                        value = energy.lowestVoltageV?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        unit = "V",
                        tag = "MEAS",
                        accent = p.warning,
                        p = p
                    )
                    RefinedMeasurementCard(
                        modifier = Modifier.weight(1f),
                        label = "HIGHEST V",
                        value = energy.highestVoltageV?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                        unit = "V",
                        tag = "MEAS",
                        accent = p.positive,
                        p = p
                    )
                }

                // Daily Consumption Trend Chart
                if (energy.dailyBuckets.isNotEmpty()) {
                    DailyEnergyTrendChart(buckets = energy.dailyBuckets.takeLast(7), p = p)
                }

                Text(
                    text = "Trapezoidal integration across ${energy.integratedIntervals} interval(s) · ${energy.duplicateExcludedCount} duplicate timestamp(s) excluded · Communication gaps skipped.",
                    color = p.textMuted,
                    fontSize = 9.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CompactEnergyFlowBanner(
    state: EnergyFlowState,
    powerW: Double?,
    currentA: Double?,
    p: GigaPowerPalette
) {
    val color = when (state) {
        EnergyFlowState.CHARGING -> p.positive
        EnergyFlowState.DISCHARGING -> p.accent
        EnergyFlowState.IDLE -> p.accent2
        EnergyFlowState.UNAVAILABLE -> p.textMuted
    }
    val active = state == EnergyFlowState.CHARGING || state == EnergyFlowState.DISCHARGING
    val pulseAlpha = if (active) {
        val transition = rememberInfiniteTransition(label = "energy_flow_pulse")
        val anim by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flow_alpha"
        )
        anim
    } else 0.4f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = if (p.isDark) 0.12f else 0.08f))
            .border(1.dp, color.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (state == EnergyFlowState.CHARGING) Icons.Rounded.ArrowForward else Icons.Rounded.ArrowBack,
                contentDescription = null,
                tint = color.copy(alpha = pulseAlpha),
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = when (state) {
                        EnergyFlowState.CHARGING -> "ENERGY ENTERING BATTERY"
                        EnergyFlowState.DISCHARGING -> "ENERGY LEAVING BATTERY"
                        EnergyFlowState.IDLE -> "BATTERY IDLE · NO FLOW"
                        EnergyFlowState.UNAVAILABLE -> "FLOW UNAVAILABLE"
                    },
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.5.sp
                )
                Text(
                    text = when {
                        currentA == null -> "Waiting for current reading"
                        else -> String.format(Locale.US, "Signed current: %+.2f A", currentA)
                    },
                    color = p.textMuted,
                    fontSize = 9.sp
                )
            }
        }
        Text(
            text = powerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--",
            color = p.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun InteractiveDualLineChart(
    title: String,
    subtitle: String? = null,
    unit: String,
    decimals: Int,
    timestamps: List<Long>,
    values: List<Double>,
    breaks: List<Boolean>,
    positiveColor: Color,
    negativeColor: Color,
    showZeroLine: Boolean,
    legendPositive: String,
    legendNegative: String?,
    p: GigaPowerPalette
) {
    val count = min(timestamps.size, values.size)
    if (count < 2) return

    var selectedIndex by remember(timestamps.size, values.size) { mutableStateOf<Int?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val detailFmt = remember { SimpleDateFormat("MMM d HH:mm:ss", Locale.getDefault()) }

    val finiteValues = values.take(count).filter { it.isFinite() }
    val rawMin = finiteValues.minOrNull() ?: 0.0
    val rawMax = finiteValues.maxOrNull() ?: 1.0
    val chartMin = if (showZeroLine) min(0.0, rawMin) else rawMin
    val chartMax = if (showZeroLine) max(0.0, rawMax) else rawMax
    val rawSpan = (chartMax - chartMin).let { if (!it.isFinite() || it < 0.0) 0.0 else it }
    val span = if (rawSpan < 0.01) 1.0 else rawSpan * 1.12
    val padMin = chartMin - (span - rawSpan) * 0.5
    val padMax = padMin + span

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendChip(legendPositive, positiveColor)
                if (legendNegative != null) LegendChip(legendNegative, negativeColor)
            }
        }

        // Touch tooltip readout
        val sel = selectedIndex?.coerceIn(0, count - 1)
        if (sel != null) {
            val v = values[sel]
            val isFiniteV = v.isFinite()
            val tColor = if (showZeroLine && isFiniteV && v < -0.01) negativeColor else positiveColor
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.surface)
                    .border(1.dp, tColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = detailFmt.format(Date(timestamps[sel])),
                    color = p.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
                Text(
                    text = if (isFiniteV) {
                        String.format(Locale.US, "%." + decimals + "f %s", v, unit) +
                            if (showZeroLine) (if (v > 0.05) " · CHG" else if (v < -0.05) " · DSG" else " · IDLE") else ""
                    } else "-- $unit",
                    color = tColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .pointerInput(count) {
                        detectTapGestures { offset ->
                            if (size.width <= 0 || count <= 1) return@detectTapGestures
                            val frac = (offset.x / size.width.toFloat())
                            if (!frac.isFinite()) return@detectTapGestures
                            selectedIndex = (frac.coerceIn(0f, 1f) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        }
                    }
                    .pointerInput(count) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width <= 0 || count <= 1) return@detectHorizontalDragGestures
                            val frac = (change.position.x / size.width.toFloat())
                            if (!frac.isFinite()) return@detectHorizontalDragGestures
                            selectedIndex = (frac.coerceIn(0f, 1f) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        }
                    }
            ) {
                val topPad = 8.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                val denom = (padMax - padMin).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                fun yFor(v: Double): Float {
                    if (!v.isFinite()) return size.height - bottomPad
                    val norm = ((v - padMin) / denom).toFloat()
                    val clamped = if (norm.isFinite()) norm.coerceIn(0f, 1f) else 0f
                    return (size.height - bottomPad - clamped * plotH).coerceIn(topPad, size.height - bottomPad)
                }
                fun xFor(idx: Int): Float = if (count <= 1) 0f else (idx.toFloat() / (count - 1).toFloat()) * size.width

                // Subtle horizontal grid lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                for (g in 0..2) {
                    val y = topPad + (g / 2f) * plotH
                    drawLine(
                        color = p.grid.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                }

                // Zero reference line
                if (showZeroLine && 0.0 in padMin..padMax) {
                    val zy = yFor(0.0)
                    drawLine(
                        color = p.textMuted.copy(alpha = 0.65f),
                        start = Offset(0f, zy),
                        end = Offset(size.width, zy),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                // Draw segments colored by sign (and broken across communication gaps)
                for (i in 1 until count) {
                    if (breaks.getOrNull(i) == true) continue
                    val v1 = values[i - 1]
                    val v2 = values[i]
                    if (!v1.isFinite() || !v2.isFinite()) continue
                    val x1 = xFor(i - 1)
                    val y1 = yFor(v1)
                    val x2 = xFor(i)
                    val y2 = yFor(v2)
                    val segColor = if (showZeroLine && ((v1 + v2) / 2.0) < 0.0) {
                        negativeColor
                    } else {
                        positiveColor
                    }
                    drawLine(
                        color = segColor,
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Soft fill for single-sign charts (e.g. Voltage), split at communication gaps
                if (!showZeroLine && finiteValues.size >= 2) {
                    val fillPath = Path()
                    var segOpen = false
                    var lastDrawnX = 0f
                    for (i in 0 until count) {
                        val v = values[i]
                        val isBreak = (i > 0 && breaks.getOrNull(i) == true) || !v.isFinite()
                        if (isBreak) {
                            if (segOpen) {
                                fillPath.lineTo(lastDrawnX, size.height - bottomPad)
                                fillPath.close()
                                segOpen = false
                            }
                            if (!v.isFinite()) continue
                        }
                        val x = xFor(i)
                        val y = yFor(v)
                        if (!segOpen) {
                            fillPath.moveTo(x, size.height - bottomPad)
                            fillPath.lineTo(x, y)
                            segOpen = true
                        } else {
                            fillPath.lineTo(x, y)
                        }
                        lastDrawnX = x
                    }
                    if (segOpen) {
                        fillPath.lineTo(lastDrawnX, size.height - bottomPad)
                        fillPath.close()
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(positiveColor.copy(alpha = 0.24f), Color.Transparent)
                            )
                        )
                    }
                }

                // Selection crosshair + marker
                val selIdx = selectedIndex?.coerceIn(0, count - 1)
                if (selIdx != null && values[selIdx].isFinite()) {
                    val sx = xFor(selIdx)
                    val sy = yFor(values[selIdx])
                    val mc = if (showZeroLine && values[selIdx] < 0.0) negativeColor else positiveColor
                    drawLine(
                        color = p.textMuted.copy(alpha = 0.6f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(color = mc, radius = 4.5.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = p.surface, radius = 2.dp.toPx(), center = Offset(sx, sy))
                }
            }
        }

        // X & Y axis summary labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(timeFmt.format(Date(timestamps.first())), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            Text(
                text = String.format(Locale.US, "%." + decimals + "f–%." + decimals + "f %s · Tap/drag to inspect", rawMin, rawMax, unit),
                color = p.textMuted.copy(alpha = 0.85f),
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp
            )
            Text(timeFmt.format(Date(timestamps[count - 1])), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
    }
}

@Composable
private fun DailyEnergyTrendChart(
    buckets: List<DailyEnergyBucket>,
    p: GigaPowerPalette
) {
    val maxWh = max(
        1.0,
        buckets.mapNotNull { b ->
            val c = b.chargeWh.takeIf { it.isFinite() } ?: 0.0
            val d = b.dischargeWh.takeIf { it.isFinite() } ?: 0.0
            max(c, d)
        }.maxOrNull() ?: 1.0
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily Consumption Trend", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendChip("CHG", p.positive)
                LegendChip("DSG", p.accent)
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
            if (size.width <= 0f || size.height <= 0f || buckets.isEmpty()) return@Canvas
            val maxBarH = (size.height - 6.dp.toPx()).coerceAtLeast(1f)
            val slotW = size.width / max(1, buckets.size)
            val barW = (slotW * 0.30f).coerceIn(5.dp.toPx(), 18.dp.toPx())
            buckets.forEachIndexed { idx, b ->
                val cx = slotW * idx + slotW * 0.5f
                val chg = b.chargeWh.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val dsg = b.dischargeWh.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val chgH = ((chg / maxWh) * maxBarH).toFloat().let {
                    if (it.isFinite()) it.coerceIn(if (chg > 0.0) 3.dp.toPx() else 0f, size.height) else 0f
                }
                val dsgH = ((dsg / maxWh) * maxBarH).toFloat().let {
                    if (it.isFinite()) it.coerceIn(if (dsg > 0.0) 3.dp.toPx() else 0f, size.height) else 0f
                }
                if (chgH > 0f) {
                    drawRoundRect(
                        color = p.positive,
                        topLeft = Offset(cx - barW - 2.dp.toPx(), size.height - chgH),
                        size = Size(barW, chgH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
                if (dsgH > 0f) {
                    drawRoundRect(
                        color = p.accent,
                        topLeft = Offset(cx + 2.dp.toPx(), size.height - dsgH),
                        size = Size(barW, dsgH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            buckets.forEach { b ->
                Text(b.dayLabel, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            }
        }
    }
}

// =========================================================================
// SECTION E — SOC & CAPACITY INTELLIGENCE
// =========================================================================

@Composable
fun UpgradedSocCapacitySection(
    intel: SocCapacityIntelligence,
    p: GigaPowerPalette,
    modifier: Modifier = Modifier
) {
    val socSummary = buildString {
        append(intel.currentSocPercent?.let { "${it.roundToInt()}% SOC" } ?: "SOC --")
        intel.remainingCapacityAh?.let { append(" · ").append(String.format(Locale.US, "%.1fAh", it)) }
        intel.timeToLowSocHours?.let { append(" · Reserve ").append(BatteryAnalyticsEngine.formatRuntimeHours(it)) }
    }
    val lowSocAlert = intel.currentSocPercent != null && intel.currentSocPercent <= intel.lowSocThresholdPercent
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ANALYTICS_SOC_CAPACITY,
        title = "E. SOC & Capacity Intelligence",
        summary = socSummary,
        badgeText = if (intel.isDefaultReserveThreshold) "RES ${intel.lowSocThresholdPercent.roundToInt()}%" else "LIM ${intel.lowSocThresholdPercent.roundToInt()}%",
        badgeColor = if (lowSocAlert) p.danger else p.warning,
        icon = Icons.Rounded.BatteryChargingFull,
        iconTint = if (lowSocAlert) p.danger else p.positive,
        borderColor = if (lowSocAlert) p.danger.copy(alpha = 0.55f) else p.border,
        cornerRadius = 20.dp,
        contentPadding = 14.dp,
        modifier = modifier,
        persistentAlertContent = if (lowSocAlert) {
            {
                PersistentSectionAlert(
                    text = "Battery SOC (${intel.currentSocPercent?.roundToInt()}%) is at or below reserve threshold (${intel.lowSocThresholdPercent.roundToInt()}%).",
                    accentColor = p.danger
                )
            }
        } else null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = p.positive, modifier = Modifier.size(19.dp))
                    Column {
                        Text(
                            text = "E. SOC & Capacity Intelligence",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Capacity breakdown, threshold projections & cycle health",
                            color = p.textMuted,
                            fontSize = 9.5.sp
                        )
                    }
                }
                StatusChipBadge(
                    text = if (intel.isDefaultReserveThreshold) "RES ${intel.lowSocThresholdPercent.roundToInt()}%" else "LIM ${intel.lowSocThresholdPercent.roundToInt()}%",
                    color = p.warning
                )
            }

            // E.2 Remaining Capacity Visual Composition Bar
            CapacityCompositionPanel(intel = intel, p = p)

            // E.1 SOC Intelligence Summary + Smooth SOC Line Chart
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "CURRENT",
                    value = intel.currentSocPercent?.let { "${it.roundToInt()}" } ?: "--",
                    unit = "%",
                    tag = "MEAS",
                    accent = p.positive,
                    p = p
                )
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "HI / LO",
                    value = if (intel.highestSocPercent != null && intel.lowestSocPercent != null) {
                        "${intel.highestSocPercent.roundToInt()}/${intel.lowestSocPercent.roundToInt()}"
                    } else "--",
                    unit = "%",
                    tag = "HIST",
                    accent = p.accent,
                    p = p
                )
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "Δ SOC",
                    value = intel.socChangePercent?.let {
                        val s = if (it > 0) "+" else ""
                        String.format(Locale.US, "%s%.0f", s, it)
                    } ?: "--",
                    unit = "%",
                    tag = "CALC",
                    accent = p.accent2,
                    p = p
                )
            }

            if (intel.socHistory.size >= 2) {
                InteractiveSmoothSocChart(
                    points = intel.socHistory,
                    lowSocThresholdPercent = intel.lowSocThresholdPercent,
                    p = p
                )
            } else {
                InfoBannerBox(
                    text = "Need at least 2 timestamped SOC readings to plot the smooth SOC history curve.",
                    accent = p.textMuted,
                    p = p
                )
            }

            // E.3 Capacity Projection Timeline (applicable thresholds only)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.inset)
                    .border(1.dp, p.border, RoundedCornerShape(14.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Timeline, contentDescription = null, tint = p.accent, modifier = Modifier.size(15.dp))
                        Text("SOC Threshold Projections", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                    Text("ESTIMATE", color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }

                if (intel.projections.isEmpty()) {
                    Text(
                        text = "All displayed SOC projection thresholds are already passed or SOC is unavailable.",
                        color = p.textMuted,
                        fontSize = 9.5.sp
                    )
                } else {
                    intel.projections.forEach { proj ->
                        val rowColor = when {
                            proj.isConfiguredReserve -> p.warning
                            proj.targetSocPercent <= 10.0 -> p.danger
                            proj.targetSocPercent <= 20.0 -> p.warning
                            else -> p.accent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.surface)
                                .border(1.dp, if (proj.isConfiguredReserve) p.warning.copy(alpha = 0.5f) else p.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.label,
                                    color = p.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = proj.statusNote,
                                    color = p.textMuted,
                                    fontSize = 8.5.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = proj.estimatedHours?.let {
                                        BatteryAnalyticsEngine.formatRuntimeHours(it)
                                    } ?: "--",
                                    color = rowColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp
                                )
                                BatteryIntelligenceEngine.formatEtaClockTime(proj.estimatedEpochMs)?.let { eta ->
                                    Text("~$eta", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                                }
                            }
                        }
                    }
                }
            }

            // E.4 Charge & Discharge Analysis Dual Panel
            val cd = intel.chargeDischarge
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(p.positive.copy(alpha = if (p.isDark) 0.10f else 0.07f))
                        .border(1.dp, p.positive.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("CHARGING", color = p.positive, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp)
                    Text(
                        text = BatteryAnalyticsEngine.formatDuration(cd.chargingDurationMs),
                        color = p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "SOC +${cd.socIncreaseDuringChargePct?.roundToInt() ?: 0}% · Avg ${cd.avgChargingCurrentA?.let { String.format(Locale.US, "%.1f A", it) } ?: "--"}",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(p.accent.copy(alpha = if (p.isDark) 0.10f else 0.07f))
                        .border(1.dp, p.accent.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("DISCHARGING", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp)
                    Text(
                        text = BatteryAnalyticsEngine.formatDuration(cd.dischargingDurationMs),
                        color = p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "SOC −${cd.socDecreaseDuringDischargePct?.roundToInt() ?: 0}% · Avg ${cd.avgDischargeCurrentA?.let { String.format(Locale.US, "%.1f A", it) } ?: "--"}",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp
                    )
                }
            }

            // Dedicated Time-to-Full-Charge Callout (uses charge formula strictly!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.inset)
                    .border(1.dp, p.positive.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("EST. TIME TO FULL CHARGE", color = p.positive, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Text(cd.chargeTimeNote, color = p.textMuted, fontSize = 9.sp, lineHeight = 12.5.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = cd.estimatedTimeToFullChargeHours?.let {
                        BatteryAnalyticsEngine.formatRuntimeHours(it)
                    } ?: "--",
                    color = p.positive,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }

            // E.5 Capacity Health & Cycle Intelligence
            HorizontalDivider(color = p.border.copy(alpha = 0.7f))
            val health = intel.health
            Text("Capacity Health & Cycle Intelligence", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "BMS CYCLES",
                    value = health.physicalCycleCount?.toString() ?: "--",
                    unit = "cyc",
                    tag = "BMS",
                    accent = p.textPrimary,
                    p = p
                )
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "TOTAL CYCLE Ah",
                    value = health.totalCycleCapacityAh?.let {
                        if (it >= 1000.0) String.format(Locale.US, "%.1fk", it / 1000.0) else String.format(Locale.US, "%.0f", it)
                    } ?: "--",
                    unit = "Ah",
                    tag = "EST",
                    accent = p.accent2,
                    p = p
                )
                RefinedMeasurementCard(
                    modifier = Modifier.weight(1f),
                    label = "SOH (BMS)",
                    value = health.reportedSohPercent?.let { "${it.roundToInt()}" } ?: "--",
                    unit = "%",
                    tag = "BMS",
                    accent = if (health.reportedSohPercent != null) p.positive else p.textMuted,
                    p = p
                )
            }
            Text(
                text = "Configured capacity: ${health.configuredCapacityAh?.let { String.format(Locale.US, "%.0f Ah", it) } ?: "--"} · Implied capacity: ${health.impliedCapacityAh?.let { String.format(Locale.US, "%.0f Ah (EST)", it) } ?: "Need ≥20% span"}. ${health.availableCapacityTrendNote}",
                color = p.textMuted,
                fontSize = 9.sp,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun CapacityCompositionPanel(
    intel: SocCapacityIntelligence,
    p: GigaPowerPalette
) {
    val cap = intel.configuredCapacityAh?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val rem = intel.remainingCapacityAh?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val res = intel.reserveCapacityAh?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val usable = (rem - res).coerceAtLeast(0.0)
    val clampedRes = min(rem, res)
    val used = (cap - rem).coerceAtLeast(0.0)
    val total = max(0.01, cap.takeIf { it > 0.0 } ?: rem.takeIf { it > 0.0 } ?: 1.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Remaining Capacity Breakdown", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            Text(intel.remainingCapacityBasis, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }

        // Stacked visual bar
        Canvas(modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            drawRect(color = p.border.copy(alpha = 0.55f), size = size)
            if (cap > 0.0 || rem > 0.0) {
                val resW = ((clampedRes / total) * size.width).toFloat().let {
                    if (it.isFinite()) it.coerceIn(0f, size.width) else 0f
                }
                val usableW = ((usable / total) * size.width).toFloat().let {
                    if (it.isFinite()) it.coerceIn(0f, (size.width - resW).coerceAtLeast(0f)) else 0f
                }
                if (resW > 0f) {
                    drawRect(color = p.warning, topLeft = Offset.Zero, size = Size(resW, size.height))
                }
                if (usableW > 0f) {
                    drawRect(color = p.positive, topLeft = Offset(resW, 0f), size = Size(usableW, size.height))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LegendChip("Usable ${String.format(Locale.US, "%.1fAh", usable)}", p.positive)
            LegendChip("Reserve ${String.format(Locale.US, "%.1fAh", res)}", p.warning)
            LegendChip("Used ${String.format(Locale.US, "%.1fAh", used)}", p.textMuted)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            RuntimeBreakdownMini("CONFIG Ah", intel.configuredCapacityAh?.let { String.format(Locale.US, "%.0f Ah", it) } ?: "--", p.textPrimary, p)
            RuntimeBreakdownMini("REM. Ah", intel.remainingCapacityAh?.let { String.format(Locale.US, "%.1f Ah", it) } ?: "--", p.positive, p)
            RuntimeBreakdownMini("AVAIL. Wh", intel.availableEnergyWh?.let { BatteryAnalyticsEngine.formatEnergy(it) } ?: "--", p.accent, p)
            RuntimeBreakdownMini("USABLE Wh", intel.usableRemainingEnergyWh?.let { BatteryAnalyticsEngine.formatEnergy(it) } ?: "--", p.accent2, p)
        }
    }
}

@Composable
private fun InteractiveSmoothSocChart(
    points: List<SocHistoryPoint>,
    lowSocThresholdPercent: Double,
    p: GigaPowerPalette
) {
    var selectedIdx by remember(points.size) { mutableStateOf<Int?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val detailFmt = remember { SimpleDateFormat("MMM d HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SOC History (0–100%)", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendChip("SOC %", p.positive)
                val safeReserveLabel = lowSocThresholdPercent.takeIf { it.isFinite() }?.roundToInt() ?: 20
                LegendChip("Reserve $safeReserveLabel%", p.warning)
            }
        }

        val sel = selectedIdx?.coerceIn(0, points.lastIndex)
        if (sel != null) {
            val pt = points[sel]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.surface)
                    .border(1.dp, p.positive.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(detailFmt.format(Date(pt.timestampMs)), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                val socText = pt.socPercent.takeIf { it.isFinite() }?.let { "${it.roundToInt()}% SOC" } ?: "--"
                Text(socText, color = p.positive, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .pointerInput(points.size) {
                    detectTapGestures { offset ->
                        if (size.width <= 0 || points.size <= 1) return@detectTapGestures
                        val frac = (offset.x / size.width.toFloat())
                        if (!frac.isFinite()) return@detectTapGestures
                        selectedIdx = (frac.coerceIn(0f, 1f) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                    }
                }
                .pointerInput(points.size) {
                    detectHorizontalDragGestures { change, _ ->
                        if (size.width <= 0 || points.size <= 1) return@detectHorizontalDragGestures
                        val frac = (change.position.x / size.width.toFloat())
                        if (!frac.isFinite()) return@detectHorizontalDragGestures
                        selectedIdx = (frac.coerceIn(0f, 1f) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                    }
                }
        ) {
            if (size.width <= 0f || size.height <= 0f || points.size < 2) return@Canvas
            val topPad = 8.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
            fun xFor(idx: Int): Float = (idx.toFloat() / max(1, points.size - 1).toFloat()) * size.width
            fun yFor(soc: Double): Float {
                val safe = if (soc.isFinite()) soc.coerceIn(0.0, 100.0) else 0.0
                return (size.height - bottomPad - ((safe / 100.0).toFloat() * plotH)).coerceIn(topPad, size.height - bottomPad)
            }

            // Reserve dashed line
            val ry = yFor(lowSocThresholdPercent)
            drawLine(
                color = p.warning.copy(alpha = 0.78f),
                start = Offset(0f, ry),
                end = Offset(size.width, ry),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            // Smooth cubic Bezier path split cleanly at communication gaps
            val linePath = Path()
            val fillPath = Path()
            var segOpen = false
            var lastX = 0f
            var lastY = 0f
            for (i in points.indices) {
                val soc = points[i].socPercent
                val isBreak = (i > 0 && points[i].breakBefore) || !soc.isFinite()
                if (isBreak) {
                    if (segOpen) {
                        fillPath.lineTo(lastX, size.height - bottomPad)
                        fillPath.close()
                        segOpen = false
                    }
                    if (!soc.isFinite()) continue
                }
                val x = xFor(i)
                val y = yFor(soc)
                if (!segOpen) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height - bottomPad)
                    fillPath.lineTo(x, y)
                    segOpen = true
                } else {
                    val cx = (lastX + x) / 2f
                    linePath.cubicTo(cx, lastY, cx, y, x, y)
                    fillPath.cubicTo(cx, lastY, cx, y, x, y)
                }
                lastX = x
                lastY = y
            }
            if (segOpen) {
                fillPath.lineTo(lastX, size.height - bottomPad)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(p.positive.copy(alpha = 0.25f), Color.Transparent))
                )
                drawPath(
                    path = linePath,
                    color = p.positive,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            val active = selectedIdx?.coerceIn(0, points.lastIndex)
            if (active != null && points[active].socPercent.isFinite()) {
                val sx = xFor(active)
                val sy = yFor(points[active].socPercent)
                drawLine(color = p.textMuted.copy(alpha = 0.6f), start = Offset(sx, 0f), end = Offset(sx, size.height), strokeWidth = 1.dp.toPx())
                drawCircle(color = p.positive, radius = 4.5.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = p.surface, radius = 2.dp.toPx(), center = Offset(sx, sy))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeFmt.format(Date(points.first().timestampMs)), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            Text("Tap or drag to inspect SOC", color = p.textMuted.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
            Text(timeFmt.format(Date(points.last().timestampMs)), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
    }
}

// -------------------- Small Shared Helpers --------------------

@Composable
private fun StatusChipBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, color = color, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun InfoBannerBox(text: String, accent: Color, p: GigaPowerPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.inset)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Text(text, color = p.textMuted, fontSize = 10.sp, lineHeight = 14.sp)
    }
}

internal fun formatRuntimeScenarioSummary(
    loadPowerW: Double?,
    runtimeToDepletionHours: Double?,
    unavailableReason: String?
): String {
    val safePower = loadPowerW?.takeIf { it.isFinite() } ?: return unavailableReason ?: "--"
    val watts = String.format(Locale.US, "%.0f", safePower)
    val depletion = BatteryAnalyticsEngine.formatRuntimeHours(runtimeToDepletionHours)
    return "$watts W · 0%: $depletion"
}

private fun formatCompactEnergyNum(wh: Double): String =
    if (abs(wh) >= 1000.0) String.format(Locale.US, "%.2f", wh / 1000.0)
    else String.format(Locale.US, "%.1f", wh)

private fun energyUnit(wh: Double): String =
    if (abs(wh) >= 1000.0) "kWh" else "Wh"
