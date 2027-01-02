package com.solarwatch.bmspro.ui.components

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
 * Unified Historical Telemetry Graph + Energy Analytics Summary section.
 *
 * Strictly plots and summarizes real stored/streamed [TelemetryHistorySample] records:
 * - Deduplicates identical timestamps and sorts strictly chronologically by timestampMs.
 * - Breaks line paths and shades intervals across communication gaps (never interpolates).
 * - Displays an honest unavailable state for Temperature History (not stored in history schema).
 * - Uses bucketed min/max decimation ONLY for rendering very large series; statistics and
 *   interactive touch inspection always operate on the original real samples.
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
            .distinctBy { it.timestampMs }
            .sortedBy { it.timestampMs }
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

private data class GraphWindowStats(
    val minVal: Double,
    val maxVal: Double,
    val avgVal: Double,
    val latestVal: Double?,
    val firstVal: Double?,
    val minIndex: Int?,
    val maxIndex: Int?,
    val latestIndex: Int?,
    val validCount: Int
)

private data class MetricVisualPalette(
    val primary: Color,
    val softBg: Color,
    val border: Color,
    val negative: Color
)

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

    val cardBg = p.surface
    val cardBorder = p.border
    val plotTopBg = if (isDark) p.inset else Color(0xFFF6FAFE)
    val plotBottomBg = if (isDark) p.canvas else p.surface
    val subtleSurface = p.inset
    val hairline = p.border
    val gridLine = if (isDark) p.grid else Color(0xFFE2ECF5)

    val textPrimary = p.textPrimary
    val textSecondary = if (isDark) p.textPrimary.copy(alpha = 0.82f) else p.textMuted
    val textMuted = p.textMuted

    val emerald = if (isDark) p.positive else Color(0xFF059669)
    val emeraldBright = if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
    val teal = if (isDark) p.accent else Color(0xFF0E7490)
    val cyan = if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val cyanBright = if (isDark) Color(0xFF38BDF8) else Color(0xFF06B6D4)
    val amber = p.warning
    val danger = p.danger

    val metricPalette = remember(selectedMetric, p) {
        fun buildPalette(primary: Color, lightSoftBg: Color, lightBorder: Color, negative: Color): MetricVisualPalette {
            return if (isDark) {
                MetricVisualPalette(
                    primary = primary,
                    softBg = primary.copy(alpha = 0.16f),
                    border = primary.copy(alpha = 0.45f),
                    negative = negative
                )
            } else {
                MetricVisualPalette(primary, lightSoftBg, lightBorder, negative)
            }
        }
        when (selectedMetric) {
            AnalyticsChartMetric.SOC -> buildPalette(emerald, Color(0xFFECFDF5), Color(0xFF6EE7B7), cyan)
            AnalyticsChartMetric.VOLTAGE -> buildPalette(teal, Color(0xFFECFEFF), Color(0xFF67E8F9), danger)
            AnalyticsChartMetric.CURRENT -> buildPalette(emerald, Color(0xFFECFDF5), Color(0xFF6EE7B7), cyan)
            AnalyticsChartMetric.POWER -> buildPalette(cyan, Color(0xFFF0F9FF), Color(0xFF7DD3FC), teal)
            AnalyticsChartMetric.TREND -> buildPalette(emeraldBright, Color(0xFFECFDF5), Color(0xFF6EE7B7), cyanBright)
            AnalyticsChartMetric.CELLS -> buildPalette(teal, Color(0xFFF0F9FF), Color(0xFF7DD3FC), teal)
            AnalyticsChartMetric.DELTA -> buildPalette(amber, Color(0xFFFFFBEB), Color(0xFFFCD34D), amber)
            AnalyticsChartMetric.TEMPERATURE -> buildPalette(amber, Color(0xFFFFFBEB), Color(0xFFFCD34D), amber)
        }
    }

    // Zoom & pan state (non-interfering with vertical dashboard scroll)
    var zoomFactor by remember(selectedRange, selectedMetric) { mutableFloatStateOf(1f) }
    var panOffsetFraction by remember(selectedRange, selectedMetric) { mutableFloatStateOf(0f) }

    // Inspection state: tap pins tooltip until dismissed/changed; drag updates live & clears on release
    var selectedIdx by remember(filtered.size, selectedMetric, selectedRange, zoomFactor, panOffsetFraction) {
        mutableStateOf<Int?>(null)
    }
    var isDragging by remember { mutableStateOf(false) }

    val cellCount = remember(filtered) {
        val firstWithCells = filtered.firstOrNull { it.cellVoltagesV.isNotEmpty() }
        min(8, firstWithCells?.cellVoltagesV?.size ?: 8)
    }
    val visibleCells = (1..cellCount).filter { it !in hiddenCells }

    // Compute visible slice for zoom/pan
    val visibleWindow = remember(filtered, zoomFactor, panOffsetFraction) {
        if (filtered.size < 2 || zoomFactor <= 1.01f) {
            filtered
        } else {
            val fullMinTs = filtered.first().timestampMs
            val fullMaxTs = filtered.last().timestampMs
            val fullSpan = max(1L, fullMaxTs - fullMinTs)
            val winSpan = (fullSpan / zoomFactor).toLong().coerceAtLeast(1000L)
            val maxStart = (fullMaxTs - winSpan).coerceAtLeast(fullMinTs)
            val clampedPan = panOffsetFraction.coerceIn(0f, 1f)
            val winStart = fullMinTs + ((maxStart - fullMinTs) * clampedPan).toLong()
            val winEnd = winStart + winSpan
            filtered.filter { it.timestampMs in winStart..winEnd }.ifEmpty { filtered.takeLast(2) }
        }
    }

    // Detect communication gaps inside the visible window
    val gapCount = remember(visibleWindow, selectedRange) {
        var count = 0
        for (i in 1 until visibleWindow.size) {
            if (EnergyAnalyticsEvaluator.hasGapBetween(visibleWindow[i - 1].timestampMs, visibleWindow[i].timestampMs, selectedRange)) {
                count++
            }
        }
        count
    }

    // Render-only decimation for very large datasets (preserves original visibleWindow for stats & inspection)
    val renderSamples = remember(visibleWindow, selectedMetric) {
        decimateForRender(visibleWindow, selectedMetric, maxVertices = 180)
    }

    val stats = remember(visibleWindow, selectedMetric, visibleCells) {
        computeWindowStats(visibleWindow, selectedMetric, visibleCells)
    }

    val timeFmt = remember(selectedRange, zoomFactor) {
        when {
            selectedRange == AnalyticsTimeRange.D7 || selectedRange == AnalyticsTimeRange.D30 ->
                if (zoomFactor >= 2f) SimpleDateFormat("MMM d HH:mm", Locale.getDefault())
                else SimpleDateFormat("MMM d", Locale.getDefault())
            selectedRange == AnalyticsTimeRange.H24 -> SimpleDateFormat("HH:mm", Locale.getDefault())
            else -> SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        }
    }
    val detailTimeFmt = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }

    val statusText = when {
        !historyError.isNullOrBlank() -> "ERR"
        summary.isStaleWindow && filtered.isNotEmpty() -> "STALE"
        filtered.isEmpty() -> "WAIT"
        selectedRange == AnalyticsTimeRange.H1 && !summary.isStaleWindow -> "LIVE"
        else -> "HIST"
    }
    val statusColor = when (statusText) {
        "LIVE" -> emerald
        "HIST" -> teal
        "STALE" -> amber
        "ERR" -> danger
        else -> textMuted
    }
    val statusBg = if (isDark) {
        statusColor.copy(alpha = 0.16f)
    } else {
        when (statusText) {
            "LIVE" -> Color(0xFFDCFCE7)
            "HIST" -> Color(0xFFE0F2FE)
            "STALE" -> Color(0xFFFEF3C7)
            "ERR" -> Color(0xFFFEE2E2)
            else -> Color(0xFFF1F5F9)
        }
    }

    // Determine period trend delta (latest vs first valid sample in visible window)
    val trendDelta = if (stats.firstVal != null && stats.latestVal != null && stats.validCount >= 2) {
        stats.latestVal - stats.firstVal
    } else null

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 1.dp else 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg)
                .padding(horizontal = 15.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Advanced Chart Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(metricPalette.softBg)
                            .border(1.2.dp, metricPalette.border, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = "Telemetry Graph",
                            tint = metricPalette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Telemetry Graph",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(statusBg)
                                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = statusText,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.4.sp
                                )
                            }
                        }
                        Text(
                            text = if (summary.newestTimestampMs != null) {
                                "${filtered.size} pts · Last ${detailTimeFmt.format(Date(summary.newestTimestampMs))}"
                            } else {
                                "$totalLoadedCount loaded · Waiting for samples"
                            },
                            color = textMuted,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isLoadingHistory) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = teal
                    )
                } else {
                    IconButton(
                        onClick = onRefreshHistory,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(subtleSurface)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh history",
                            tint = teal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Prominent Selected Metric & Latest Measured Reading
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(subtleSurface)
                    .background(
                        Brush.horizontalGradient(
                            listOf(metricPalette.softBg, plotTopBg)
                        )
                    )
                    .border(1.dp, metricPalette.border.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = selectedMetric.label.uppercase(Locale.US),
                        color = metricPalette.primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    )
                    val subtitleNote = when (selectedMetric) {
                        AnalyticsChartMetric.VOLTAGE -> "Pack terminal voltage"
                        AnalyticsChartMetric.CURRENT -> "+ Charging · − Discharging"
                        AnalyticsChartMetric.POWER -> "+ Charge W · − Discharge W"
                        AnalyticsChartMetric.TREND -> "Active flow vs idle intervals"
                        AnalyticsChartMetric.CELLS -> "${visibleCells.size}/$cellCount cell series visible"
                        AnalyticsChartMetric.DELTA -> "Max − Min cell spread"
                        AnalyticsChartMetric.SOC -> "Battery state of charge"
                        AnalyticsChartMetric.TEMPERATURE -> "Sensor history unavailable"
                    }
                    Text(
                        text = subtitleNote,
                        color = textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val latestFormatted = if (selectedMetric == AnalyticsChartMetric.TEMPERATURE || stats.latestVal == null) {
                        "--"
                    } else {
                        formatNumberOnly(stats.latestVal, selectedMetric)
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = latestFormatted,
                            color = if (selectedMetric == AnalyticsChartMetric.TEMPERATURE) textMuted else textPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            maxLines = 1
                        )
                        if (selectedMetric != AnalyticsChartMetric.TEMPERATURE) {
                            Text(
                                text = selectedMetric.unit,
                                color = metricPalette.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                    if (trendDelta != null &&
                        selectedMetric != AnalyticsChartMetric.TEMPERATURE &&
                        selectedMetric != AnalyticsChartMetric.TREND &&
                        selectedMetric != AnalyticsChartMetric.CELLS
                    ) {
                        val trendIcon = when {
                            trendDelta > 0.0005 -> Icons.Rounded.TrendingUp
                            trendDelta < -0.0005 -> Icons.Rounded.TrendingDown
                            else -> Icons.Rounded.TrendingFlat
                        }
                        val trendColor = when {
                            trendDelta > 0.0005 -> emerald
                            trendDelta < -0.0005 -> cyan
                            else -> textMuted
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(trendIcon, contentDescription = null, tint = trendColor, modifier = Modifier.size(12.dp))
                            Text(
                                text = "${if (trendDelta > 0) "+" else ""}${String.format(Locale.US, "%.${selectedMetric.decimals}f", trendDelta)} ${selectedMetric.unit}",
                                color = trendColor,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                }
            }

            // Stale / Error Notices
            if (!historyError.isNullOrBlank()) {
                LightGraphBanner(
                    icon = Icons.Rounded.ErrorOutline,
                    text = historyError,
                    color = if (isDark) Color(0xFFFCA5A5) else danger,
                    bg = if (isDark) danger.copy(alpha = 0.14f) else Color(0xFFFEF2F2),
                    border = if (isDark) danger.copy(alpha = 0.45f) else Color(0xFFFCA5A5)
                )
            } else if (summary.isStaleWindow && filtered.isNotEmpty()) {
                LightGraphBanner(
                    icon = Icons.Rounded.Schedule,
                    text = "Stale history window — newest record is from ${detailTimeFmt.format(Date(summary.newestTimestampMs!!))}.",
                    color = if (isDark) amber else Color(0xFFB45309),
                    bg = if (isDark) amber.copy(alpha = 0.14f) else Color(0xFFFFFBEB),
                    border = if (isDark) amber.copy(alpha = 0.45f) else Color(0xFFFCD34D)
                )
            }

            // 2. Modern Segmented Metric Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(subtleSurface)
                    .border(1.dp, hairline, RoundedCornerShape(13.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyticsChartMetric.entries.forEach { metric ->
                    val active = selectedMetric == metric
                    val isTempUnavailable = metric == AnalyticsChartMetric.TEMPERATURE
                    Surface(
                        onClick = { onSelectMetric(metric) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) cardBg else Color.Transparent,
                        shadowElevation = if (active && !isDark) 2.dp else 0.dp,
                        border = if (active) BorderStroke(1.dp, metricPalette.border) else null,
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = metric.label,
                                color = when {
                                    active -> metricPalette.primary
                                    isTempUnavailable -> textMuted.copy(alpha = 0.7f)
                                    else -> textSecondary
                                },
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                            if (isTempUnavailable) {
                                Text(
                                    text = "N/A",
                                    color = textMuted.copy(alpha = 0.65f),
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 3. Time-Range Selector (1H, 6H, 24H, 7D, 30D) + Optional Zoom Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(subtleSurface)
                        .border(1.dp, hairline, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AnalyticsTimeRange.entries.forEach { range ->
                        val active = selectedRange == range
                        Surface(
                            onClick = { onSelectRange(range) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) {
                                if (isDark) p.accent.copy(alpha = 0.22f) else emerald
                            } else {
                                Color.Transparent
                            },
                            border = if (active && isDark) BorderStroke(1.dp, p.accent.copy(alpha = 0.65f)) else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = range.label,
                                    color = if (active) {
                                        if (isDark) textPrimary else Color.White
                                    } else {
                                        textSecondary
                                    },
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (selectedRange == AnalyticsTimeRange.D30 || selectedRange == AnalyticsTimeRange.D7) {
                Text(
                    text = "Displays stored cloud history (up to 60 recent Firestore records plus in-session live stream).",
                    color = textMuted,
                    fontSize = 9.sp
                )
            }

            // Cell Series Multi-Series Toggle Chips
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
                            shape = RoundedCornerShape(8.dp),
                            color = if (hidden) subtleSurface else color.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (hidden) hairline else color)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (hidden) textMuted.copy(alpha = 0.4f) else color)
                                )
                                Text(
                                    text = "C$cellNum",
                                    color = if (hidden) textMuted else textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                    if (hiddenCells.isNotEmpty()) {
                        TextButton(
                            onClick = { onUpdateHiddenCells(emptySet()) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Show All", fontSize = 10.sp, color = teal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Main Chart Surface / Unavailable / Empty States
            when {
                selectedMetric == AnalyticsChartMetric.TEMPERATURE -> {
                    EmptyOrUnavailableChartBox(
                        recessedBg = plotTopBg,
                        hairline = hairline,
                        icon = Icons.Rounded.DeviceThermostat,
                        iconColor = amber,
                        title = "Temperature History Unavailable",
                        subtitle = "Stored historical samples record SOC, voltage, current, power, spread, and individual cell voltages only. Live probe temperatures appear on Overview and Cells."
                    )
                }

                filtered.size < 2 -> {
                    EmptyOrUnavailableChartBox(
                        recessedBg = plotTopBg,
                        hairline = hairline,
                        icon = Icons.Rounded.Info,
                        iconColor = teal,
                        title = when {
                            isLoadingHistory -> "Loading genuine JK BMS history..."
                            filtered.isEmpty() -> "No genuine BMS history in ${selectedRange.label}"
                            else -> "1 genuine sample received — awaiting next packet"
                        },
                        subtitle = "Charts plot strictly real JK BMS telemetry with zero fabricated or interpolated points."
                    )
                }

                else -> {
                    // 5. Advanced 4-Card Statistics Panel (MIN / AVG / MAX / LATEST)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GraphStatCard(
                            modifier = Modifier.weight(1f),
                            label = "MIN",
                            value = if (stats.validCount > 0) formatNumberOnly(stats.minVal, selectedMetric) else "--",
                            unit = selectedMetric.unit,
                            accent = cyan
                        )
                        GraphStatCard(
                            modifier = Modifier.weight(1f),
                            label = "AVG",
                            value = if (stats.validCount > 0) formatNumberOnly(stats.avgVal, selectedMetric) else "--",
                            unit = selectedMetric.unit,
                            accent = teal
                        )
                        GraphStatCard(
                            modifier = Modifier.weight(1f),
                            label = "MAX",
                            value = if (stats.validCount > 0) formatNumberOnly(stats.maxVal, selectedMetric) else "--",
                            unit = selectedMetric.unit,
                            accent = amber
                        )
                        GraphStatCard(
                            modifier = Modifier.weight(1f),
                            label = "LATEST",
                            value = stats.latestVal?.let { formatNumberOnly(it, selectedMetric) } ?: "--",
                            unit = selectedMetric.unit,
                            accent = metricPalette.primary
                        )
                    }

                    // Compact Zoom / Pan / Reset Toolbar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (gapCount > 0) {
                                Text(
                                    text = "$gapCount gap${if (gapCount == 1) "" else "s"}",
                                    color = amber,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp
                                )
                            }
                            if (selectedMetric == AnalyticsChartMetric.VOLTAGE && stats.validCount >= 2) {
                                val sagV = stats.maxVal - stats.minVal
                                Text(
                                    text = String.format(Locale.US, "Δ %.2f V", sagV),
                                    color = textSecondary,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp
                                )
                            }
                            if (zoomFactor > 1.01f) {
                                Text(
                                    text = "${zoomFactor.roundToInt()}× zoom",
                                    color = teal,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (zoomFactor > 1.01f) {
                                ChartToolIconBtn(
                                    icon = Icons.Rounded.ChevronLeft,
                                    desc = "Pan earlier",
                                    enabled = panOffsetFraction > 0.01f,
                                    onClick = { panOffsetFraction = (panOffsetFraction - 0.25f).coerceAtLeast(0f) }
                                )
                                ChartToolIconBtn(
                                    icon = Icons.Rounded.ChevronRight,
                                    desc = "Pan later",
                                    enabled = panOffsetFraction < 0.99f,
                                    onClick = { panOffsetFraction = (panOffsetFraction + 0.25f).coerceAtMost(1f) }
                                )
                            }
                            ChartToolIconBtn(
                                icon = Icons.Rounded.ZoomOut,
                                desc = "Zoom out",
                                enabled = zoomFactor > 1.01f,
                                onClick = {
                                    zoomFactor = (zoomFactor / 2f).coerceAtLeast(1f)
                                    if (zoomFactor <= 1.01f) panOffsetFraction = 0f
                                }
                            )
                            ChartToolIconBtn(
                                icon = Icons.Rounded.ZoomIn,
                                desc = "Zoom in",
                                enabled = zoomFactor < 4f && filtered.size >= 4,
                                onClick = {
                                    zoomFactor = (zoomFactor * 2f).coerceAtMost(4f)
                                    panOffsetFraction = 1f
                                }
                            )
                            if (zoomFactor > 1.01f || selectedIdx != null) {
                                ChartToolIconBtn(
                                    icon = Icons.Rounded.RestartAlt,
                                    desc = "Reset view",
                                    enabled = true,
                                    onClick = {
                                        zoomFactor = 1f
                                        panOffsetFraction = 0f
                                        selectedIdx = null
                                    }
                                )
                            }
                        }
                    }

                    val minSpan = when (selectedMetric) {
                        AnalyticsChartMetric.SOC -> 2.0
                        AnalyticsChartMetric.CELLS -> 0.02
                        AnalyticsChartMetric.DELTA -> 5.0
                        AnalyticsChartMetric.VOLTAGE -> 0.2
                        else -> 1.0
                    }
                    val rawSpan = max(minSpan, stats.maxVal - stats.minVal)
                    val crossesZero = selectedMetric == AnalyticsChartMetric.CURRENT ||
                        selectedMetric == AnalyticsChartMetric.POWER ||
                        selectedMetric == AnalyticsChartMetric.TREND
                    val dMin = if (crossesZero) min(0.0, stats.minVal - rawSpan * 0.12) else stats.minVal - rawSpan * 0.14
                    val dMax = if (crossesZero) max(0.0, stats.maxVal + rawSpan * 0.12) else stats.maxVal + rawSpan * 0.14
                    val dSpan = max(0.0001, dMax - dMin)

                    val minTs = visibleWindow.first().timestampMs
                    val maxTs = visibleWindow.last().timestampMs
                    val midTs = minTs + (maxTs - minTs) / 2L
                    val tsSpan = max(1L, maxTs - minTs)

                    // Interactive Chart Row (Y-Axis + Canvas + Smart Floating Tooltip)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Crisp 5-tick Y-axis with clean spacing
                        Column(
                            modifier = Modifier
                                .width(44.dp)
                                .height(216.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            listOf(1.0, 0.75, 0.5, 0.25, 0.0).forEach { frac ->
                                Text(
                                    text = EnergyAnalyticsEvaluator.formatAxisLabel(dMin + dSpan * frac, selectedMetric),
                                    color = textMuted,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 8.8.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(216.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(plotTopBg, plotBottomBg)
                                    )
                                )
                                .border(1.dp, hairline, RoundedCornerShape(16.dp))
                        ) {
                            val plotWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                            val padDp = 12.dp

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(visibleWindow) {
                                        detectTapGestures { offset ->
                                            if (size.width <= 0) return@detectTapGestures
                                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            val nextIdx = EnergyAnalyticsEvaluator.findClosestSampleIndex(visibleWindow, ratio)
                                            selectedIdx = if (selectedIdx == nextIdx && !isDragging) null else nextIdx
                                        }
                                    }
                                    .pointerInput(visibleWindow) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { offset ->
                                                isDragging = true
                                                if (size.width > 0) {
                                                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                    selectedIdx = EnergyAnalyticsEvaluator.findClosestSampleIndex(visibleWindow, ratio)
                                                }
                                            },
                                            onDragEnd = {
                                                isDragging = false
                                                selectedIdx = null
                                            },
                                            onDragCancel = {
                                                isDragging = false
                                                selectedIdx = null
                                            },
                                            onHorizontalDrag = { change, _ ->
                                                change.consume()
                                                if (size.width <= 0) return@detectHorizontalDragGestures
                                                val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                selectedIdx = EnergyAnalyticsEvaluator.findClosestSampleIndex(visibleWindow, ratio)
                                            }
                                        )
                                    }
                            ) {
                                val pad = padDp.toPx()
                                val w = (size.width - pad * 2f).coerceAtLeast(1f)
                                val h = (size.height - pad * 2f).coerceAtLeast(1f)
                                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                                // 5 subtle horizontal gridlines
                                for (step in 0..4) {
                                    val y = pad + (step / 4f) * h
                                    drawLine(
                                        color = gridLine,
                                        start = Offset(pad, y),
                                        end = Offset(pad + w, y),
                                        strokeWidth = if (step % 2 == 0) 1.2f else 0.9f,
                                        pathEffect = if (step == 4) null else dash
                                    )
                                }

                                // Subtle vertical shading across communication gaps in the visible window
                                for (i in 1 until visibleWindow.size) {
                                    val prev = visibleWindow[i - 1]
                                    val curr = visibleWindow[i]
                                    if (EnergyAnalyticsEvaluator.hasGapBetween(prev.timestampMs, curr.timestampMs, selectedRange)) {
                                        val x1 = pad + ((prev.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                        val x2 = pad + ((curr.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                        if (x2 > x1) {
                                            drawRect(
                                                color = if (isDark) Color(0x1E64748B) else Color(0x1494A3B8),
                                                topLeft = Offset(x1, pad),
                                                size = Size(x2 - x1, h)
                                            )
                                        }
                                    }
                                }

                                // Subtle dashed average reference line for non-multi-series metrics
                                if (selectedMetric != AnalyticsChartMetric.CELLS &&
                                    selectedMetric != AnalyticsChartMetric.TREND &&
                                    stats.validCount >= 2
                                ) {
                                    val avgY = pad + h - (((stats.avgVal - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                    drawLine(
                                        color = teal.copy(alpha = 0.35f),
                                        start = Offset(pad, avgY),
                                        end = Offset(pad + w, avgY),
                                        strokeWidth = 1.1f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
                                    )
                                }

                                // Zero baseline for Current, Power & Flow
                                val zeroY = pad + h - (((0.0 - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                if (crossesZero) {
                                    drawLine(
                                        color = if (isDark) textMuted.copy(alpha = 0.55f) else Color(0xFF94A3B8),
                                        start = Offset(pad, zeroY),
                                        end = Offset(pad + w, zeroY),
                                        strokeWidth = 1.3f
                                    )
                                }

                                when (selectedMetric) {
                                    AnalyticsChartMetric.TREND -> {
                                        val barW = (w / renderSamples.size.toFloat() * 0.72f).coerceIn(2.5f, 10.dp.toPx())
                                        renderSamples.forEach { s ->
                                            val pw = s.packPowerW
                                            if (!pw.isFinite()) return@forEach
                                            val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                            val y = pad + h - (((pw - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                            val color = when {
                                                s.packCurrentA > EnergyAnalyticsEvaluator.CURRENT_ACTIVE_DEADBAND_A -> emeraldBright
                                                s.packCurrentA < -EnergyAnalyticsEvaluator.CURRENT_ACTIVE_DEADBAND_A -> cyanBright
                                                else -> if (isDark) textMuted.copy(alpha = 0.65f) else Color(0xFF94A3B8)
                                            }
                                            drawLine(
                                                color = color.copy(alpha = 0.9f),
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
                                            renderSamples.forEach { s ->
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
                                                    drawCircle(color = seriesColor, radius = 2.8f, center = seg[0])
                                                }
                                            }
                                            segments.lastOrNull()?.lastOrNull()?.let { endPt ->
                                                drawCircle(color = plotBottomBg, radius = 4.2f, center = endPt)
                                                drawCircle(color = seriesColor, radius = 2.8f, center = endPt)
                                            }
                                        }
                                    }

                                    else -> {
                                        val segments = ArrayList<MutableList<Offset>>()
                                        var currentSeg = mutableListOf<Offset>()
                                        var prevTs: Long? = null
                                        renderSamples.forEach { s ->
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

                                        val baseAnchorY = if (crossesZero) zeroY else pad + h
                                        segments.forEach { seg ->
                                            if (seg.size >= 2) {
                                                val linePath = buildSmoothAnalyticsPath(seg)
                                                val areaPath = Path().apply {
                                                    addPath(linePath)
                                                    lineTo(seg.last().x, baseAnchorY)
                                                    lineTo(seg.first().x, baseAnchorY)
                                                    close()
                                                }
                                                drawPath(
                                                    path = areaPath,
                                                    brush = Brush.verticalGradient(
                                                        colors = listOf(
                                                            metricPalette.primary.copy(alpha = 0.22f),
                                                            metricPalette.primary.copy(alpha = 0.05f),
                                                            Color.Transparent
                                                        ),
                                                        startY = pad,
                                                        endY = pad + h
                                                    )
                                                )
                                                drawPath(
                                                    path = linePath,
                                                    color = metricPalette.primary,
                                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                )
                                            } else if (seg.size == 1) {
                                                drawCircle(color = metricPalette.primary, radius = 3.2f, center = seg[0])
                                            }
                                        }

                                        // Peak (MAX) & Minimum (MIN) markers on actual samples
                                        stats.maxIndex?.let { idx ->
                                            val s = visibleWindow.getOrNull(idx) ?: return@let
                                            val v = EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric) ?: return@let
                                            val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                            val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                            drawCircle(color = plotBottomBg, radius = 5.dp.toPx(), center = Offset(x, y))
                                            drawCircle(color = amber, radius = 3.dp.toPx(), center = Offset(x, y))
                                        }
                                        stats.minIndex?.let { idx ->
                                            if (idx != stats.maxIndex) {
                                                val s = visibleWindow.getOrNull(idx) ?: return@let
                                                val v = EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric) ?: return@let
                                                val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                                val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                                drawCircle(color = plotBottomBg, radius = 5.dp.toPx(), center = Offset(x, y))
                                                drawCircle(color = cyan, radius = 3.dp.toPx(), center = Offset(x, y))
                                            }
                                        }

                                        // Prominent latest-value marker
                                        stats.latestIndex?.let { idx ->
                                            val s = visibleWindow.getOrNull(idx) ?: return@let
                                            val v = EnergyAnalyticsEvaluator.readMetricValue(s, selectedMetric) ?: return@let
                                            val x = pad + ((s.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                            val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                            drawCircle(color = metricPalette.primary.copy(alpha = 0.25f), radius = 8.dp.toPx(), center = Offset(x, y))
                                            drawCircle(color = plotBottomBg, radius = 4.6.dp.toPx(), center = Offset(x, y))
                                            drawCircle(color = metricPalette.primary, radius = 3.dp.toPx(), center = Offset(x, y))
                                        }
                                    }
                                }

                                // Interactive vertical inspection guide & selected marker
                                val sIdx = selectedIdx
                                if (sIdx != null && sIdx in visibleWindow.indices) {
                                    val sample = visibleWindow[sIdx]
                                    val x = pad + ((sample.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * w
                                    drawLine(
                                        color = textPrimary.copy(alpha = 0.55f),
                                        start = Offset(x, pad),
                                        end = Offset(x, pad + h),
                                        strokeWidth = 1.4f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                                    )
                                    if (selectedMetric == AnalyticsChartMetric.CELLS) {
                                        visibleCells.forEach { cn ->
                                            val color = GigaPowerThemes.cellSeriesColors[(cn - 1) % GigaPowerThemes.cellSeriesColors.size]
                                            sample.cellVoltagesV.getOrNull(cn - 1)?.takeIf { it.isFinite() && it > 0.0 }?.let { v ->
                                                val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                                drawCircle(color = plotBottomBg, radius = 4.8.dp.toPx(), center = Offset(x, y))
                                                drawCircle(color = color, radius = 3.dp.toPx(), center = Offset(x, y))
                                            }
                                        }
                                    } else {
                                        EnergyAnalyticsEvaluator.readMetricValue(sample, selectedMetric)?.let { v ->
                                            val y = pad + h - (((v - dMin) / dSpan).toFloat().coerceIn(0f, 1f) * h)
                                            drawCircle(color = metricPalette.primary.copy(alpha = 0.28f), radius = 10.dp.toPx(), center = Offset(x, y))
                                            drawCircle(color = plotBottomBg, radius = 5.5.dp.toPx(), center = Offset(x, y))
                                            drawCircle(color = metricPalette.primary, radius = 3.6.dp.toPx(), center = Offset(x, y))
                                        }
                                    }
                                }
                            }

                            // Smart non-clipping floating tooltip overlay
                            val sIdx = selectedIdx
                            androidx.compose.animation.AnimatedVisibility(
                                visible = sIdx != null && sIdx in visibleWindow.indices,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                val sample = if (sIdx != null && sIdx in visibleWindow.indices) visibleWindow[sIdx] else null
                                if (sample != null) {
                                val padPx = with(LocalDensity.current) { padDp.toPx() }
                                val innerW = (plotWidthPx - padPx * 2f).coerceAtLeast(1f)
                                val sampleX = padPx + ((sample.timestampMs - minTs).toFloat() / tsSpan.toFloat()) * innerW
                                val tooltipW = with(LocalDensity.current) { 156.dp.toPx() }
                                val rawLeft = if (sampleX + 10f + tooltipW > plotWidthPx - 6f) {
                                    sampleX - tooltipW - 10f
                                } else {
                                    sampleX + 10f
                                }
                                val clampedX = rawLeft.coerceIn(6f, (plotWidthPx - tooltipW - 6f).coerceAtLeast(6f))

                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(clampedX.roundToInt(), 10) }
                                        .width(156.dp)
                                        .shadow(4.dp, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isDark) cardBg.copy(alpha = 0.96f) else Color(0xF7FFFFFF))
                                        .border(1.2.dp, metricPalette.border, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 9.dp, vertical = 7.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = detailTimeFmt.format(Date(sample.timestampMs)),
                                                color = textMuted,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (!isDragging) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Dismiss tooltip",
                                                    tint = textMuted,
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clickable { selectedIdx = null }
                                                )
                                            }
                                        }
                                        if (selectedMetric == AnalyticsChartMetric.CELLS) {
                                            val preview = visibleCells.take(4).mapNotNull { cn ->
                                                sample.cellVoltagesV.getOrNull(cn - 1)?.let { "C$cn:${String.format(Locale.US, "%.3f", it)}" }
                                            }.joinToString(" ")
                                            val preview2 = visibleCells.drop(4).take(4).mapNotNull { cn ->
                                                sample.cellVoltagesV.getOrNull(cn - 1)?.let { "C$cn:${String.format(Locale.US, "%.3f", it)}" }
                                            }.joinToString(" ")
                                            if (preview.isNotBlank()) {
                                                Text(preview, color = textPrimary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                            if (preview2.isNotBlank()) {
                                                Text(preview2, color = textPrimary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            val primaryVal = EnergyAnalyticsEvaluator.readMetricValue(sample, selectedMetric)?.let {
                                                "${formatNumberOnly(it, selectedMetric)} ${selectedMetric.unit}"
                                            } ?: "--"
                                            Text(
                                                text = "${selectedMetric.label}: $primaryVal",
                                                color = metricPalette.primary,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "SOC ${String.format(Locale.US, "%.0f%%", sample.socPercent)} · ${String.format(Locale.US, "%.2fV", sample.packVoltageV)} · ${String.format(Locale.US, "%+.1fA", sample.packCurrentA)}",
                                                color = textSecondary,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                fontSize = 8.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }

                    // X-Axis Timestamp Labels (Start / Mid / End)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 50.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(timeFmt.format(Date(minTs)), color = textMuted, style = TextStyle(fontFeatureSettings = "tnum"), fontSize = 9.sp)
                        Text(timeFmt.format(Date(midTs)), color = textMuted.copy(alpha = 0.78f), style = TextStyle(fontFeatureSettings = "tnum"), fontSize = 9.sp)
                        Text(timeFmt.format(Date(maxTs)), color = textMuted, style = TextStyle(fontFeatureSettings = "tnum"), fontSize = 9.sp)
                    }

                    // Compact contextual legend & interaction hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedMetric == AnalyticsChartMetric.TREND) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LegendDot(color = emeraldBright, label = "Charge (+)")
                                LegendDot(color = cyanBright, label = "Discharge (−)")
                                LegendDot(color = if (isDark) textMuted.copy(alpha = 0.75f) else Color(0xFF94A3B8), label = "Idle")
                            }
                        } else if (selectedMetric != AnalyticsChartMetric.CELLS) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LegendDot(color = cyan, label = "Min")
                                LegendDot(color = amber, label = "Max")
                                LegendDot(color = metricPalette.primary, label = "Latest")
                            }
                        } else {
                            Text(
                                text = "Toggle C1–C8 chips above to isolate cells",
                                color = textMuted,
                                fontSize = 9.sp
                            )
                        }
                    }
                    Text(
                        text = "Tap or drag across the chart to inspect real samples · Lines break & shade across gaps",
                        color = textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

private fun computeWindowStats(
    samples: List<TelemetryHistorySample>,
    metric: AnalyticsChartMetric,
    visibleCells: List<Int>
): GraphWindowStats {
    if (samples.isEmpty()) {
        return GraphWindowStats(0.0, 0.0, 0.0, null, null, null, null, null, 0)
    }
    var minVal = Double.POSITIVE_INFINITY
    var maxVal = Double.NEGATIVE_INFINITY
    var sum = 0.0
    var count = 0
    var minIdx: Int? = null
    var maxIdx: Int? = null
    var firstVal: Double? = null
    var latestVal: Double? = null
    var latestIdx: Int? = null

    if (metric == AnalyticsChartMetric.CELLS) {
        samples.forEachIndexed { idx, s ->
            var sampleSum = 0.0
            var sampleCount = 0
            visibleCells.forEach { cn ->
                val v = s.cellVoltagesV.getOrNull(cn - 1)?.takeIf { it.isFinite() && it > 0.0 } ?: return@forEach
                if (v < minVal) { minVal = v; minIdx = idx }
                if (v > maxVal) { maxVal = v; maxIdx = idx }
                sum += v
                count++
                sampleSum += v
                sampleCount++
            }
            if (sampleCount > 0) {
                val sampleAvg = sampleSum / sampleCount.toDouble()
                if (firstVal == null) firstVal = sampleAvg
                latestVal = sampleAvg
                latestIdx = idx
            }
        }
    } else {
        samples.forEachIndexed { idx, s ->
            val v = EnergyAnalyticsEvaluator.readMetricValue(s, metric) ?: return@forEachIndexed
            if (firstVal == null) firstVal = v
            if (v < minVal) { minVal = v; minIdx = idx }
            if (v > maxVal) { maxVal = v; maxIdx = idx }
            sum += v
            count++
            latestVal = v
            latestIdx = idx
        }
    }
    if (count == 0) {
        return GraphWindowStats(0.0, 0.0, 0.0, null, null, null, null, null, 0)
    }
    return GraphWindowStats(
        minVal = minVal,
        maxVal = maxVal,
        avgVal = sum / count.toDouble(),
        latestVal = latestVal,
        firstVal = firstVal,
        minIndex = minIdx,
        maxIndex = maxIdx,
        latestIndex = latestIdx,
        validCount = count
    )
}

/**
 * Min/max bucket decimation strictly for rendering large series smoothly without
 * dropping peaks, valleys, or gap boundaries. Original samples stay untouched for stats & inspection.
 */
private fun decimateForRender(
    samples: List<TelemetryHistorySample>,
    metric: AnalyticsChartMetric,
    maxVertices: Int
): List<TelemetryHistorySample> {
    if (samples.size <= maxVertices || metric == AnalyticsChartMetric.CELLS) return samples
    val bucketCount = (maxVertices / 4).coerceAtLeast(2)
    val step = samples.size.toDouble() / bucketCount.toDouble()
    val result = ArrayList<TelemetryHistorySample>(maxVertices)
    result.add(samples.first())
    for (b in 0 until bucketCount) {
        val start = (b * step).toInt().coerceIn(0, samples.lastIndex)
        val end = (((b + 1) * step).toInt()).coerceIn(start + 1, samples.size)
        val bucket = samples.subList(start, end)
        val firstS = bucket.firstOrNull()
        val lastS = bucket.lastOrNull()
        val minS = bucket.minByOrNull { EnergyAnalyticsEvaluator.readMetricValue(it, metric) ?: Double.POSITIVE_INFINITY }
        val maxS = bucket.maxByOrNull { EnergyAnalyticsEvaluator.readMetricValue(it, metric) ?: Double.NEGATIVE_INFINITY }
        val ordered = listOfNotNull(firstS, minS, maxS, lastS).distinctBy { it.timestampMs }.sortedBy { it.timestampMs }
        ordered.forEach { if (it.timestampMs != result.last().timestampMs) result.add(it) }
    }
    if (result.last().timestampMs != samples.last().timestampMs) {
        result.add(samples.last())
    }
    return result
}

private fun formatNumberOnly(value: Double, metric: AnalyticsChartMetric): String {
    val pattern = "%.${metric.decimals}f"
    val isSignedMetric = metric == AnalyticsChartMetric.CURRENT ||
        metric == AnalyticsChartMetric.POWER ||
        metric == AnalyticsChartMetric.TREND
    val normalized = if (isSignedMetric && abs(value) < 0.0005) 0.0 else value
    val sign = if (isSignedMetric && normalized > 0.0) "+" else ""
    return "$sign${String.format(Locale.US, pattern, normalized)}"
}

@Composable
private fun GraphStatCard(
    modifier: Modifier,
    label: String,
    value: String,
    unit: String,
    accent: Color
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark
    val bg = if (isDark) p.inset else Color(0xFFF6FAFE)
    val borderColor = if (isDark) p.border else Color(0xFFD6E3EF)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = p.textMuted,
            fontWeight = FontWeight.Bold,
            fontSize = 7.8.sp,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = unit,
            color = p.textMuted,
            fontSize = 7.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun ChartToolIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val isDark = p.isDark
    val bg = if (isDark) {
        if (enabled) p.inset else p.canvas
    } else {
        if (enabled) Color(0xFFF1F6FB) else Color(0xFFF8FAFC)
    }
    val borderColor = if (isDark) {
        if (enabled) p.border else p.border.copy(alpha = 0.45f)
    } else {
        if (enabled) Color(0xFFCBDCEB) else Color(0xFFE2E8F0)
    }
    val tintColor = if (enabled) {
        if (isDark) p.accent else Color(0xFF0E7490)
    } else {
        if (isDark) p.textMuted.copy(alpha = 0.45f) else Color(0xFF94A3B8)
    }

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = tintColor,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun LightGraphBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color,
    bg: Color,
    border: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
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
            .height(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(recessedBg)
            .border(1.dp, hairline, RoundedCornerShape(16.dp))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
            Text(
                text = title,
                color = p.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp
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
private fun LegendDot(color: Color, label: String) {
    val p = LocalGigaPowerPalette.current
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
            color = p.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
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
