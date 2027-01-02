package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.protocol.Jk02Protocol
import com.solarwatch.bmspro.sync.RemoteActiveConfig
import com.solarwatch.bmspro.sync.RemoteGatewayHealth
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Kotlin battery intelligence engine for Sections A (Battery Overview),
 * B (Energy Analytics), and E (SOC & Capacity Intelligence).
 *
 * Strict integrity guarantees:
 * - Zero Android/Firebase dependencies (100% host JUnit-testable).
 * - Zero fabricated telemetry, demo fallbacks, random values, or invented SOH/cycles.
 * - Reuses existing sign convention: +I = CHARGING, -I = DISCHARGING, |I| <= 0.15 A = IDLE.
 * - Uses timestamp-weighted trapezoidal integration and excludes duplicate timestamps & long gaps.
 * - Separates charge-time formulas strictly from discharge-runtime formulas.
 * - Preserves nominal vs live voltage clarity and labels all estimates explicitly.
 */

enum class RuntimePredictionStatus(val label: String) {
    READY("ESTIMATE"),
    CHARGING("CHARGING"),
    IDLE("NOT DISCHARGING"),
    STALE("UNAVAILABLE"),
    BELOW_RESERVE("AT RESERVE"),
    MISSING_DATA("UNAVAILABLE")
}

data class RuntimeScenario(
    val id: String,
    val label: String,
    val subtitle: String,
    val tag: String,
    val loadPowerW: Double?,
    val runtimeToDepletionHours: Double?,
    val runtimeToReserveHours: Double?,
    val unavailableReason: String?
)

data class BatteryRuntimePrediction(
    val status: RuntimePredictionStatus,
    val headlineText: String,
    val explanationText: String,
    val estimatedDepletionRuntimeHours: Double?,
    val estimatedLowSocRuntimeHours: Double?,
    val estimatedDepletionEpochMs: Long?,
    val estimatedLowSocEpochMs: Long?,
    val remainingEnergyWh: Double?,
    val usableRemainingEnergyWh: Double?,
    val liveVoltageEnergyWh: Double?,
    val nominalPackVoltageV: Double?,
    val remainingCapacityAh: Double?,
    val reserveCapacityAh: Double?,
    val reserveSocPercent: Double,
    val currentDischargePowerW: Double?,
    val averageDischargePowerW: Double?,
    val averagePowerSampleCount: Int,
    val liveVoltageV: Double?,
    val liveDischargeCurrentA: Double?,
    val scenarios: List<RuntimeScenario>,
    val basisNote: String
)

data class BatteryOverviewIntelligence(
    val socPercent: Double?,
    val packVoltageV: Double?,
    val packCurrentA: Double?,
    val packPowerW: Double?,
    val instantaneousPowerW: Double?,
    val remainingCapacityAh: Double?,
    val remainingCapacityBasis: String,
    val configuredCapacityAh: Double?,
    val nominalPackVoltageV: Double?,
    val estimatedRemainingEnergyWh: Double?,
    val temperatureC: Double?,
    val mosfetTempC: Double?,
    val cRate: Double?,
    val operatingState: EnergyFlowState,
    val isLive: Boolean,
    val isStale: Boolean,
    val freshnessLabel: String,
    val runtimePrediction: BatteryRuntimePrediction
)

// -------------------- Section B: Energy Analytics --------------------

data class EnergyTimeSeriesPoint(
    val timestampMs: Long,
    val signedPowerW: Double,
    val voltageV: Double,
    val signedCurrentA: Double,
    val breakBefore: Boolean
)

data class DailyEnergyBucket(
    val dayStartMs: Long,
    val dayLabel: String,
    val dischargeWh: Double,
    val chargeWh: Double
)

data class EnergyRangeAnalytics(
    val range: AnalyticsTimeRange,
    val points: List<EnergyTimeSeriesPoint>,
    val totalConsumedWh: Double,
    val totalChargedWh: Double,
    val consumedTodayWh: Double,
    val chargedTodayWh: Double,
    val avgDischargePowerW: Double?,
    val peakDischargePowerW: Double?,
    val lowestVoltageV: Double?,
    val highestVoltageV: Double?,
    val avgVoltageV: Double?,
    val peakChargeCurrentA: Double?,
    val peakDischargeCurrentA: Double?,
    val dailyBuckets: List<DailyEnergyBucket>,
    val integratedIntervals: Int,
    val duplicateExcludedCount: Int,
    val hasHistory: Boolean,
    val hasSufficient30dHistory: Boolean,
    val emptyStateMessage: String?
)

// -------------------- Section E: SOC & Capacity Intelligence --------------------

data class SocHistoryPoint(
    val timestampMs: Long,
    val socPercent: Double,
    val breakBefore: Boolean
)

data class SocThresholdProjection(
    val label: String,
    val targetSocPercent: Double,
    val isConfiguredReserve: Boolean,
    val estimatedHours: Double?,
    val estimatedEpochMs: Long?,
    val isApplicable: Boolean,
    val statusNote: String
)

data class ChargeDischargeAnalysis(
    val socIncreaseDuringChargePct: Double?,
    val socDecreaseDuringDischargePct: Double?,
    val chargingDurationMs: Long,
    val dischargingDurationMs: Long,
    val idleDurationMs: Long,
    val avgChargingCurrentA: Double?,
    val avgDischargeCurrentA: Double?,
    val avgChargingPowerW: Double?,
    val estimatedTimeToFullChargeHours: Double?,
    val chargeTimeNote: String
)

data class CapacityHealthIntelligence(
    val physicalCycleCount: Long?,
    val totalCycleCapacityAh: Double?,
    val configuredCapacityAh: Double?,
    val reportedSohPercent: Double?,
    val impliedCapacityAh: Double?,
    val impliedCapacityReliable: Boolean,
    val impliedCapacityNote: String,
    val availableCapacityTrendNote: String
)

data class SocCapacityIntelligence(
    val currentSocPercent: Double?,
    val socHistory: List<SocHistoryPoint>,
    val socChangePercent: Double?,
    val highestSocPercent: Double?,
    val lowestSocPercent: Double?,
    val averageSocPercent: Double?,
    val lowSocThresholdPercent: Double,
    val isDefaultReserveThreshold: Boolean,
    val timeToLowSocHours: Double?,
    val configuredCapacityAh: Double?,
    val remainingCapacityAh: Double?,
    val remainingCapacityBasis: String,
    val usedCapacityAh: Double?,
    val availableEnergyWh: Double?,
    val usableRemainingEnergyWh: Double?,
    val reserveCapacityAh: Double?,
    val reserveEnergyWh: Double?,
    val nominalPackVoltageV: Double?,
    val projections: List<SocThresholdProjection>,
    val chargeDischarge: ChargeDischargeAnalysis,
    val health: CapacityHealthIntelligence,
    val hasHistory: Boolean
)

data class BatteryIntelligenceSnapshot(
    val overview: BatteryOverviewIntelligence,
    val energyByRange: Map<AnalyticsTimeRange, EnergyRangeAnalytics>,
    val socCapacity: SocCapacityIntelligence,
    val duplicateRecordCount: Int,
    val uniqueSampleCount: Int
)

object BatteryIntelligenceEngine {
    const val CURRENT_IDLE_DEADBAND_A = 0.15
    const val MIN_ACTIVE_POWER_W = 1.0
    const val DEFAULT_RESERVE_SOC_PERCENT = 20.0
    const val HIGHER_LOAD_MULTIPLIER = 1.5
    const val MAX_SESSION_GAP_MS = 10L * 60L * 1000L
    const val RECENT_LOAD_WINDOW_MS = 60L * 60L * 1000L
    const val MIN_30D_SPAN_MS = 7L * 24L * 60L * 60L * 1000L
    const val MAX_DISPLAY_HOURS = 240.0
    private const val MS_PER_HOUR = 3_600_000.0
    private const val DEFAULT_CELL_COUNT = 8

    fun analyze(
        telemetry: RemoteTelemetryFrame?,
        rawHistory: List<TelemetryHistorySample>,
        activeConfig: RemoteActiveConfig?,
        gatewayHealth: RemoteGatewayHealth,
        freshnessState: TelemetryFreshnessState,
        freshnessLabel: String,
        lowSocThresholdPercent: Int? = null,
        existingSocCapacityReport: SocCapacityReport? = null,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): BatteryIntelligenceSnapshot {
        val clean = deduplicateAndSort(rawHistory)
        val uniqueSamples = clean.first
        val duplicateCount = clean.second

        val configuredCapacityAh = resolveConfiguredCapacityAh(activeConfig, telemetry)
        val cellCount = resolveCellCount(activeConfig, telemetry)
        val nominalCellV = resolveNominalCellVoltage(activeConfig?.chemistry)
        val nominalPackVoltageV = cellCount * nominalCellV

        val isDefaultReserve = lowSocThresholdPercent == null || lowSocThresholdPercent !in 1..95
        val reserveSoc = (lowSocThresholdPercent?.takeIf { it in 1..95 }?.toDouble())
            ?: DEFAULT_RESERVE_SOC_PERCENT

        val operatingState = EnergyAnalyticsEvaluator.resolveFlowState(
            telemetry = telemetry,
            gatewayOnline = gatewayHealth.isOnline,
            freshnessState = freshnessState
        )

        val soc = telemetry?.socPercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
        val liveV = telemetry?.packVoltageV?.takeIf { it.isFinite() && it > 0.0 }
        val liveI = telemetry?.packCurrentA?.takeIf { it.isFinite() }
        val reportedP = telemetry?.packPowerW?.takeIf { it.isFinite() }

        // Instantaneous power uses measured V * I when both exist; falls back to BMS power field.
        val instantaneousSignedPowerW = when {
            liveV != null && liveI != null -> liveV * liveI
            reportedP != null -> reportedP
            else -> null
        }

        val (remAh, remBasis) = resolveRemainingCapacityAh(telemetry, soc, configuredCapacityAh)

        // Energy analytics across all 5 selectable time ranges (computed once per memoized snapshot)
        val energyByRange = AnalyticsTimeRange.entries.associateWith { range ->
            buildEnergyRangeAnalytics(
                range = range,
                allUnique = uniqueSamples,
                duplicateCount = duplicateCount,
                nowMs = nowMs,
                timeZone = timeZone
            )
        }

        // Rolling recent average discharge power (time-weighted over active discharge intervals)
        val recentAvgInfo = computeRecentAverageDischargePower(uniqueSamples, nowMs)

        // Section A: runtime prediction (highest priority)
        val runtimePrediction = buildRuntimePrediction(
            operatingState = operatingState,
            freshnessState = freshnessState,
            gatewayOnline = gatewayHealth.isOnline,
            liveVoltageV = liveV,
            liveCurrentA = liveI,
            instantaneousSignedPowerW = instantaneousSignedPowerW,
            remainingCapacityAh = remAh,
            configuredCapacityAh = configuredCapacityAh,
            socPercent = soc,
            nominalPackVoltageV = nominalPackVoltageV,
            reserveSocPercent = reserveSoc,
            isDefaultReserve = isDefaultReserve,
            recentAvgDischargeW = recentAvgInfo.first,
            recentAvgSampleCount = recentAvgInfo.second,
            historicalPeakDischargeW = energyByRange[AnalyticsTimeRange.H24]?.peakDischargePowerW
                ?: energyByRange[AnalyticsTimeRange.D7]?.peakDischargePowerW,
            nowMs = nowMs
        )

        val tempC = telemetry?.batteryTemp1C?.takeIf { it.isFinite() }
            ?: telemetry?.batteryTemp2C?.takeIf { it.isFinite() }
        val mosTempC = telemetry?.mosfetTempC?.takeIf { it.isFinite() }
        val cRate = if (liveI != null && configuredCapacityAh != null && configuredCapacityAh > 0.0) {
            abs(liveI) / configuredCapacityAh
        } else null

        val overview = BatteryOverviewIntelligence(
            socPercent = soc,
            packVoltageV = liveV,
            packCurrentA = liveI,
            packPowerW = reportedP ?: instantaneousSignedPowerW,
            instantaneousPowerW = instantaneousSignedPowerW,
            remainingCapacityAh = remAh,
            remainingCapacityBasis = remBasis,
            configuredCapacityAh = configuredCapacityAh,
            nominalPackVoltageV = nominalPackVoltageV,
            estimatedRemainingEnergyWh = remAh?.let { it * nominalPackVoltageV },
            temperatureC = tempC,
            mosfetTempC = mosTempC,
            cRate = cRate,
            operatingState = operatingState,
            isLive = freshnessState == TelemetryFreshnessState.LIVE_DATA && gatewayHealth.isOnline,
            isStale = freshnessState == TelemetryFreshnessState.STALE,
            freshnessLabel = freshnessLabel,
            runtimePrediction = runtimePrediction
        )

        // Section E: SOC & Capacity Intelligence
        val socCapacity = buildSocCapacityIntelligence(
            telemetry = telemetry,
            uniqueSamples = uniqueSamples,
            currentSoc = soc,
            remainingCapacityAh = remAh,
            remainingBasis = remBasis,
            configuredCapacityAh = configuredCapacityAh,
            nominalPackVoltageV = nominalPackVoltageV,
            reserveSocPercent = reserveSoc,
            isDefaultReserve = isDefaultReserve,
            operatingState = operatingState,
            freshnessState = freshnessState,
            gatewayOnline = gatewayHealth.isOnline,
            avgDischargePowerW = runtimePrediction.averageDischargePowerW
                ?: runtimePrediction.currentDischargePowerW,
            existingReport = existingSocCapacityReport,
            nowMs = nowMs
        )

        return BatteryIntelligenceSnapshot(
            overview = overview,
            energyByRange = energyByRange,
            socCapacity = socCapacity,
            duplicateRecordCount = duplicateCount,
            uniqueSampleCount = uniqueSamples.size
        )
    }

    internal fun deduplicateAndSort(
        rawHistory: List<TelemetryHistorySample>
    ): Pair<List<TelemetryHistorySample>, Int> {
        if (rawHistory.isEmpty()) return emptyList<TelemetryHistorySample>() to 0
        var dups = 0
        val seen = HashSet<Long>(rawHistory.size)
        val out = ArrayList<TelemetryHistorySample>(rawHistory.size)
        for (s in rawHistory) {
            if (s.timestampMs <= 0L) {
                dups++
                continue
            }
            if (!seen.add(s.timestampMs)) {
                dups++
                continue
            }
            out.add(s)
        }
        out.sortBy { it.timestampMs }
        return out to dups
    }

    internal fun resolveNominalCellVoltage(chemistry: String?): Double {
        return when (chemistry?.trim()?.uppercase(Locale.US)) {
            "NCM", "NMC", "LI-ION", "LIION" -> 3.7
            "LTO" -> 2.4
            else -> 3.2 // LiFePO4 default
        }
    }

    private fun resolveCellCount(config: RemoteActiveConfig?, telemetry: RemoteTelemetryFrame?): Int {
        val cfgCount = config?.cellCount?.takeIf { it in 1..32 }
        val telCount = telemetry?.cellVoltagesV?.count { it.isFinite() && it > 0.0 }?.takeIf { it in 1..32 }
        return cfgCount ?: telCount ?: DEFAULT_CELL_COUNT
    }

    private fun resolveConfiguredCapacityAh(
        config: RemoteActiveConfig?,
        telemetry: RemoteTelemetryFrame?
    ): Double? {
        val paramCap = config?.parameters?.get("battery_capacity")?.trim()?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0.0 }
        return config?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
            ?: paramCap
            ?: telemetry?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
    }

    internal fun resolveRemainingCapacityAh(
        telemetry: RemoteTelemetryFrame?,
        socPercent: Double?,
        configuredCapacityAh: Double?
    ): Pair<Double?, String> {
        val reported = telemetry?.remainingCapacityAh?.takeIf { it.isFinite() && it >= 0.0 }
        if (reported != null) {
            return reported to "BMS reported"
        }
        if (socPercent != null && configuredCapacityAh != null && configuredCapacityAh > 0.0) {
            return (configuredCapacityAh * (socPercent / 100.0)) to "SOC × config Ah (EST)"
        }
        return null to "Unavailable"
    }

    /**
     * Elapsed-time-weighted rolling average discharge power over recent active discharge intervals.
     * Prevents momentary spikes from wildly skewing runtime estimates.
     */
    internal fun computeRecentAverageDischargePower(
        uniqueSamples: List<TelemetryHistorySample>,
        nowMs: Long,
        windowMs: Long = RECENT_LOAD_WINDOW_MS
    ): Pair<Double?, Int> {
        if (uniqueSamples.size < 2) return null to 0
        val cutoff = nowMs - windowMs
        val windowed = uniqueSamples.filter { it.timestampMs >= cutoff && it.timestampMs <= nowMs + 60_000L }
        val source = if (windowed.size >= 2) windowed else uniqueSamples.takeLast(40)

        var weightedSum = 0.0
        var totalDtMs = 0L
        var intervalCount = 0

        for (i in 0 until source.size - 1) {
            val a = source[i]
            val b = source[i + 1]
            val dtMs = b.timestampMs - a.timestampMs
            if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
            if (!a.packCurrentA.isFinite() || !b.packCurrentA.isFinite()) continue
            val meanI = (a.packCurrentA + b.packCurrentA) / 2.0
            if (meanI >= -CURRENT_IDLE_DEADBAND_A) continue

            val p1 = sampleSignedPowerW(a) ?: continue
            val p2 = sampleSignedPowerW(b) ?: continue
            val avgAbsW = (abs(p1) + abs(p2)) / 2.0
            if (avgAbsW < MIN_ACTIVE_POWER_W) continue

            weightedSum += avgAbsW * dtMs.toDouble()
            totalDtMs += dtMs
            intervalCount++
        }

        if (totalDtMs <= 0L || intervalCount == 0) return null to 0
        return (weightedSum / totalDtMs.toDouble()) to intervalCount
    }

    private fun sampleSignedPowerW(s: TelemetryHistorySample): Double? {
        return when {
            s.packVoltageV.isFinite() && s.packVoltageV > 0.0 && s.packCurrentA.isFinite() ->
                s.packVoltageV * s.packCurrentA
            s.packPowerW.isFinite() -> s.packPowerW
            else -> null
        }
    }

    internal fun buildRuntimePrediction(
        operatingState: EnergyFlowState,
        freshnessState: TelemetryFreshnessState,
        gatewayOnline: Boolean,
        liveVoltageV: Double?,
        liveCurrentA: Double?,
        instantaneousSignedPowerW: Double?,
        remainingCapacityAh: Double?,
        configuredCapacityAh: Double?,
        socPercent: Double?,
        nominalPackVoltageV: Double,
        reserveSocPercent: Double,
        isDefaultReserve: Boolean,
        recentAvgDischargeW: Double?,
        recentAvgSampleCount: Int,
        historicalPeakDischargeW: Double?,
        nowMs: Long
    ): BatteryRuntimePrediction {
        val remEnergyWh = remainingCapacityAh?.let { (it * nominalPackVoltageV).coerceAtLeast(0.0) }
        val liveEnergyWh = if (remainingCapacityAh != null && liveVoltageV != null) {
            (remainingCapacityAh * liveVoltageV).coerceAtLeast(0.0)
        } else null
        val reserveAh = configuredCapacityAh?.let { it * (reserveSocPercent / 100.0) }
        val usableAh = if (remainingCapacityAh != null && reserveAh != null) {
            (remainingCapacityAh - reserveAh).coerceAtLeast(0.0)
        } else remainingCapacityAh
        val usableEnergyWh = usableAh?.let { (it * nominalPackVoltageV).coerceAtLeast(0.0) }

        val currentDischargeW = if (operatingState == EnergyFlowState.DISCHARGING &&
            instantaneousSignedPowerW != null && abs(instantaneousSignedPowerW) >= MIN_ACTIVE_POWER_W
        ) abs(instantaneousSignedPowerW) else null
        val liveDischargeI = if (operatingState == EnergyFlowState.DISCHARGING && liveCurrentA != null) {
            abs(liveCurrentA)
        } else null

        val safeReservePct = (reserveSocPercent.takeIf { it.isFinite() } ?: 20.0).roundToInt()
        val reserveLabel = if (isDefaultReserve) {
            "${safeReservePct}% default reserve"
        } else {
            "${safeReservePct}% configured low-SOC"
        }
        val basisNote = String.format(
            Locale.US,
            "Remaining Wh = %.1fV nominal × remaining Ah; instantaneous P = V × I. Estimate only — LiFePO4 usable capacity varies with load, temperature, age & reserve.",
            nominalPackVoltageV
        )

        // Check staleness / disconnection first
        if (freshnessState == TelemetryFreshnessState.STALE ||
            (freshnessState == TelemetryFreshnessState.DISCONNECTED && !gatewayOnline)
        ) {
            val msg = if (freshnessState == TelemetryFreshnessState.STALE) {
                "Telemetry is stale — waiting for fresh JK BMS packet before calculating runtime."
            } else {
                "Gateway or JK BMS is disconnected — runtime prediction unavailable."
            }
            return BatteryRuntimePrediction(
                status = RuntimePredictionStatus.STALE,
                headlineText = "Prediction unavailable",
                explanationText = msg,
                estimatedDepletionRuntimeHours = null,
                estimatedLowSocRuntimeHours = null,
                estimatedDepletionEpochMs = null,
                estimatedLowSocEpochMs = null,
                remainingEnergyWh = remEnergyWh,
                usableRemainingEnergyWh = usableEnergyWh,
                liveVoltageEnergyWh = liveEnergyWh,
                nominalPackVoltageV = nominalPackVoltageV,
                remainingCapacityAh = remainingCapacityAh,
                reserveCapacityAh = reserveAh,
                reserveSocPercent = reserveSocPercent,
                currentDischargePowerW = null,
                averageDischargePowerW = recentAvgDischargeW,
                averagePowerSampleCount = recentAvgSampleCount,
                liveVoltageV = liveVoltageV,
                liveDischargeCurrentA = null,
                scenarios = emptyScenarios("Prediction unavailable (stale telemetry)"),
                basisNote = basisNote
            )
        }

        // Check charging state (NEVER run discharge runtime while charging!)
        if (operatingState == EnergyFlowState.CHARGING) {
            return BatteryRuntimePrediction(
                status = RuntimePredictionStatus.CHARGING,
                headlineText = "Battery charging",
                explanationText = "Discharge runtime is paused while current is entering the battery. See Section E for estimated time to full charge.",
                estimatedDepletionRuntimeHours = null,
                estimatedLowSocRuntimeHours = null,
                estimatedDepletionEpochMs = null,
                estimatedLowSocEpochMs = null,
                remainingEnergyWh = remEnergyWh,
                usableRemainingEnergyWh = usableEnergyWh,
                liveVoltageEnergyWh = liveEnergyWh,
                nominalPackVoltageV = nominalPackVoltageV,
                remainingCapacityAh = remainingCapacityAh,
                reserveCapacityAh = reserveAh,
                reserveSocPercent = reserveSocPercent,
                currentDischargePowerW = null,
                averageDischargePowerW = recentAvgDischargeW,
                averagePowerSampleCount = recentAvgSampleCount,
                liveVoltageV = liveVoltageV,
                liveDischargeCurrentA = null,
                scenarios = emptyScenarios("Paused while charging"),
                basisNote = basisNote
            )
        }

        // Check idle / zero-current state (NEVER divide by zero!)
        if (operatingState == EnergyFlowState.IDLE) {
            return BatteryRuntimePrediction(
                status = RuntimePredictionStatus.IDLE,
                headlineText = "Not discharging",
                explanationText = "Pack current is near zero (|I| ≤ ${CURRENT_IDLE_DEADBAND_A} A). Runtime estimate appears once a load draws power.",
                estimatedDepletionRuntimeHours = null,
                estimatedLowSocRuntimeHours = null,
                estimatedDepletionEpochMs = null,
                estimatedLowSocEpochMs = null,
                remainingEnergyWh = remEnergyWh,
                usableRemainingEnergyWh = usableEnergyWh,
                liveVoltageEnergyWh = liveEnergyWh,
                nominalPackVoltageV = nominalPackVoltageV,
                remainingCapacityAh = remainingCapacityAh,
                reserveCapacityAh = reserveAh,
                reserveSocPercent = reserveSocPercent,
                currentDischargePowerW = null,
                averageDischargePowerW = recentAvgDischargeW,
                averagePowerSampleCount = recentAvgSampleCount,
                liveVoltageV = liveVoltageV,
                liveDischargeCurrentA = null,
                scenarios = emptyScenarios("Not discharging"),
                basisNote = basisNote
            )
        }

        // Check missing inputs and explain precisely what is missing
        val missingReasons = ArrayList<String>()
        if (liveVoltageV == null) missingReasons.add("voltage")
        if (liveCurrentA == null) missingReasons.add("current")
        if (remainingCapacityAh == null) missingReasons.add("remaining capacity / SOC & configured Ah")
        if (currentDischargeW == null && recentAvgDischargeW == null) missingReasons.add("active discharge power")

        if (missingReasons.isNotEmpty() || remEnergyWh == null) {
            return BatteryRuntimePrediction(
                status = RuntimePredictionStatus.MISSING_DATA,
                headlineText = "Prediction unavailable",
                explanationText = "Missing required BMS telemetry: ${missingReasons.joinToString(", ")}.",
                estimatedDepletionRuntimeHours = null,
                estimatedLowSocRuntimeHours = null,
                estimatedDepletionEpochMs = null,
                estimatedLowSocEpochMs = null,
                remainingEnergyWh = remEnergyWh,
                usableRemainingEnergyWh = usableEnergyWh,
                liveVoltageEnergyWh = liveEnergyWh,
                nominalPackVoltageV = nominalPackVoltageV,
                remainingCapacityAh = remainingCapacityAh,
                reserveCapacityAh = reserveAh,
                reserveSocPercent = reserveSocPercent,
                currentDischargePowerW = currentDischargeW,
                averageDischargePowerW = recentAvgDischargeW,
                averagePowerSampleCount = recentAvgSampleCount,
                liveVoltageV = liveVoltageV,
                liveDischargeCurrentA = liveDischargeI,
                scenarios = emptyScenarios("Missing required data"),
                basisNote = basisNote
            )
        }

        // Primary prediction power uses rolling average discharge power when available, else current load.
        val primaryPowerW = recentAvgDischargeW?.takeIf { it.isFinite() && it >= MIN_ACTIVE_POWER_W }
            ?: currentDischargeW?.takeIf { it.isFinite() && it >= MIN_ACTIVE_POWER_W }
            ?: return BatteryRuntimePrediction(
                status = RuntimePredictionStatus.MISSING_DATA,
                headlineText = "Prediction unavailable",
                explanationText = "Missing valid active discharge power.",
                estimatedDepletionRuntimeHours = null,
                estimatedLowSocRuntimeHours = null,
                estimatedDepletionEpochMs = null,
                estimatedLowSocEpochMs = null,
                remainingEnergyWh = remEnergyWh,
                usableRemainingEnergyWh = usableEnergyWh,
                liveVoltageEnergyWh = liveEnergyWh,
                nominalPackVoltageV = nominalPackVoltageV,
                remainingCapacityAh = remainingCapacityAh,
                reserveCapacityAh = reserveAh,
                reserveSocPercent = reserveSocPercent,
                currentDischargePowerW = currentDischargeW,
                averageDischargePowerW = recentAvgDischargeW,
                averagePowerSampleCount = recentAvgSampleCount,
                liveVoltageV = liveVoltageV,
                liveDischargeCurrentA = liveDischargeI,
                scenarios = emptyScenarios("Missing required data"),
                basisNote = basisNote
            )
        val depletionHours = safeHours(remEnergyWh, primaryPowerW)
        val lowSocHours = if (usableEnergyWh != null && usableEnergyWh > 0.0) {
            safeHours(usableEnergyWh, primaryPowerW)
        } else 0.0

        val atOrBelowReserve = (socPercent != null && socPercent <= reserveSocPercent) ||
            (usableEnergyWh != null && usableEnergyWh <= 0.0)

        val higherLoadW: Double?
        val higherSubtitle: String
        val higherTag: String
        if (historicalPeakDischargeW != null && historicalPeakDischargeW > primaryPowerW * 1.15) {
            higherLoadW = historicalPeakDischargeW
            higherSubtitle = "Recorded peak discharge load"
            higherTag = "HIST PEAK"
        } else {
            higherLoadW = primaryPowerW * HIGHER_LOAD_MULTIPLIER
            higherSubtitle = "1.5× scenario multiplier (not measured)"
            higherTag = "SCENARIO"
        }

        val scenarios = listOf(
            RuntimeScenario(
                id = "current",
                label = "Current Load",
                subtitle = "Instantaneous V × I",
                tag = "LIVE",
                loadPowerW = currentDischargeW,
                runtimeToDepletionHours = currentDischargeW?.let { safeHours(remEnergyWh, it) },
                runtimeToReserveHours = currentDischargeW?.let { w -> usableEnergyWh?.let { safeHours(it, w) } },
                unavailableReason = if (currentDischargeW == null) "No active load" else null
            ),
            RuntimeScenario(
                id = "average",
                label = "Recent Avg",
                subtitle = if (recentAvgSampleCount > 0) "Time-weighted ($recentAvgSampleCount intervals)" else "Needs discharge history",
                tag = "AVG",
                loadPowerW = recentAvgDischargeW,
                runtimeToDepletionHours = recentAvgDischargeW?.let { safeHours(remEnergyWh, it) },
                runtimeToReserveHours = recentAvgDischargeW?.let { w -> usableEnergyWh?.let { safeHours(it, w) } },
                unavailableReason = if (recentAvgDischargeW == null) "Insufficient history" else null
            ),
            RuntimeScenario(
                id = "higher",
                label = "Higher Load",
                subtitle = higherSubtitle,
                tag = higherTag,
                loadPowerW = higherLoadW,
                runtimeToDepletionHours = safeHours(remEnergyWh, higherLoadW),
                runtimeToReserveHours = usableEnergyWh?.let { safeHours(it, higherLoadW) },
                unavailableReason = null
            )
        )

        val primaryLabel = if (recentAvgDischargeW != null) "recent average load" else "current load"
        val headline = if (atOrBelowReserve) {
            BatteryAnalyticsEngine.formatRuntimeHours(depletionHours)
        } else {
            BatteryAnalyticsEngine.formatRuntimeHours(lowSocHours)
        }
        val formattedLow = BatteryAnalyticsEngine.formatRuntimeHours(lowSocHours)
        val formattedFull = BatteryAnalyticsEngine.formatRuntimeHours(depletionHours)
        val explanation = if (atOrBelowReserve) {
            "Battery is at or below $reserveLabel. Estimated total remaining energy lasts about $formattedFull at $primaryLabel (${String.format(Locale.US, "%.0f W", primaryPowerW)})."
        } else {
            "At the $primaryLabel (${String.format(Locale.US, "%.0f W", primaryPowerW)}), estimated time to $reserveLabel is approximately $formattedLow (to 0% SOC: ~$formattedFull)."
        }

        val status = if (atOrBelowReserve) RuntimePredictionStatus.BELOW_RESERVE else RuntimePredictionStatus.READY
        return BatteryRuntimePrediction(
            status = status,
            headlineText = headline,
            explanationText = explanation,
            estimatedDepletionRuntimeHours = depletionHours,
            estimatedLowSocRuntimeHours = if (atOrBelowReserve) 0.0 else lowSocHours,
            estimatedDepletionEpochMs = depletionHours?.let { nowMs + (it * MS_PER_HOUR).toLong() },
            estimatedLowSocEpochMs = if (!atOrBelowReserve) lowSocHours?.let { nowMs + (it * MS_PER_HOUR).toLong() } else null,
            remainingEnergyWh = remEnergyWh,
            usableRemainingEnergyWh = usableEnergyWh,
            liveVoltageEnergyWh = liveEnergyWh,
            nominalPackVoltageV = nominalPackVoltageV,
            remainingCapacityAh = remainingCapacityAh,
            reserveCapacityAh = reserveAh,
            reserveSocPercent = reserveSocPercent,
            currentDischargePowerW = currentDischargeW,
            averageDischargePowerW = recentAvgDischargeW,
            averagePowerSampleCount = recentAvgSampleCount,
            liveVoltageV = liveVoltageV,
            liveDischargeCurrentA = liveDischargeI,
            scenarios = scenarios,
            basisNote = basisNote
        )
    }

    private fun emptyScenarios(reason: String): List<RuntimeScenario> = listOf(
        RuntimeScenario("current", "Current Load", "Instantaneous V × I", "LIVE", null, null, null, reason),
        RuntimeScenario("average", "Recent Avg", "Time-weighted history", "AVG", null, null, null, reason),
        RuntimeScenario("higher", "Higher Load", "1.5× scenario", "SCENARIO", null, null, null, reason)
    )

    private fun safeHours(energyWh: Double, powerW: Double): Double? {
        if (!energyWh.isFinite() || !powerW.isFinite() || powerW <= 0.0 || energyWh < 0.0) return null
        if (energyWh == 0.0) return 0.0
        return (energyWh / powerW).coerceAtMost(MAX_DISPLAY_HOURS)
    }

    internal fun buildEnergyRangeAnalytics(
        range: AnalyticsTimeRange,
        allUnique: List<TelemetryHistorySample>,
        duplicateCount: Int,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): EnergyRangeAnalytics {
        val cutoff = nowMs - range.windowMs
        val filtered = allUnique.filter { it.timestampMs in cutoff..(nowMs + 60_000L) }
        val spanMs = if (allUnique.size >= 2) allUnique.last().timestampMs - allUnique.first().timestampMs else 0L
        val sufficient30d = spanMs >= MIN_30D_SPAN_MS

        if (filtered.isEmpty()) {
            val msg = if (range == AnalyticsTimeRange.D30 && !sufficient30d) {
                "Insufficient 30-day history loaded yet (${BatteryAnalyticsEngine.formatDuration(spanMs)} available). Showing honest empty state."
            } else {
                "No genuine telemetry samples recorded in the last ${range.label} window."
            }
            return EnergyRangeAnalytics(
                range = range,
                points = emptyList(),
                totalConsumedWh = 0.0,
                totalChargedWh = 0.0,
                consumedTodayWh = 0.0,
                chargedTodayWh = 0.0,
                avgDischargePowerW = null,
                peakDischargePowerW = null,
                lowestVoltageV = null,
                highestVoltageV = null,
                avgVoltageV = null,
                peakChargeCurrentA = null,
                peakDischargeCurrentA = null,
                dailyBuckets = emptyList(),
                integratedIntervals = 0,
                duplicateExcludedCount = duplicateCount,
                hasHistory = false,
                hasSufficient30dHistory = sufficient30d,
                emptyStateMessage = msg
            )
        }

        val todayStartMs = localDayStartMs(nowMs, timeZone)
        val dayFmt = SimpleDateFormat("MMM d", Locale.US).apply { this.timeZone = timeZone }
        val dailyMap = sortedMapOf<Long, Pair<Double, Double>>() // dayStart -> (disWh, chgWh)
        var cachedDayStart = Long.MIN_VALUE
        var cachedNextDayStart = Long.MIN_VALUE
        fun fastDayStartMs(ts: Long): Long {
            if (ts >= cachedDayStart && ts < cachedNextDayStart) return cachedDayStart
            val start = localDayStartMs(ts, timeZone)
            val cal = Calendar.getInstance(timeZone)
            cal.timeInMillis = start
            cal.add(Calendar.DAY_OF_MONTH, 1)
            cachedDayStart = start
            cachedNextDayStart = cal.timeInMillis
            return start
        }

        val seriesPoints = ArrayList<EnergyTimeSeriesPoint>(filtered.size)
        var totalDisWh = 0.0
        var totalChgWh = 0.0
        var todayDisWh = 0.0
        var todayChgWh = 0.0
        var disWeightedW = 0.0
        var disTimeMs = 0L
        var peakDisW = 0.0
        var peakChgA = 0.0
        var peakDisA = 0.0
        var intervals = 0

        val voltages = ArrayList<Double>(filtered.size)

        for (i in filtered.indices) {
            val s = filtered[i]
            val pSigned = sampleSignedPowerW(s) ?: 0.0
            val v = if (s.packVoltageV.isFinite() && s.packVoltageV > 0.0) s.packVoltageV else 0.0
            val cur = if (s.packCurrentA.isFinite()) s.packCurrentA else 0.0
            val breakBefore = if (i == 0) false else {
                EnergyAnalyticsEvaluator.hasGapBetween(filtered[i - 1].timestampMs, s.timestampMs, range)
            }
            seriesPoints.add(EnergyTimeSeriesPoint(s.timestampMs, pSigned, v, cur, breakBefore))
            if (v > 0.0) voltages.add(v)
            if (cur > CURRENT_IDLE_DEADBAND_A) peakChgA = max(peakChgA, cur)
            if (cur < -CURRENT_IDLE_DEADBAND_A) peakDisA = max(peakDisA, abs(cur))

            if (i > 0) {
                val prev = filtered[i - 1]
                val dtMs = s.timestampMs - prev.timestampMs
                if (dtMs > 0L && dtMs <= MAX_SESSION_GAP_MS) {
                    val p1 = sampleSignedPowerW(prev)
                    val p2 = sampleSignedPowerW(s)
                    if (p1 != null && p2 != null && prev.packCurrentA.isFinite() && s.packCurrentA.isFinite()) {
                        val dtH = dtMs.toDouble() / MS_PER_HOUR
                        val meanI = (prev.packCurrentA + s.packCurrentA) / 2.0
                        val avgAbsW = (abs(p1) + abs(p2)) / 2.0
                        val stepWh = avgAbsW * dtH
                        val dayKey = fastDayStartMs(s.timestampMs)
                        val prevBucket = dailyMap[dayKey] ?: (0.0 to 0.0)
                        intervals++

                        when {
                            meanI < -CURRENT_IDLE_DEADBAND_A -> {
                                totalDisWh += stepWh
                                disWeightedW += avgAbsW * dtMs.toDouble()
                                disTimeMs += dtMs
                                peakDisW = max(peakDisW, max(abs(p1), abs(p2)))
                                if (s.timestampMs >= todayStartMs) todayDisWh += stepWh
                                dailyMap[dayKey] = (prevBucket.first + stepWh) to prevBucket.second
                            }
                            meanI > CURRENT_IDLE_DEADBAND_A -> {
                                totalChgWh += stepWh
                                if (s.timestampMs >= todayStartMs) todayChgWh += stepWh
                                dailyMap[dayKey] = prevBucket.first to (prevBucket.second + stepWh)
                            }
                        }
                    }
                }
            }
        }

        // Also ensure "today" metrics stay accurate even if the selected chart range is H1/H6.
        if (range == AnalyticsTimeRange.H1 || range == AnalyticsTimeRange.H6) {
            val todayTotals = integrateTodayTotals(allUnique, todayStartMs, nowMs)
            todayDisWh = todayTotals.first
            todayChgWh = todayTotals.second
        }

        val dailyBuckets = dailyMap.entries.map { (dayMs, pair) ->
            DailyEnergyBucket(
                dayStartMs = dayMs,
                dayLabel = dayFmt.format(Date(dayMs)),
                dischargeWh = pair.first,
                chargeWh = pair.second
            )
        }

        val emptyMsg = if (range == AnalyticsTimeRange.D30 && !sufficient30d) {
            "Limited history (${BatteryAnalyticsEngine.formatDuration(spanMs)}) — showing available genuine samples."
        } else null

        return EnergyRangeAnalytics(
            range = range,
            points = seriesPoints,
            totalConsumedWh = totalDisWh,
            totalChargedWh = totalChgWh,
            consumedTodayWh = todayDisWh,
            chargedTodayWh = todayChgWh,
            avgDischargePowerW = if (disTimeMs > 0L) disWeightedW / disTimeMs.toDouble() else null,
            peakDischargePowerW = if (peakDisW > 0.0) peakDisW else null,
            lowestVoltageV = voltages.minOrNull(),
            highestVoltageV = voltages.maxOrNull(),
            avgVoltageV = voltages.takeIf { it.isNotEmpty() }?.average(),
            peakChargeCurrentA = if (peakChgA > 0.0) peakChgA else null,
            peakDischargeCurrentA = if (peakDisA > 0.0) peakDisA else null,
            dailyBuckets = dailyBuckets,
            integratedIntervals = intervals,
            duplicateExcludedCount = duplicateCount,
            hasHistory = filtered.size >= 2 || intervals > 0,
            hasSufficient30dHistory = sufficient30d,
            emptyStateMessage = emptyMsg
        )
    }

    private fun integrateTodayTotals(
        allUnique: List<TelemetryHistorySample>,
        todayStartMs: Long,
        nowMs: Long
    ): Pair<Double, Double> {
        val today = allUnique.filter { it.timestampMs in todayStartMs..(nowMs + 60_000L) }
        if (today.size < 2) return 0.0 to 0.0
        var disWh = 0.0
        var chgWh = 0.0
        for (i in 1 until today.size) {
            val prev = today[i - 1]
            val cur = today[i]
            val dtMs = cur.timestampMs - prev.timestampMs
            if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
            val p1 = sampleSignedPowerW(prev) ?: continue
            val p2 = sampleSignedPowerW(cur) ?: continue
            val meanI = (prev.packCurrentA + cur.packCurrentA) / 2.0
            val stepWh = ((abs(p1) + abs(p2)) / 2.0) * (dtMs.toDouble() / MS_PER_HOUR)
            if (meanI < -CURRENT_IDLE_DEADBAND_A) disWh += stepWh
            else if (meanI > CURRENT_IDLE_DEADBAND_A) chgWh += stepWh
        }
        return disWh to chgWh
    }

    internal fun buildSocCapacityIntelligence(
        telemetry: RemoteTelemetryFrame?,
        uniqueSamples: List<TelemetryHistorySample>,
        currentSoc: Double?,
        remainingCapacityAh: Double?,
        remainingBasis: String,
        configuredCapacityAh: Double?,
        nominalPackVoltageV: Double,
        reserveSocPercent: Double,
        isDefaultReserve: Boolean,
        operatingState: EnergyFlowState,
        freshnessState: TelemetryFreshnessState,
        gatewayOnline: Boolean,
        avgDischargePowerW: Double?,
        existingReport: SocCapacityReport?,
        nowMs: Long
    ): SocCapacityIntelligence {
        val validSocSamples = uniqueSamples.filter { it.socPercent.isFinite() && it.socPercent in 0.0..100.0 }
        val socHistory = validSocSamples.mapIndexed { idx, s ->
            val gap = if (idx == 0) false else (s.timestampMs - validSocSamples[idx - 1].timestampMs) > MAX_SESSION_GAP_MS
            SocHistoryPoint(s.timestampMs, s.socPercent, gap)
        }
        val highestSoc = validSocSamples.maxOfOrNull { it.socPercent } ?: currentSoc
        val lowestSoc = validSocSamples.minOfOrNull { it.socPercent } ?: currentSoc
        val avgSoc = validSocSamples.takeIf { it.isNotEmpty() }?.map { it.socPercent }?.average() ?: currentSoc
        val socChange = if (validSocSamples.size >= 2) {
            validSocSamples.last().socPercent - validSocSamples.first().socPercent
        } else null

        val usedAh = if (configuredCapacityAh != null && remainingCapacityAh != null) {
            (configuredCapacityAh - remainingCapacityAh).coerceAtLeast(0.0)
        } else null
        val reserveAh = configuredCapacityAh?.let { it * (reserveSocPercent / 100.0) }
        val availableWh = remainingCapacityAh?.let { (it * nominalPackVoltageV).coerceAtLeast(0.0) }
        val reserveWh = reserveAh?.let { (it * nominalPackVoltageV).coerceAtLeast(0.0) }
        val usableWh = if (availableWh != null && reserveWh != null) {
            (availableWh - reserveWh).coerceAtLeast(0.0)
        } else availableWh

        // Charge / discharge stats from real history
        val chgDsg = buildChargeDischargeAnalysis(
            uniqueSamples = uniqueSamples,
            telemetry = telemetry,
            currentSoc = currentSoc,
            remainingCapacityAh = remainingCapacityAh,
            configuredCapacityAh = configuredCapacityAh,
            operatingState = operatingState,
            freshnessState = freshnessState,
            gatewayOnline = gatewayOnline
        )

        // Projections to 50%, configured reserve, 20%, and 10% (only applicable thresholds shown)
        val rawTargets = linkedMapOf<Int, Pair<String, Boolean>>()
        rawTargets[50] = "50% SOC" to false
        val reserveInt = (reserveSocPercent.takeIf { it.isFinite() } ?: 20.0).roundToInt()
        rawTargets[reserveInt] = (if (isDefaultReserve) "$reserveInt% Default Reserve" else "$reserveInt% Configured Reserve") to true
        if (!rawTargets.containsKey(20)) rawTargets[20] = "20% SOC" to false
        if (!rawTargets.containsKey(10)) rawTargets[10] = "10% SOC" to false

        val canProjectDischarge = freshnessState != TelemetryFreshnessState.STALE &&
            gatewayOnline &&
            operatingState == EnergyFlowState.DISCHARGING &&
            avgDischargePowerW != null && avgDischargePowerW >= MIN_ACTIVE_POWER_W &&
            configuredCapacityAh != null && configuredCapacityAh > 0.0 &&
            remainingCapacityAh != null

        val projections = rawTargets.entries
            .sortedByDescending { it.key }
            .mapNotNull { (targetPct, meta) ->
                val targetDouble = targetPct.toDouble()
                // Avoid displaying estimates for thresholds that are already passed
                if (currentSoc != null && currentSoc <= targetDouble) return@mapNotNull null

                val capAh = configuredCapacityAh
                val remAh = remainingCapacityAh
                val avgW = avgDischargePowerW
                if (!canProjectDischarge || capAh == null || remAh == null || avgW == null || avgW < MIN_ACTIVE_POWER_W) {
                    val reason = when {
                        currentSoc == null -> "Waiting for SOC"
                        freshnessState == TelemetryFreshnessState.STALE -> "Telemetry stale"
                        !gatewayOnline -> "Gateway offline"
                        operatingState == EnergyFlowState.CHARGING -> "Charging"
                        operatingState == EnergyFlowState.IDLE -> "Not discharging"
                        else -> "Needs discharge load"
                    }
                    SocThresholdProjection(
                        label = meta.first,
                        targetSocPercent = targetDouble,
                        isConfiguredReserve = meta.second,
                        estimatedHours = null,
                        estimatedEpochMs = null,
                        isApplicable = true,
                        statusNote = reason
                    )
                } else {
                    val targetAh = capAh * (targetDouble / 100.0)
                    val deltaAh = (remAh - targetAh).coerceAtLeast(0.0)
                    val deltaWh = deltaAh * nominalPackVoltageV
                    val hrs = safeHours(deltaWh, avgW)
                    SocThresholdProjection(
                        label = meta.first,
                        targetSocPercent = targetDouble,
                        isConfiguredReserve = meta.second,
                        estimatedHours = hrs,
                        estimatedEpochMs = hrs?.let { nowMs + (it * MS_PER_HOUR).toLong() },
                        isApplicable = true,
                        statusNote = "Est. at ${String.format(Locale.US, "%.0f W", avgW)} avg load"
                    )
                }
            }

        val timeToLowSoc = projections.firstOrNull { it.isConfiguredReserve }?.estimatedHours

        // Health & cycle intelligence strictly from genuine BMS fields
        val validatedCycles = telemetry?.cycleCount?.let { Jk02Protocol.parseValidatedCycleCount(it) }
            ?: telemetry?.cycleCount?.takeIf { it >= 0L }
        val totalCycleAh = if (validatedCycles != null && configuredCapacityAh != null) {
            validatedCycles.toDouble() * configuredCapacityAh
        } else null
        val reportedSoh = telemetry?.sohPercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
        val health = CapacityHealthIntelligence(
            physicalCycleCount = validatedCycles,
            totalCycleCapacityAh = totalCycleAh,
            configuredCapacityAh = configuredCapacityAh,
            reportedSohPercent = reportedSoh,
            impliedCapacityAh = existingReport?.estimatedCapacityAh,
            impliedCapacityReliable = existingReport?.canEstimateReliably == true,
            impliedCapacityNote = existingReport?.capacityEstimateConfidence
                ?: "Insufficient continuous discharge history (≥20% SOC drop required).",
            availableCapacityTrendNote = if (existingReport?.canEstimateReliably == true) {
                "Estimated from continuous discharge session (never auto-modifies configured Ah)."
            } else {
                "Configured Ah is authoritative until ≥20% continuous discharge history is recorded."
            }
        )

        return SocCapacityIntelligence(
            currentSocPercent = currentSoc,
            socHistory = socHistory,
            socChangePercent = socChange,
            highestSocPercent = highestSoc,
            lowestSocPercent = lowestSoc,
            averageSocPercent = avgSoc,
            lowSocThresholdPercent = reserveSocPercent,
            isDefaultReserveThreshold = isDefaultReserve,
            timeToLowSocHours = timeToLowSoc,
            configuredCapacityAh = configuredCapacityAh,
            remainingCapacityAh = remainingCapacityAh,
            remainingCapacityBasis = remainingBasis,
            usedCapacityAh = usedAh,
            availableEnergyWh = availableWh,
            usableRemainingEnergyWh = usableWh,
            reserveCapacityAh = reserveAh,
            reserveEnergyWh = reserveWh,
            nominalPackVoltageV = nominalPackVoltageV,
            projections = projections,
            chargeDischarge = chgDsg,
            health = health,
            hasHistory = validSocSamples.size >= 2
        )
    }

    internal fun buildChargeDischargeAnalysis(
        uniqueSamples: List<TelemetryHistorySample>,
        telemetry: RemoteTelemetryFrame?,
        currentSoc: Double?,
        remainingCapacityAh: Double?,
        configuredCapacityAh: Double?,
        operatingState: EnergyFlowState,
        freshnessState: TelemetryFreshnessState,
        gatewayOnline: Boolean
    ): ChargeDischargeAnalysis {
        var chgDurationMs = 0L
        var dsgDurationMs = 0L
        var idleDurationMs = 0L
        var chgSocGain = 0.0
        var dsgSocLoss = 0.0
        var chgCurrentWeighted = 0.0
        var dsgCurrentWeighted = 0.0
        var chgPowerWeighted = 0.0

        for (i in 1 until uniqueSamples.size) {
            val a = uniqueSamples[i - 1]
            val b = uniqueSamples[i]
            val dtMs = b.timestampMs - a.timestampMs
            if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
            if (!a.packCurrentA.isFinite() || !b.packCurrentA.isFinite()) continue
            val meanI = (a.packCurrentA + b.packCurrentA) / 2.0
            val absMeanI = (abs(a.packCurrentA) + abs(b.packCurrentA)) / 2.0
            val dSoc = if (a.socPercent.isFinite() && b.socPercent.isFinite()) b.socPercent - a.socPercent else 0.0

            when {
                meanI > CURRENT_IDLE_DEADBAND_A -> {
                    chgDurationMs += dtMs
                    chgCurrentWeighted += absMeanI * dtMs.toDouble()
                    val p1 = sampleSignedPowerW(a)
                    val p2 = sampleSignedPowerW(b)
                    if (p1 != null && p2 != null) {
                        chgPowerWeighted += ((abs(p1) + abs(p2)) / 2.0) * dtMs.toDouble()
                    }
                    if (dSoc > 0.0) chgSocGain += dSoc
                }
                meanI < -CURRENT_IDLE_DEADBAND_A -> {
                    dsgDurationMs += dtMs
                    dsgCurrentWeighted += absMeanI * dtMs.toDouble()
                    if (dSoc < 0.0) dsgSocLoss += abs(dSoc)
                }
                else -> {
                    idleDurationMs += dtMs
                }
            }
        }

        val avgChgI = if (chgDurationMs > 0L) chgCurrentWeighted / chgDurationMs.toDouble() else null
        val avgDsgI = if (dsgDurationMs > 0L) dsgCurrentWeighted / dsgDurationMs.toDouble() else null
        val avgChgW = if (chgDurationMs > 0L) chgPowerWeighted / chgDurationMs.toDouble() else null

        // Strictly separate CHARGE-time formula (never uses discharge formulas!)
        val liveChgI = telemetry?.packCurrentA?.takeIf { it.isFinite() && it > CURRENT_IDLE_DEADBAND_A }
        val effectiveChargeA = avgChgI?.takeIf { it > CURRENT_IDLE_DEADBAND_A } ?: liveChgI

        val (timeToFullHours, chargeNote) = when {
            freshnessState == TelemetryFreshnessState.STALE || !gatewayOnline ->
                null to "Prediction unavailable — telemetry stale or offline."
            operatingState != EnergyFlowState.CHARGING ->
                null to "Shown only while battery is actively charging."
            currentSoc != null && currentSoc >= 99.9 ->
                0.0 to "Battery is essentially full (≥100% SOC)."
            configuredCapacityAh == null || remainingCapacityAh == null ->
                null to "Needs configured capacity and remaining Ah / SOC."
            effectiveChargeA == null || effectiveChargeA <= CURRENT_IDLE_DEADBAND_A ->
                null to "Charging current too low to estimate time to full."
            else -> {
                val ahNeeded = (configuredCapacityAh - remainingCapacityAh).coerceAtLeast(0.0)
                val hrs = safeHours(ahNeeded, effectiveChargeA)
                val src = if (avgChgI != null) {
                    "avg charge current (${String.format(Locale.US, "%.1f A", effectiveChargeA)})"
                } else {
                    "live charge current (${String.format(Locale.US, "%.1f A", effectiveChargeA)})"
                }
                hrs to "Est. using (Cap Ah − Rem Ah) ÷ $src. CV taper near 100% may add extra time."
            }
        }

        return ChargeDischargeAnalysis(
            socIncreaseDuringChargePct = if (chgDurationMs > 0L) chgSocGain else null,
            socDecreaseDuringDischargePct = if (dsgDurationMs > 0L) dsgSocLoss else null,
            chargingDurationMs = chgDurationMs,
            dischargingDurationMs = dsgDurationMs,
            idleDurationMs = idleDurationMs,
            avgChargingCurrentA = avgChgI,
            avgDischargeCurrentA = avgDsgI,
            avgChargingPowerW = avgChgW,
            estimatedTimeToFullChargeHours = timeToFullHours,
            chargeTimeNote = chargeNote
        )
    }

    fun localDayStartMs(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun formatEtaClockTime(epochMs: Long?, timeZone: TimeZone = TimeZone.getDefault()): String? {
        if (epochMs == null || epochMs <= 0L) return null
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        fmt.timeZone = timeZone
        return fmt.format(Date(epochMs))
    }
}
