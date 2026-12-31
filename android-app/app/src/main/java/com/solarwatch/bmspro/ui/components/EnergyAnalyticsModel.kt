package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.GraphMetric
import com.solarwatch.bmspro.ui.theme.GraphRange
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Operating energy-flow state derived strictly from genuine JK BMS telemetry.
 */
enum class EnergyFlowState(val label: String) {
    CHARGING("CHARGING"),
    DISCHARGING("DISCHARGING"),
    IDLE("IDLE"),
    UNAVAILABLE("UNAVAILABLE")
}

/**
 * Time ranges available in the upgraded Analytics & History screens.
 * Maps 1H / 6H / 24H / 7D directly onto existing persisted [GraphRange];
 * 30D filters against loaded genuine samples without changing persistence schema.
 */
enum class AnalyticsTimeRange(
    val label: String,
    val windowMs: Long,
    val persistedRange: GraphRange?
) {
    H1("1H", 60L * 60L * 1000L, GraphRange.H1),
    H6("6H", 6L * 60L * 60L * 1000L, GraphRange.H6),
    H24("24H", 24L * 60L * 60L * 1000L, GraphRange.H24),
    D7("7D", 7L * 24L * 60L * 60L * 1000L, GraphRange.D7),
    D30("30D", 30L * 24L * 60L * 60L * 1000L, null);

    companion object {
        fun fromGraphRange(range: GraphRange): AnalyticsTimeRange = when (range) {
            GraphRange.H1 -> H1
            GraphRange.H6 -> H6
            GraphRange.H24 -> H24
            GraphRange.D7 -> D7
        }
    }
}

/**
 * Chart metrics available in the upgraded History & Analytics screen.
 * TEMPERATURE explicitly indicates unavailability because [TelemetryHistorySample]
 * does not store historical probe temperatures yet.
 */
enum class AnalyticsChartMetric(
    val label: String,
    val unit: String,
    val decimals: Int,
    val persistedMetric: GraphMetric?
) {
    SOC("SOC", "%", 1, GraphMetric.SOC),
    VOLTAGE("Voltage", "V", 2, GraphMetric.VOLTAGE),
    CURRENT("Current", "A", 2, GraphMetric.CURRENT),
    POWER("Power", "W", 0, GraphMetric.POWER),
    TREND("Flow", "W", 0, null),
    CELLS("Cells", "V", 3, GraphMetric.CELLS),
    DELTA("Spread", "mV", 0, GraphMetric.DELTA),
    TEMPERATURE("Temp", "°C", 1, null);

    companion object {
        fun fromGraphMetric(metric: GraphMetric): AnalyticsChartMetric = when (metric) {
            GraphMetric.SOC -> SOC
            GraphMetric.VOLTAGE -> VOLTAGE
            GraphMetric.CURRENT -> CURRENT
            GraphMetric.POWER -> POWER
            GraphMetric.CELLS -> CELLS
            GraphMetric.DELTA -> DELTA
        }
    }
}

enum class CellImbalanceTrend(val label: String) {
    CONVERGING("Converging"),
    STABLE("Stable"),
    WIDENING("Widening"),
    INSUFFICIENT_DATA("Insufficient data")
}

data class EnergyAnalyticsSummary(
    val sampleCount: Int,
    val oldestTimestampMs: Long?,
    val newestTimestampMs: Long?,
    val coverageSpanMs: Long,
    val avgVoltageV: Double?,
    val minVoltageV: Double?,
    val maxVoltageV: Double?,
    val avgCurrentA: Double?,
    val peakChargeCurrentA: Double?,
    val peakDischargeCurrentA: Double?,
    val chargeDurationMs: Long,
    val dischargeDurationMs: Long,
    val idleDurationMs: Long,
    val skippedGapCount: Int,
    val socStartPercent: Double?,
    val socEndPercent: Double?,
    val socDeltaPercent: Double?,
    val avgCellDiffMv: Double?,
    val minCellDiffMv: Double?,
    val maxCellDiffMv: Double?,
    val cellSpreadTrend: CellImbalanceTrend,
    val hasTemperatureHistory: Boolean,
    val temperatureTrendLabel: String,
    val isStaleWindow: Boolean
) {
    val hasValidDurationTotals: Boolean
        get() = (chargeDurationMs + dischargeDurationMs + idleDurationMs) > 0L

    val hasData: Boolean
        get() = sampleCount > 0
}

/**
 * Pure Kotlin evaluator for Live Energy Flow, Cell Comparison, and Historical Energy Analytics.
 *
 * Integrity rules:
 * - Zero fabricated energy sources, zero fake/interpolated telemetry points.
 * - Gaps larger than [MAX_CONTINUOUS_GAP_MS] are excluded from charge/discharge duration totals
 *   and broken cleanly in rendered charts.
 */
object EnergyAnalyticsEvaluator {
    const val CURRENT_ACTIVE_DEADBAND_A = 0.15
    const val MAX_CONTINUOUS_GAP_MS = 10L * 60L * 1000L
    const val STALE_HISTORY_THRESHOLD_MS = 120_000L
    private const val CELL_TREND_THRESHOLD_MV = 4.0

    fun resolveFlowState(
        telemetry: RemoteTelemetryFrame?,
        gatewayOnline: Boolean,
        freshnessState: TelemetryFreshnessState
    ): EnergyFlowState {
        if (telemetry == null) return EnergyFlowState.UNAVAILABLE
        if (!gatewayOnline && freshnessState == TelemetryFreshnessState.DISCONNECTED) {
            return EnergyFlowState.UNAVAILABLE
        }
        val current = telemetry.packCurrentA
        if (!current.isFinite()) return EnergyFlowState.UNAVAILABLE
        return when {
            current > CURRENT_ACTIVE_DEADBAND_A -> EnergyFlowState.CHARGING
            current < -CURRENT_ACTIVE_DEADBAND_A -> EnergyFlowState.DISCHARGING
            else -> EnergyFlowState.IDLE
        }
    }

    fun filterByRange(
        samples: List<TelemetryHistorySample>,
        range: AnalyticsTimeRange,
        nowMs: Long
    ): List<TelemetryHistorySample> {
        if (samples.isEmpty()) return emptyList()
        val cutoff = nowMs - range.windowMs
        return samples
            .filter { it.timestampMs > 0L && it.timestampMs in cutoff..(nowMs + 30_000L) }
            .sortedBy { it.timestampMs }
    }

    fun hasGapBetween(
        prevTsMs: Long,
        nextTsMs: Long,
        range: AnalyticsTimeRange
    ): Boolean {
        val dt = nextTsMs - prevTsMs
        if (dt <= 0L) return false
        val thresholdMs = when (range) {
            AnalyticsTimeRange.H1 -> 3L * 60L * 1000L
            AnalyticsTimeRange.H6 -> 10L * 60L * 1000L
            AnalyticsTimeRange.H24 -> 30L * 60L * 1000L
            AnalyticsTimeRange.D7 -> 3L * 60L * 60L * 1000L
            AnalyticsTimeRange.D30 -> 12L * 60L * 60L * 1000L
        }
        return dt > thresholdMs
    }

    fun findClosestSampleIndex(
        samples: List<TelemetryHistorySample>,
        ratio: Float
    ): Int? {
        if (samples.isEmpty()) return null
        if (samples.size == 1) return 0
        val minTs = samples.first().timestampMs
        val maxTs = samples.last().timestampMs
        val span = (maxTs - minTs).coerceAtLeast(1L)
        val targetTs = minTs + (span * ratio.coerceIn(0f, 1f)).toLong()
        var bestIdx = 0
        var bestDist = Long.MAX_VALUE
        for (i in samples.indices) {
            val d = abs(samples[i].timestampMs - targetTs)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun readMetricValue(sample: TelemetryHistorySample, metric: AnalyticsChartMetric): Double? = when (metric) {
        AnalyticsChartMetric.SOC -> sample.socPercent.takeIf { it.isFinite() }
        AnalyticsChartMetric.VOLTAGE -> sample.packVoltageV.takeIf { it.isFinite() }
        AnalyticsChartMetric.CURRENT -> sample.packCurrentA.takeIf { it.isFinite() }
        AnalyticsChartMetric.POWER -> sample.packPowerW.takeIf { it.isFinite() }
        AnalyticsChartMetric.TREND -> sample.packPowerW.takeIf { it.isFinite() }
        AnalyticsChartMetric.DELTA -> sample.cellDiffMv.takeIf { it.isFinite() && it >= 0.0 }
        AnalyticsChartMetric.CELLS -> sample.cellVoltagesV
            .filter { it.isFinite() && it > 0.0 }
            .takeIf { it.isNotEmpty() }
            ?.average()
        AnalyticsChartMetric.TEMPERATURE -> null
    }

    fun computeSummary(
        filteredSamples: List<TelemetryHistorySample>,
        nowMs: Long,
        hasTemperatureHistory: Boolean = false
    ): EnergyAnalyticsSummary {
        if (filteredSamples.isEmpty()) {
            return EnergyAnalyticsSummary(
                sampleCount = 0,
                oldestTimestampMs = null,
                newestTimestampMs = null,
                coverageSpanMs = 0L,
                avgVoltageV = null,
                minVoltageV = null,
                maxVoltageV = null,
                avgCurrentA = null,
                peakChargeCurrentA = null,
                peakDischargeCurrentA = null,
                chargeDurationMs = 0L,
                dischargeDurationMs = 0L,
                idleDurationMs = 0L,
                skippedGapCount = 0,
                socStartPercent = null,
                socEndPercent = null,
                socDeltaPercent = null,
                avgCellDiffMv = null,
                minCellDiffMv = null,
                maxCellDiffMv = null,
                cellSpreadTrend = CellImbalanceTrend.INSUFFICIENT_DATA,
                hasTemperatureHistory = hasTemperatureHistory,
                temperatureTrendLabel = if (hasTemperatureHistory) "Available" else "Unavailable (not stored in history)",
                isStaleWindow = false
            )
        }

        val sorted = filteredSamples.sortedBy { it.timestampMs }
        val oldest = sorted.first().timestampMs
        val newest = sorted.last().timestampMs
        val span = (newest - oldest).coerceAtLeast(0L)

        val voltages = sorted.mapNotNull { it.packVoltageV.takeIf { v -> v.isFinite() && v > 0.0 } }
        val currents = sorted.mapNotNull { it.packCurrentA.takeIf { c -> c.isFinite() } }
        val socs = sorted.mapNotNull { it.socPercent.takeIf { s -> s.isFinite() && s in 0.0..100.0 } }
        val diffs = sorted.mapNotNull { it.cellDiffMv.takeIf { d -> d.isFinite() && d >= 0.0 } }

        val peakCharge = currents.filter { it > CURRENT_ACTIVE_DEADBAND_A }.maxOrNull()
        val peakDischarge = currents.filter { it < -CURRENT_ACTIVE_DEADBAND_A }.minOrNull()?.let { abs(it) }

        var chargeMs = 0L
        var dischargeMs = 0L
        var idleMs = 0L
        var skippedGaps = 0

        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            val dt = b.timestampMs - a.timestampMs
            if (dt <= 0L) continue
            if (dt > MAX_CONTINUOUS_GAP_MS) {
                skippedGaps++
                continue
            }
            val iVal = a.packCurrentA
            when {
                !iVal.isFinite() -> skippedGaps++
                iVal > CURRENT_ACTIVE_DEADBAND_A -> chargeMs += dt
                iVal < -CURRENT_ACTIVE_DEADBAND_A -> dischargeMs += dt
                else -> idleMs += dt
            }
        }

        val spreadTrend = computeCellTrend(diffs)
        val socStart = socs.firstOrNull()
        val socEnd = socs.lastOrNull()
        val socDelta = if (socs.size >= 2 && socStart != null && socEnd != null) {
            socEnd - socStart
        } else {
            null
        }

        val isStale = (nowMs - newest).coerceAtLeast(0L) > STALE_HISTORY_THRESHOLD_MS

        return EnergyAnalyticsSummary(
            sampleCount = sorted.size,
            oldestTimestampMs = oldest,
            newestTimestampMs = newest,
            coverageSpanMs = span,
            avgVoltageV = voltages.takeIf { it.isNotEmpty() }?.average(),
            minVoltageV = voltages.minOrNull(),
            maxVoltageV = voltages.maxOrNull(),
            avgCurrentA = currents.takeIf { it.isNotEmpty() }?.average(),
            peakChargeCurrentA = peakCharge,
            peakDischargeCurrentA = peakDischarge,
            chargeDurationMs = chargeMs,
            dischargeDurationMs = dischargeMs,
            idleDurationMs = idleMs,
            skippedGapCount = skippedGaps,
            socStartPercent = socStart,
            socEndPercent = socEnd,
            socDeltaPercent = socDelta,
            avgCellDiffMv = diffs.takeIf { it.isNotEmpty() }?.average(),
            minCellDiffMv = diffs.minOrNull(),
            maxCellDiffMv = diffs.maxOrNull(),
            cellSpreadTrend = spreadTrend,
            hasTemperatureHistory = hasTemperatureHistory,
            temperatureTrendLabel = if (hasTemperatureHistory) "Available" else "Unavailable (not stored in history)",
            isStaleWindow = isStale
        )
    }

    private fun computeCellTrend(diffs: List<Double>): CellImbalanceTrend {
        if (diffs.size < 4) return CellImbalanceTrend.INSUFFICIENT_DATA
        val half = diffs.size / 2
        val earlyAvg = diffs.take(half).average()
        val lateAvg = diffs.takeLast(half).average()
        val delta = lateAvg - earlyAvg
        return when {
            delta >= CELL_TREND_THRESHOLD_MV -> CellImbalanceTrend.WIDENING
            delta <= -CELL_TREND_THRESHOLD_MV -> CellImbalanceTrend.CONVERGING
            else -> CellImbalanceTrend.STABLE
        }
    }

    fun computeCellMarkerPosition(
        voltageV: Double,
        minV: Double,
        maxV: Double
    ): Float {
        val span = maxV - minV
        if (span <= 0.0005) return 0.5f
        return ((voltageV - minV) / span).toFloat().coerceIn(0f, 1f)
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "--"
        val totalSec = ms / 1000L
        val days = totalSec / 86_400L
        val hours = (totalSec % 86_400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${mins}m"
            mins > 0L -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    fun formatMetricValue(value: Double, metric: AnalyticsChartMetric): String {
        val pattern = "%.${metric.decimals}f"
        val sign = if (metric == AnalyticsChartMetric.CURRENT && value > 0.0) "+" else ""
        val display = if (metric == AnalyticsChartMetric.POWER) abs(value) else value
        return "$sign${String.format(Locale.US, pattern, display)} ${metric.unit}"
    }

    fun formatSignedDelta(delta: Double?, unit: String, decimals: Int = 1): String {
        if (delta == null || !delta.isFinite()) return "--"
        val pattern = "%.${decimals}f"
        val rounded = String.format(Locale.US, pattern, delta)
        val sign = if (delta > 0.0) "+" else ""
        return "$sign$rounded$unit"
    }

    fun formatAxisLabel(value: Double, metric: AnalyticsChartMetric): String = when (metric) {
        AnalyticsChartMetric.CELLS -> String.format(Locale.US, "%.3f", value)
        AnalyticsChartMetric.VOLTAGE, AnalyticsChartMetric.CURRENT -> String.format(Locale.US, "%.1f", value)
        AnalyticsChartMetric.TEMPERATURE -> String.format(Locale.US, "%.0f°", value)
        else -> String.format(Locale.US, "%.0f", value)
    }

    fun formatCoverageWindow(oldestMs: Long?, newestMs: Long?): String {
        if (oldestMs == null || newestMs == null) return "No stored points"
        val span = max(0L, newestMs - oldestMs)
        return if (span < 60_000L) {
            "${max(1L, span / 1000L)}s span"
        } else {
            "${formatDuration(span)} span"
        }
    }

    fun safeCellFillFraction(
        voltageV: Double?,
        minV: Double?,
        maxV: Double?,
        uvpV: Double?,
        ovpV: Double?
    ): Float {
        if (voltageV == null || !voltageV.isFinite() || voltageV <= 0.0) return 0f
        val scaleMin = if (uvpV != null && ovpV != null && ovpV > uvpV) uvpV else min(minV ?: 2.8, voltageV) - 0.05
        val scaleMax = if (uvpV != null && ovpV != null && ovpV > uvpV) ovpV else max(maxV ?: 3.6, voltageV) + 0.05
        val span = (scaleMax - scaleMin).coerceAtLeast(0.05)
        return ((voltageV - scaleMin) / span).toFloat().coerceIn(0.08f, 1.0f)
    }

    fun roundMv(value: Double?): String = value?.takeIf { it.isFinite() }?.let { "${it.roundToInt()} mV" } ?: "--"
}
