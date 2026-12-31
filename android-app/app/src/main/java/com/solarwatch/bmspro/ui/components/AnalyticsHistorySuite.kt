package com.solarwatch.bmspro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.solarwatch.bmspro.ui.theme.GigaPowerThemes
import com.solarwatch.bmspro.ui.theme.GraphPreferences
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Unified Historical Graphs + Energy Analytics Summary section.
 *
 * Strictly plots and summarizes real stored/streamed [TelemetryHistorySample] records:
 * - Breaks line paths across missing data gaps (never interpolates missing telemetry).
 * - Displays explicit unavailable state for Temperature History (not stored in history schema).
 * - Clearly distinguishes Measured values from Calculated statistics.
 */
@Composable
fun EnergyAnalyticsSuite(
    samples: List<TelemetryHistorySample>,
    preferences: GraphPreferences,
    onUpdatePreferences: (GraphPreferences) -> Unit,
    isLoadingHistory: Boolean,
    historyError: String?,
    onRefreshHistory: () -> Unit,
    nowWallMs: Long,
    showAnalyticsSummary: Boolean = true,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember(preferences.range) {
        mutableStateOf(AnalyticsTimeRange.fromGraphRange(preferences.range))
    }
    var selectedMetric by remember(preferences.metric) {
        mutableStateOf(AnalyticsChartMetric.fromGraphMetric(preferences.metric))
    }

    val filtered = remember(samples, selectedRange, nowWallMs / 5000L) {
        EnergyAnalyticsEvaluator.filterByRange(samples, selectedRange, nowWallMs)
    }
    val summary = remember(filtered, nowWallMs / 5000L) {
        EnergyAnalyticsEvaluator.computeSummary(
            filteredSamples = filtered,
            nowMs = nowWallMs,
            hasTemperatureHistory = false
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfessionalHistoryGraphCard(
            filtered = filtered,
            totalLoadedCount = samples.size,
            selectedRange = selectedRange,
            selectedMetric = selectedMetric,
            hiddenCells = preferences.hiddenCells,
            summary = summary,
            isLoadingHistory = isLoadingHistory,
            historyError = historyError,
            onSelectRange = { next ->
                selectedRange = next
                next.persistedRange?.let { persisted ->
                    onUpdatePreferences(preferences.copy(range = persisted))
                }
            },
            onSelectMetric = { next ->
                selectedMetric = next
                next.persistedMetric?.let { persisted ->
                    onUpdatePreferences(preferences.copy(metric = persisted))
                }
            },
            onUpdateHiddenCells = { nextHidden ->
                onUpdatePreferences(preferences.copy(hiddenCells = nextHidden))
            },
            onRefreshHistory = onRefreshHistory
        )

        if (showAnalyticsSummary) {
            EnergyAnalyticsSummaryCard(
                summary = summary,
                rangeLabel = selectedRange.label
            )
        }
    }
}

@Composable
private fun ProfessionalHistoryGraphCard(
    filtered: List<TelemetryHistorySample>,
    totalLoadedCount: Int,
    selectedRange: AnalyticsTimeRange,
    selectedMetric: AnalyticsChartMetric,
    hiddenCells: Set<Int>,
    summary: EnergyAnalyticsSummary,
    isLoadingHistory: Boolean,
    historyError: String?,
    onSelectRange: (AnalyticsTimeRange) -> Unit,
    onSelectMetric: (AnalyticsChartMetric) -> Unit,
    onUpdateHiddenCells: (Set<Int>) -> Unit,
    onRefreshHistory: () -> Unit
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

    var selectedIdx by remember(filtered.size, selectedMetric, selectedRange) {
        mutableStateOf<Int?>(null)
    }

    val cellCount = remember(filtered) {
        val firstWithCells = filtered.firstOrNull { it.cellVoltagesV.isNotEmpty() }
        min(8, firstWithCells?.cellVoltagesV?.size ?: 8)
    }
    val visibleCells = (1..cellCount).filter { it !in hiddenCells }

    val timeFmt = remember(selectedRange) {
        when (selectedRange) {
            AnalyticsTimeRange.D7, AnalyticsTimeRange.D30 -> SimpleDateFormat("MMM d", Locale.getDefault())
            AnalyticsTimeRange.H24 -> SimpleDateFormat("HH:mm", Locale.getDefault())
            else -> SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        }
    }
    val detailTimeFmt = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(emerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = emeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Historical Telemetry Graphs",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} in ${selectedRange.label} · $totalLoadedCount loaded · ${EnergyAnalyticsEvaluator.formatCoverageWindow(summary.oldestTimestampMs, summary.newestTimestampMs)}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isLoadingHistory) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = cyanBright
                    )
                } else {
                    IconButton(onClick = onRefreshHistory) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh history",
                            tint = cyanBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Stale or Error Notices
            if (!historyError.isNullOrBlank()) {
                HistoryNoticeBanner(
                    icon = Icons.Rounded.ErrorOutline,
                    text = historyError,
                    color = danger,
                    isDark = isDark
                )
            } else if (summary.isStaleWindow && filtered.isNotEmpty()) {
                HistoryNoticeBanner(
                    icon = Icons.Rounded.Schedule,
                    text = "History window is stale — latest stored point is ${detailTimeFmt.format(Date(summary.newestTimestampMs!!))}.",
                    color = amber,
                    isDark = isDark
                )
            }

            // Metric Selector Rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalyticsChartMetric.entries.forEach { metric ->
                    val active = selectedMetric == metric
                    Surface(
                        onClick = { onSelectMetric(metric) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) cyan.copy(alpha = if (isDark) 0.18f else 0.14f) else recessedBg,
                        border = BorderStroke(1.dp, if (active) cyanBright else hairline),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Text(
                            text = metric.label,
                            color = if (active) cyanBright else p.textMuted,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            // Time-Range Selector Row (1H, 6H, 24H, 7D, 30D)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalyticsTimeRange.entries.forEach { range ->
                    val active = selectedRange == range
                    Surface(
                        onClick = { onSelectRange(range) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) emerald.copy(alpha = if (isDark) 0.18f else 0.14f) else Color.Transparent,
                        border = BorderStroke(1.dp, if (active) emeraldBright else hairline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = range.label,
                                color = if (active) emeraldBright else p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 30D Data Cap Disclosure (Honest reporting of Firestore page limit)
            if (selectedRange == AnalyticsTimeRange.D30 || selectedRange == AnalyticsTimeRange.D7) {
                Text(
                    text = "Shows stored records returned by cloud history (up to 60 recent Firestore docs plus in-session live stream).",
                    color = p.textMuted,
                    fontSize = 9.sp
                )
            }

            // Cell Series Toggle Chips when Cells metric is active
            if (selectedMetric == AnalyticsChartMetric.CELLS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..cellCount).forEach { cellNum ->
                        val hidden = cellNum in hiddenCells
                        val color = GigaPowerThemes.cellSeriesColors[(cellNum - 1) % GigaPowerThemes.cellSeriesColors.size]
                        Surface(
                            modifier = Modifier.clickable {
                                val next = if (hidden) hiddenCells - cellNum else hiddenCells + cellNum
                                onUpdateHiddenCells(next)
                            },
                            shape = RoundedCornerShape(7.dp),
                            color = if (hidden) Color.Transparent else color.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (hidden) hairline else color)
                        ) {
                            Text(
                                text = "C$cellNum",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                color = if (hidden) p.textMuted else color,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                    if (hiddenCells.isNotEmpty()) {
                        TextButton(
                            onClick = { onUpdateHiddenCells(emptySet()) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Show All", fontSize = 10.sp, color = cyanBright)
                        }
                    }
                }
            }

            // Chart Content Area
            when {
                selectedMetric == AnalyticsChartMetric.TEMPERATURE -> {
                    EmptyOrUnavailableChartBox(
                        recessedBg = recessedBg,
                        hairline = hairline,
                        icon = Icons.Rounded.DeviceThermostat,
                        iconColor = amber,
                        title = "Temperature History Unavailable",
                        subtitle = "Stored historical samples currently record SOC, voltage, current, power, spread, and cell voltages only. Live probe temperatures are shown on Overview and Cells."
                    )
                }

                filtered.size < 2 -> {
                    EmptyOrUnavailableChartBox(
                        recessedBg = recessedBg,
                        hairline = hairline,
                        icon = Icons.Rounded.Info,
                        iconColor = cyanBright,
                        title = when {
                            isLoadingHistory -> "Loading genuine cloud history..."
                            filtered.isEmpty() -> "No genuine BMS history in ${selectedRange.label}"
                            else -> "1 genuine sample received — awaiting next packet"
                        },
                        subtitle = "Charts plot strictly real JK BMS frames with zero fabricated or interpolated points."
                    )
                }

                else -> {
                    val chartColors = when (selectedMetric) {
                        AnalyticsChartMetric.SOC -> emeraldBright
                        AnalyticsChartMetric.VOLTAGE -> cyanBright
                        AnalyticsChartMetric.CURRENT -> emeraldBright
                        AnalyticsChartMetric.POWER -> cyanBright
                        AnalyticsChartMetric.TREND -> emeraldBright
                        AnalyticsChartMetric.DELTA -> amber
                        AnalyticsChartMetric.CELLS -> cyanBright
                        AnalyticsChartMetric.TEMPERATURE -> amber
                    }

                    val stats = remember(filtered, selectedMetric, visibleCells) {
                        val values = ArrayList<Double>()
                        if (selectedMetric == AnalyticsChartMetric.CELLS) {
                            filtered.forEach { s ->
                                visibleCells.forEach { cn ->
                                    s.cellVoltagesV.getOrNull(cn - 1)?.takeIf { it.isFinite() && it > 0.0 }?.let { values.add(it) }
                                }
                            }
                        } else {
                            filtered.forEach { s ->
                                EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric)?.let { values.add(it) }
                            }
                        }
                        if (values.isEmpty()) {
                            Triple(0.0, 1.0, 0.0)
                        } else {
                            Triple(values.minOrNull() ?: 0.0, values.maxOrNull() ?: 1.0, values.average())
                        }
                    }
                    val (minVal, maxVal, avgVal) = stats

                    val minSpan = when (selectedMetric) {
                        AnalyticsChartMetric.SOC -> 2.0
                        AnalyticsChartMetric.CELLS -> 0.02
                        AnalyticsChartMetric.DELTA -> 5.0
                        else -> 0.1
                    }
                    val rawSpan = max(minSpan, maxVal - minVal)
                    val dMin = if (selectedMetric == AnalyticsChartMetric.TREND) min(0.0, minVal - rawSpan * 0.1) else minVal - rawSpan * 0.12
                    val dMax = if (selectedMetric == AnalyticsChartMetric.TREND) max(0.0, maxVal + rawSpan * 0.1) else maxVal + rawSpan * 0.12
                    val dSpan = max(0.0001, dMax - dMin)

                    val minTs = filtered.first().timestampMs
                    val maxTs = filtered.last().timestampMs
                    val midTs = minTs + (maxTs - minTs) / 2L
                    val tsSpan = max(1L, maxTs - minTs)

                    // Compact Min / Avg / Max Stats Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(recessedBg)
                            .border(1.dp, hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "MIN ${EnergyAnalyticsEvaluator.formatMetricValue(minVal, selectedMetric)}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "AVG ${EnergyAnalyticsEvaluator.formatMetricValue(avgVal, selectedMetric)}",
                            color = chartColors,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "MAX ${EnergyAnalyticsEvaluator.formatMetricValue(maxVal, selectedMetric)}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }

                    // Interactive Chart Row (Y-Axis + Canvas with Tap & Horizontal Drag)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .width(46.dp)
                                .height(190.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = EnergyAnalyticsEvaluator.formatAxisLabel(dMax, selectedMetric),
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Text(
                                text = EnergyAnalyticsEvaluator.formatAxisLabel((dMin + dMax) / 2.0, selectedMetric),
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Text(
                                text = EnergyAnalyticsEvaluator.formatAxisLabel(dMin, selectedMetric),
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDark) Color(0xFF04080E) else recessedBg)
                                .border(1.dp, hairline, RoundedCornerShape(12.dp))
                                .pointerInput(filtered) {
                                    detectTapGestures { offset ->
                                        if (size.width <= 0) return@detectTapGestures
                                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        selectedIdx = EnergyAnalyticsEvaluator.findClosestSampleIndex(filtered, ratio)
                                    }
                                }
                                .pointerInput(filtered) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        if (size.width <= 0) return@detectHorizontalDragGestures
                                        val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        selectedIdx = EnergyAnalyticsEvaluator.findClosestSampleIndex(filtered, ratio)
                                    }
                                }
                        ) {
                            val pad = 12.dp.toPx()
                            val w = (size.width - pad * 2f).coerceAtLeast(1f)
                            val h = (size.height - pad * 2f).coerceAtLeast(1f)

                            // Horizontal dashed gridlines
                            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            for (step in 0..4) {
                                val y = pad + (step / 4f) * h
                                drawLine(
                                    color = hairline.copy(alpha = if (step % 2 == 0) 0.9f else 0.45f),
                                    start = Offset(pad, y),
                                    end = Offset(pad + w, y),
                                    strokeWidth = 1f,
                                    pathEffect = dash
                                )
                            }

                            when (selectedMetric) {
                                AnalyticsChartMetric.TREND -> {
                                    // Zero baseline for charge (+) vs discharge (-) bars
                                    val zeroY = pad + h - (((0.0 - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                    drawLine(
                                        color = p.textMuted.copy(alpha = 0.55f),
                                        start = Offset(pad, zeroY),
                                        end = Offset(pad + w, zeroY),
                                        strokeWidth = 1.5f
                                    )
                                    val barW = (w / filtered.size.toFloat() * 0.72f).coerceIn(2f, 10.dp.toPx())
                                    filtered.forEach { s ->
                                        val pw = s.packPowerW
                                        if (!pw.isFinite()) return@forEach
                                        val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                        val y = pad + h - (((pw - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                        val color = when {
                                            s.packCurrentA > EnergyAnalyticsEvaluator.CURRENT_ACTIVE_DEADBAND_A -> emeraldBright
                                            s.packCurrentA < -EnergyAnalyticsEvaluator.CURRENT_ACTIVE_DEADBAND_A -> cyanBright
                                            else -> p.textMuted.copy(alpha = 0.5f)
                                        }
                                        drawLine(
                                            color = color.copy(alpha = 0.85f),
                                            start = Offset(x, zeroY),
                                            end = Offset(x, y),
                                            strokeWidth = barW,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }

                                AnalyticsChartMetric.CELLS -> {
                                    visibleCells.forEach { cellNum ->
                                        val seriesColor = GigaPowerThemes.cellSeriesColors[(cellNum - 1) % GigaPowerThemes.cellSeriesColors.size]
                                        val segments = ArrayList<MutableList<Offset>>()
                                        var currentSeg = mutableListOf<Offset>()
                                        var prevTs: Long? = null
                                        filtered.forEach { s ->
                                            val v = s.cellVoltagesV.getOrNull(cellNum - 1)
                                            if (v == null || !v.isFinite() || v <= 0.0) return@forEach
                                            if (prevTs != null && EnergyAnalyticsEvaluator.hasGapBetween(prevTs!!, s.timestampMs, selectedRange)) {
                                                if (currentSeg.isNotEmpty()) segments.add(currentSeg)
                                                currentSeg = mutableListOf()
                                            }
                                            val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                            val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                            currentSeg.add(Offset(x, y))
                                            prevTs = s.timestampMs
                                        }
                                        if (currentSeg.isNotEmpty()) segments.add(currentSeg)

                                        segments.forEach { seg ->
                                            if (seg.size >= 2) {
                                                drawPath(
                                                    path = buildSmoothAnalyticsPath(seg),
                                                    color = seriesColor,
                                                    style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                )
                                            } else if (seg.size == 1) {
                                                drawCircle(color = seriesColor, radius = 2.6f, center = seg[0])
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    val segments = ArrayList<MutableList<Offset>>()
                                    var currentSeg = mutableListOf<Offset>()
                                    var prevTs: Long? = null
                                    filtered.forEach { s ->
                                        val v = EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric) ?: return@forEach
                                        if (prevTs != null && EnergyAnalyticsEvaluator.hasGapBetween(prevTs!!, s.timestampMs, selectedRange)) {
                                            if (currentSeg.isNotEmpty()) segments.add(currentSeg)
                                            currentSeg = mutableListOf()
                                        }
                                        val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                        val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                        currentSeg.add(Offset(x, y))
                                        prevTs = s.timestampMs
                                    }
                                    if (currentSeg.isNotEmpty()) segments.add(currentSeg)

                                    segments.forEach { seg ->
                                        if (seg.size >= 2) {
                                            val linePath = buildSmoothAnalyticsPath(seg)
                                            val areaPath = Path().apply {
                                                addPath(linePath)
                                                lineTo(seg.last().x, pad + h)
                                                lineTo(seg.first().x, pad + h)
                                                close()
                                            }
                                            drawPath(
                                                path = areaPath,
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        chartColors.copy(alpha = 0.28f),
                                                        chartColors.copy(alpha = 0.04f),
                                                        Color.Transparent
                                                    ),
                                                    startY = pad,
                                                    endY = pad + h
                                                )
                                            )
                                            drawPath(
                                                path = linePath,
                                                color = chartColors,
                                                style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                            )
                                        } else if (seg.size == 1) {
                                            drawCircle(color = chartColors, radius = 3.2f, center = seg[0])
                                        }
                                    }
                                }
                            }

                            // Interactive Crosshair & Selected Point Marker
                            val sIdx = selectedIdx
                            if (sIdx != null && sIdx in filtered.indices) {
                                val sample = filtered[sIdx]
                                val x = pad + ((sample.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                drawLine(
                                    color = p.textPrimary.copy(alpha = 0.65f),
                                    start = Offset(x, pad),
                                    end = Offset(x, pad + h),
                                    strokeWidth = 1.4f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                                )
                                if (selectedMetric != AnalyticsChartMetric.CELLS) {
                                    EnergyAnalyticsEvaluator.readMetricValue(sample, selectedMetric)?.let { v ->
                                        val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                        drawCircle(color = chartColors.copy(alpha = 0.32f), radius = 9.5f, center = Offset(x, y))
                                        drawCircle(color = chartColors, radius = 4.8f, center = Offset(x, y))
                                        drawCircle(color = Color.White, radius = 2.0f, center = Offset(x, y))
                                    }
                                }
                            }
                        }
                    }

                    // X-Axis Timestamps (Start / Mid / End)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 52.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(timeFmt.format(Date(minTs)), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        Text(timeFmt.format(Date(midTs)), color = p.textMuted.copy(alpha = 0.72f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        Text(timeFmt.format(Date(maxTs)), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    }

                    // Legend for Charge/Discharge Trend Chart
                    if (selectedMetric == AnalyticsChartMetric.TREND) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = emeraldBright, label = "Charging (+)")
                            LegendDot(color = cyanBright, label = "Discharging (−)")
                            LegendDot(color = p.textMuted, label = "Idle")
                        }
                    }

                    // Interactive Selected Point Tooltip Card
                    val sIdx = selectedIdx
                    if (sIdx != null && sIdx in filtered.indices) {
                        val s = filtered[sIdx]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(recessedBg)
                                .border(1.dp, chartColors.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${detailTimeFmt.format(Date(s.timestampMs))} · #${s.sequenceNumber}",
                                    color = p.textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = "Tap/drag to inspect",
                                    color = p.textMuted,
                                    fontSize = 9.sp
                                )
                            }
                            if (selectedMetric == AnalyticsChartMetric.CELLS) {
                                val cellSummary = visibleCells.mapNotNull { cn ->
                                    s.cellVoltagesV.getOrNull(cn - 1)?.let { "C$cn ${String.format(Locale.US, "%.3fV", it)}" }
                                }.joinToString(" · ")
                                Text(
                                    text = cellSummary.ifBlank { "No cell voltages recorded" },
                                    color = cyanBright,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            } else {
                                val primary = EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric)?.let {
                                    EnergyAnalyticsEvaluator.formatMetricValue(it, selectedMetric)
                                } ?: "--"
                                Text(
                                    text = "${selectedMetric.label}: $primary  ·  SOC ${String.format(Locale.US, "%.1f%%", s.socPercent)}  ·  ${String.format(Locale.US, "%.2fV", s.packVoltageV)}  ·  ${String.format(Locale.US, "%+.2fA", s.packCurrentA)}",
                                    color = chartColors,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Tap or drag across the chart to inspect real samples · Lines break across missing data gaps",
                            color = p.textMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyAnalyticsSummaryCard(
    summary: EnergyAnalyticsSummary,
    rangeLabel: String
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark

    val cardBg = if (isDark) Color(0xFF0A1118) else p.surface
    val recessedBg = if (isDark) Color(0xFF050A10) else p.inset
    val hairline = if (isDark) Color(0xFF1D2B3A) else p.border

    val emeraldBright = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val cyanBright = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490)
    val amber = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)

    val trendIcon = when (summary.cellSpreadTrend) {
        CellImbalanceTrend.WIDENING -> Icons.Rounded.TrendingUp
        CellImbalanceTrend.CONVERGING -> Icons.Rounded.TrendingDown
        CellImbalanceTrend.STABLE -> Icons.Rounded.TrendingFlat
        CellImbalanceTrend.INSUFFICIENT_DATA -> Icons.Rounded.Info
    }
    val trendColor = when (summary.cellSpreadTrend) {
        CellImbalanceTrend.WIDENING -> amber
        CellImbalanceTrend.CONVERGING -> emeraldBright
        CellImbalanceTrend.STABLE -> cyanBright
        CellImbalanceTrend.INSUFFICIENT_DATA -> p.textMuted
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(cyanBright.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Analytics,
                            contentDescription = null,
                            tint = cyanBright,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Energy Analytics Summary ($rangeLabel)",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (summary.hasData) {
                                "${summary.sampleCount} measured record(s) · ${EnergyAnalyticsEvaluator.formatCoverageWindow(summary.oldestTimestampMs, summary.newestTimestampMs)}"
                            } else {
                                "No stored records in selected window"
                            },
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            if (!summary.hasData) {
                Text(
                    text = "Analytics appear automatically once genuine JK BMS records exist in the selected range.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
                return@Column
            }

            // Voltage Statistics (Calculated from measured samples)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "AVG VOLTAGE",
                    tag = "CALC",
                    value = summary.avgVoltageV?.let { String.format(Locale.US, "%.2f V", it) } ?: "--",
                    accent = cyanBright,
                    bg = recessedBg,
                    border = hairline
                )
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "MIN / MAX V",
                    tag = "MEAS",
                    value = if (summary.minVoltageV != null && summary.maxVoltageV != null) {
                        String.format(Locale.US, "%.2f / %.2fV", summary.minVoltageV, summary.maxVoltageV)
                    } else "--",
                    accent = p.textPrimary,
                    bg = recessedBg,
                    border = hairline
                )
            }

            // Current & Peak Statistics
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "AVG CURRENT",
                    tag = "CALC",
                    value = summary.avgCurrentA?.let { String.format(Locale.US, "%+.2f A", it) } ?: "--",
                    accent = if ((summary.avgCurrentA ?: 0.0) >= 0.0) emeraldBright else cyanBright,
                    bg = recessedBg,
                    border = hairline
                )
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "PEAK CHG / DSG",
                    tag = "MEAS",
                    value = "${summary.peakChargeCurrentA?.let { String.format(Locale.US, "+%.1f", it) } ?: "--"} / ${summary.peakDischargeCurrentA?.let { String.format(Locale.US, "-%.1fA", it) } ?: "--"}",
                    accent = amber,
                    bg = recessedBg,
                    border = hairline
                )
            }

            // SOC Change & Charge/Discharge Duration
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "SOC CHANGE",
                    tag = "CALC",
                    value = EnergyAnalyticsEvaluator.formatSignedDelta(summary.socDeltaPercent, "%", 1),
                    subtitle = if (summary.socStartPercent != null && summary.socEndPercent != null) {
                        "${String.format(Locale.US, "%.0f", summary.socStartPercent)}% → ${String.format(Locale.US, "%.0f", summary.socEndPercent)}%"
                    } else null,
                    accent = when {
                        (summary.socDeltaPercent ?: 0.0) > 0.0 -> emeraldBright
                        (summary.socDeltaPercent ?: 0.0) < 0.0 -> cyanBright
                        else -> p.textMuted
                    },
                    bg = recessedBg,
                    border = hairline
                )
                AnalyticsMetricTile(
                    modifier = Modifier.weight(1f),
                    label = "CHG / DSG TIME",
                    tag = "CALC",
                    value = "${EnergyAnalyticsEvaluator.formatDuration(summary.chargeDurationMs)} / ${EnergyAnalyticsEvaluator.formatDuration(summary.dischargeDurationMs)}",
                    subtitle = if (summary.skippedGapCount > 0) "${summary.skippedGapCount} gap(s) excluded" else "Continuous intervals only",
                    accent = p.textPrimary,
                    bg = recessedBg,
                    border = hairline
                )
            }

            // Cell Imbalance Trend & Temperature Trend
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(recessedBg)
                        .border(1.dp, hairline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CELL SPREAD", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                        Text("CALC", color = cyanBright, fontFamily = FontFamily.Monospace, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(imageVector = trendIcon, contentDescription = null, tint = trendColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = summary.cellSpreadTrend.label,
                            color = trendColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Avg ${EnergyAnalyticsEvaluator.roundMv(summary.avgCellDiffMv)} · Max ${EnergyAnalyticsEvaluator.roundMv(summary.maxCellDiffMv)}",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(recessedBg)
                        .border(1.dp, hairline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TEMP TREND", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                        Text("N/A", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Unavailable",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Not stored in history docs",
                        color = p.textMuted,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "MEAS = direct JK BMS reading · CALC = derived strictly from stored records (missing gaps excluded).",
                color = p.textMuted,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun AnalyticsMetricTile(
    modifier: Modifier,
    label: String,
    tag: String,
    value: String,
    accent: Color,
    bg: Color,
    border: Color,
    subtitle: String? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = LocalGigaPowerPalette.current.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = tag,
                color = if (tag == "MEAS") Color(0xFF34D399) else Color(0xFF22D3EE),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp
            )
        }
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = LocalGigaPowerPalette.current.textMuted,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyOrUnavailableChartBox(
    recessedBg: Color,
    hairline: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String
) {
    val p = LocalGigaPowerPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(recessedBg)
            .border(1.dp, hairline, RoundedCornerShape(12.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
            Text(
                text = title,
                color = p.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            Text(
                text = subtitle,
                color = p.textMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun HistoryNoticeBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = if (isDark) 0.12f else 0.09f))
            .border(1.dp, color.copy(alpha = 0.36f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = LocalGigaPowerPalette.current.textMuted,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun buildSmoothAnalyticsPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val midX = (p0.x + p1.x) * 0.5f
        path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
    return path
}
