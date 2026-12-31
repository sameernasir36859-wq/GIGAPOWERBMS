package com.solarwatch.bmspro.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Advanced graphical 8-Cell Battery Matrix visualization.
 *
 * Strictly consumes [BatteryHealthAssessment] computed from genuine JK BMS telemetry.
 * Does not modify cell-voltage calculations or BMS protocol interpretation.
 */
@Composable
fun CellMatrixGridCard(
    assessment: BatteryHealthAssessment,
    telemetry: RemoteTelemetryFrame? = null,
    showThermalProbes: Boolean = false,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val cardBg = if (isDark) Color(0xFF0A1118) else p.surface
    val recessedBg = if (isDark) Color(0xFF050A10) else p.inset
    val hairline = if (isDark) Color(0xFF1D2B3A) else p.border

    val emerald = if (isDark) Color(0xFF10B981) else Color(0xFF059669)
    val emeraldBright = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val cyan = if (isDark) Color(0xFF06B6D4) else Color(0xFF0891B2)
    val cyanBright = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490)
    val amber = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val danger = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626)

    val statusColor = when (assessment.overallStatus) {
        BatteryHealthStatus.NORMAL -> emeraldBright
        BatteryHealthStatus.WARNING -> amber
        BatteryHealthStatus.CRITICAL -> danger
        BatteryHealthStatus.STALE -> amber
        BatteryHealthStatus.OFFLINE, BatteryHealthStatus.UNAVAILABLE -> p.textMuted
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            1.dp,
            when (assessment.overallStatus) {
                BatteryHealthStatus.CRITICAL -> danger.copy(alpha = 0.65f)
                BatteryHealthStatus.WARNING -> amber.copy(alpha = 0.55f)
                BatteryHealthStatus.NORMAL -> cyan.copy(alpha = 0.30f)
                else -> hairline
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = cyanBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "8-Cell Voltage Matrix",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${assessment.validCellCount}/8 cells reporting · ${assessment.deltaSource}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = assessment.overallStatus.label,
                        color = statusColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // Summary KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CellMatrixSummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "MIN${assessment.minCellNumber?.let { " C$it" } ?: ""}",
                    value = assessment.minV?.let { String.format(Locale.US, "%.3fV", it) } ?: "--",
                    accent = if (assessment.minV != null) amber else p.textMuted,
                    bg = recessedBg,
                    border = hairline
                )
                CellMatrixSummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "AVERAGE",
                    value = assessment.avgV?.let { String.format(Locale.US, "%.3fV", it) } ?: "--",
                    accent = if (assessment.avgV != null) cyanBright else p.textMuted,
                    bg = recessedBg,
                    border = hairline
                )
                CellMatrixSummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "MAX${assessment.maxCellNumber?.let { " C$it" } ?: ""}",
                    value = assessment.maxV?.let { String.format(Locale.US, "%.3fV", it) } ?: "--",
                    accent = if (assessment.maxV != null) emeraldBright else p.textMuted,
                    bg = recessedBg,
                    border = hairline
                )
                CellMatrixSummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "SPREAD",
                    value = assessment.deltaMv?.let { "${it.roundToInt()}mV" } ?: "--",
                    accent = when {
                        assessment.deltaMv == null -> p.textMuted
                        BatteryHealthEvaluator.isAbnormalSpreadDelta(assessment.deltaMv, assessment.thresholds) -> amber
                        else -> cyanBright
                    },
                    bg = recessedBg,
                    border = hairline
                )
            }

            // Voltage Spread Distribution Rail (Visual Comparison of C1–C8)
            CellDistributionRail(
                assessment = assessment,
                recessedBg = recessedBg,
                hairline = hairline,
                emerald = emeraldBright,
                cyan = cyanBright,
                amber = amber,
                danger = danger,
                muted = p.textMuted
            )

            // 8 Graphical Battery-Cell Indicators (Responsive 2x4 Grid)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val perRow = if (maxWidth >= 320.dp) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    assessment.cells.chunked(perRow).forEach { rowCells ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCells.forEach { cell ->
                                GraphicalCellTile(
                                    modifier = Modifier.weight(1f),
                                    cell = cell,
                                    recessedBg = recessedBg,
                                    hairline = hairline,
                                    emerald = emerald,
                                    emeraldBright = emeraldBright,
                                    cyan = cyan,
                                    cyanBright = cyanBright,
                                    amber = amber,
                                    danger = danger,
                                    textPrimary = p.textPrimary,
                                    muted = p.textMuted,
                                    isDark = isDark
                                )
                            }
                            repeat(perRow - rowCells.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Balancer Status Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(recessedBg)
                    .border(1.dp, if (assessment.isBalancingActive) cyan.copy(alpha = 0.45f) else hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = if (assessment.isBalancingActive) cyanBright else p.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Active Balancer: ${assessment.balancerStateLabel}",
                        color = if (assessment.isBalancingActive) cyanBright else p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                }
                assessment.thresholds.balanceTriggerDiffV?.let { trig ->
                    Text(
                        text = "Trig ${(trig * 1000.0).roundToInt()}mV",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }

            // Active Threshold Warnings (shown only when real warnings exist)
            if (assessment.warnings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    assessment.warnings.forEach { warn ->
                        val wColor = if (warn.severity == BatteryHealthStatus.CRITICAL) danger else amber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(wColor.copy(alpha = if (isDark) 0.12f else 0.09f))
                                .border(1.dp, wColor.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (warn.severity == BatteryHealthStatus.CRITICAL) {
                                    Icons.Rounded.BatteryAlert
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = warn.category,
                                tint = wColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${warn.category}: ${warn.message}",
                                color = wColor,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }

            // Optional Thermal & Protection Probes Panel (for dedicated Cells tab)
            if (showThermalProbes) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeviceThermostat,
                            contentDescription = null,
                            tint = emeraldBright,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Thermal & Protection Probes",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "MOSFET",
                            value = telemetry?.mosfetTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                            accent = amber,
                            bg = recessedBg,
                            border = hairline
                        )
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "TEMP 1",
                            value = telemetry?.batteryTemp1C?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                            accent = emeraldBright,
                            bg = recessedBg,
                            border = hairline
                        )
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "TEMP 2",
                            value = telemetry?.batteryTemp2C?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                            accent = cyanBright,
                            bg = recessedBg,
                            border = hairline
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "CHG MOS",
                            value = when (telemetry?.chargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" },
                            accent = if (telemetry?.chargeMosfetOn == true) emeraldBright else if (telemetry?.chargeMosfetOn == false) danger else p.textMuted,
                            bg = recessedBg,
                            border = hairline
                        )
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "DSG MOS",
                            value = when (telemetry?.dischargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" },
                            accent = if (telemetry?.dischargeMosfetOn == true) cyanBright else if (telemetry?.dischargeMosfetOn == false) danger else p.textMuted,
                            bg = recessedBg,
                            border = hairline
                        )
                        CellMatrixSummaryTile(
                            modifier = Modifier.weight(1f),
                            label = "SOH (BMS)",
                            value = assessment.reportedSohPercent?.let { "${it.roundToInt()}%" } ?: "N/A",
                            accent = if (assessment.reportedSohPercent != null) emeraldBright else p.textMuted,
                            bg = recessedBg,
                            border = hairline
                        )
                    }
                    Text(
                        text = "JK BMS provides pack-level temperature probes only (individual per-cell temperatures are unavailable).",
                        color = p.textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GraphicalCellTile(
    modifier: Modifier,
    cell: CellHealthRow,
    recessedBg: Color,
    hairline: Color,
    emerald: Color,
    emeraldBright: Color,
    cyan: Color,
    cyanBright: Color,
    amber: Color,
    danger: Color,
    textPrimary: Color,
    muted: Color,
    isDark: Boolean
) {
    val animatedFill by animateFloatAsState(
        targetValue = if (cell.voltageV != null) cell.barFraction else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "cellTileFill_${cell.cellNumber}"
    )

    val cellAccent = when {
        cell.voltageV == null || cell.status == BatteryHealthStatus.OFFLINE -> muted
        cell.status == BatteryHealthStatus.CRITICAL -> danger
        cell.status == BatteryHealthStatus.WARNING -> amber
        cell.status == BatteryHealthStatus.STALE -> amber.copy(alpha = 0.8f)
        cell.isHighest -> emeraldBright
        cell.isLowest -> amber
        cell.isBalancingActiveOnPair -> cyanBright
        else -> cyan
    }

    val fillGradient = when {
        cell.voltageV == null || cell.status == BatteryHealthStatus.OFFLINE ->
            listOf(muted.copy(alpha = 0.35f), muted.copy(alpha = 0.15f))
        cell.status == BatteryHealthStatus.CRITICAL -> listOf(danger, Color(0xFF991B1B))
        cell.status == BatteryHealthStatus.WARNING -> listOf(amber, Color(0xFF92400E))
        cell.isHighest -> listOf(emeraldBright, emerald.copy(alpha = 0.65f))
        cell.isLowest -> listOf(amber, cyan.copy(alpha = 0.55f))
        else -> listOf(cyanBright, cyan.copy(alpha = 0.55f))
    }

    val badgeText = when {
        cell.voltageV == null -> null
        cell.status == BatteryHealthStatus.CRITICAL -> "CRIT"
        cell.status == BatteryHealthStatus.WARNING -> "WARN"
        cell.isHighest && cell.isBalancingActiveOnPair -> "MAX·B"
        cell.isLowest && cell.isBalancingActiveOnPair -> "MIN·B"
        cell.isHighest -> "MAX"
        cell.isLowest -> "MIN"
        cell.isBalancingActiveOnPair -> "BAL"
        else -> null
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(recessedBg)
            .border(
                width = if (cell.isHighest || cell.isLowest || cell.status == BatteryHealthStatus.CRITICAL) 1.2.dp else 1.dp,
                color = if (cell.isHighest || cell.isLowest || cell.status == BatteryHealthStatus.CRITICAL || cell.status == BatteryHealthStatus.WARNING) {
                    cellAccent.copy(alpha = 0.65f)
                } else {
                    hairline
                },
                shape = RoundedCornerShape(13.dp)
            )
            .padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Cell Label + Tag
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "C${cell.cellNumber}",
                color = if (cell.isHighest || cell.isLowest) cellAccent else muted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(cellAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = cellAccent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Mini Graphical Vertical Battery Cell
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                    .background(cellAccent.copy(alpha = 0.65f))
            )
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isDark) Color(0xFF0A141E) else Color(0xFF0F172A))
                    .border(1.dp, cellAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    .padding(2.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (animatedFill > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(animatedFill.coerceIn(0.06f, 1f))
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(fillGradient))
                    )
                }
                if (cell.isBalancingActiveOnPair) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = "Balancing active",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(12.dp)
                    )
                }
            }
        }

        // Voltage & Delta Readout
        Text(
            text = cell.voltageV?.let { String.format(Locale.US, "%.3f", it) } ?: "--",
            color = if (cell.voltageV == null || cell.status == BatteryHealthStatus.OFFLINE) muted else textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1
        )
        Text(
            text = cell.voltageV?.let { BatteryHealthEvaluator.formatSignedMv(cell.deltaFromAvgMv) } ?: "N/A",
            color = if (cell.deltaFromAvgMv == null) muted else cellAccent,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun CellDistributionRail(
    assessment: BatteryHealthAssessment,
    recessedBg: Color,
    hairline: Color,
    emerald: Color,
    cyan: Color,
    amber: Color,
    danger: Color,
    muted: Color
) {
    val validCells = assessment.cells.filter { it.voltageV != null }
    val minV = assessment.minV
    val maxV = assessment.maxV
    val avgV = assessment.avgV

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(recessedBg)
            .border(1.dp, hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CELL DISTRIBUTION",
                color = muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = if (minV != null && maxV != null) {
                    "Δ ${((maxV - minV) * 1000.0).roundToInt()} mV span"
                } else {
                    "Waiting for cells"
                },
                color = cyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val padX = 8.dp.toPx()
            val w = (size.width - padX * 2f).coerceAtLeast(1f)
            val cy = size.height * 0.5f

            drawLine(
                color = hairline,
                start = Offset(padX, cy),
                end = Offset(padX + w, cy),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )

            if (validCells.isNotEmpty() && minV != null && maxV != null) {
                if (avgV != null) {
                    val ax = padX + EnergyAnalyticsEvaluator.computeCellMarkerPosition(avgV, minV, maxV) * w
                    drawLine(
                        color = cyan.copy(alpha = 0.65f),
                        start = Offset(ax, 2.dp.toPx()),
                        end = Offset(ax, size.height - 2.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }

                validCells.forEach { cell ->
                    val v = cell.voltageV ?: return@forEach
                    val x = padX + EnergyAnalyticsEvaluator.computeCellMarkerPosition(v, minV, maxV) * w
                    val color = when {
                        cell.status == BatteryHealthStatus.CRITICAL -> danger
                        cell.status == BatteryHealthStatus.WARNING -> amber
                        cell.isHighest -> emerald
                        cell.isLowest -> amber
                        else -> cyan
                    }
                    drawCircle(
                        color = color,
                        radius = if (cell.isHighest || cell.isLowest) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = Offset(x, cy)
                    )
                }
            }
        }
    }
}

@Composable
private fun CellMatrixSummaryTile(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    border: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = LocalGigaPowerPalette.current.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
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
