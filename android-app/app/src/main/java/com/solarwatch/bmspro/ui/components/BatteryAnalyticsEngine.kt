package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteActiveConfig
import com.solarwatch.bmspro.sync.RemoteGatewayHealth
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Navigation tabs inside the dedicated Battery Analytics screen.
 * Separate from the main Dashboard tab and existing screens.
 */
enum class BatteryAnalyticsSectionFilter(val label: String) {
    ALL("All"),
    OVERVIEW("Overview"),
    ENERGY("Energy"),
    SAG("Voltage Sag"),
    CELLS("Cells"),
    SOC_CAPACITY("SOC / Cap"),
    RUNTIME("Runtime"),
    QUALITY("Quality"),
    SESSIONS("Sessions"),
    ALERTS("Alerts")
}

enum class AnalyticsAlertSeverity(val label: String) {
    INFO("INFO"),
    WARNING("WARNING"),
    CRITICAL("CRITICAL")
}

enum class SessionDataQuality(val label: String) {
    GOOD("Good"),
    FAIR("Fair"),
    LIMITED("Limited")
}

data class BatteryAnalyticsAlert(
    val severity: AnalyticsAlertSeverity,
    val category: String,
    val title: String,
    val detail: String,
    val sourceLabel: String
)

// A. Battery Overview
data class BatteryOverviewAnalytics(
    val socPercent: Double?,
    val packVoltageV: Double?,
    val packCurrentA: Double?,
    val packPowerW: Double?,
    val remainingCapacityAh: Double?,
    val configuredCapacityAh: Double?,
    val estimatedRemainingEnergyWh: Double?,
    val remainingEnergyBasis: String,
    val cRate: Double?,
    val operatingState: EnergyFlowState,
    val isLive: Boolean
)

// B. Energy Analytics (timestamp-based trapezoidal integration)
data class EnergyHistoryBarPoint(
    val timestampMs: Long,
    val chargeWh: Double,
    val dischargeWh: Double
)

data class EnergyIntegrationReport(
    val totalDischargeWh: Double,
    val totalChargeWh: Double,
    val dailyDischargeWh: Double,
    val dailyChargeWh: Double,
    val netBalanceWh: Double,
    val totalDischargeAh: Double,
    val totalChargeAh: Double,
    val avgDischargePowerW: Double?,
    val peakDischargePowerW: Double?,
    val avgChargePowerW: Double?,
    val peakChargePowerW: Double?,
    val integratedIntervals: Int,
    val skippedGapIntervals: Int,
    val barPoints: List<EnergyHistoryBarPoint>,
    val hasHistory: Boolean
)

// C. Voltage Sag Analysis
data class VoltageSagReport(
    val restingVoltageV: Double?,
    val loadedVoltageV: Double?,
    val voltageDropV: Double?,
    val voltageDropPercent: Double?,
    val loadCurrentA: Double?,
    val estimatedApparentResistanceOhm: Double?,
    val recoveryVoltageV: Double?,
    val recoveryGainV: Double?,
    val recoveryPercent: Double?,
    val sampleTimestampMs: Long?,
    val statusNote: String,
    val hasMeasurement: Boolean
)

// D. Individual Cell Analysis (all 8 actual cells)
data class CellAnalyticsBehavior(
    val state: EnergyFlowState,
    val sampleCount: Int,
    val avgDiffMv: Double?,
    val maxDiffMv: Double?
)

data class CellBalanceHistoryPoint(
    val timestampMs: Long,
    val diffMv: Double
)

data class IndividualCellAnalyticsReport(
    val cellVoltagesV: List<Double?>,
    val validCellCount: Int,
    val highestCellNumber: Int?,
    val highestVoltageV: Double?,
    val lowestCellNumber: Int?,
    val lowestVoltageV: Double?,
    val averageVoltageV: Double?,
    val cellDiffMv: Double?,
    val distributionStdDevMv: Double?,
    val balanceHistory: List<CellBalanceHistoryPoint>,
    val behaviorByState: List<CellAnalyticsBehavior>,
    val weakCellAssessment: String,
    val hasWeakCellEvidence: Boolean,
    val hasData: Boolean
)

// E. SOC & Capacity Intelligence
data class SocCapacityReport(
    val startSocPercent: Double?,
    val endSocPercent: Double?,
    val socDeltaPercent: Double?,
    val ahConsumed: Double,
    val whConsumed: Double,
    val configuredCapacityAh: Double?,
    val estimatedCapacityAh: Double?,
    val capacityEstimateConfidence: String,
    val canEstimateReliably: Boolean,
    val unexpectedSocJumpCount: Int,
    val stabilityLabel: String,
    val roundedSocWarning: String,
    val hasData: Boolean
)

// F. Runtime Estimation
data class RuntimeTrendPoint(
    val timestampMs: Long,
    val estimatedHours: Double
)

data class RuntimeEstimationReport(
    val estimatedRemainingWh: Double?,
    val runtimeAtCurrentLoadHours: Double?,
    val runtimeAtRecentAvgLoadHours: Double?,
    val currentLoadPowerW: Double?,
    val recentAvgDischargePowerW: Double?,
    val isCurrentLoadStable: Boolean,
    val currentLoadNote: String,
    val avgLoadNote: String,
    val inverterEfficiencyNote: String,
    val trendPoints: List<RuntimeTrendPoint>,
    val hasValidEstimate: Boolean
)

// G. Telemetry Quality
data class TelemetryQualityReport(
    val freshnessState: TelemetryFreshnessState,
    val freshnessLabel: String,
    val lastBmsUpdateMs: Long?,
    val lastBmsAgeMs: Long?,
    val reportedSamplingHz: Double?,
    val measuredSamplingHz: Double?,
    val rawSampleCount: Int,
    val deduplicatedSampleCount: Int,
    val duplicateRecordCount: Int,
    val outOfOrderRecordCount: Int,
    val sequenceResetCount: Int,
    val communicationGapCount: Int,
    val estimatedMissingSamples: Int,
    val firebaseUploadLatencyMs: Long?,
    val sortingNote: String
)

// H. Historical Session Analysis
data class BatteryTelemetrySession(
    val sessionIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val sampleCount: Int,
    val startSocPercent: Double?,
    val endSocPercent: Double?,
    val startVoltageV: Double?,
    val endVoltageV: Double?,
    val minVoltageV: Double?,
    val maxVoltageV: Double?,
    val avgCurrentA: Double?,
    val maxCurrentA: Double?,
    val avgPowerW: Double?,
    val maxPowerW: Double?,
    val ahConsumed: Double,
    val ahCharged: Double,
    val whConsumed: Double,
    val whCharged: Double,
    val maxCellDiffMv: Double?,
    val dominantState: EnergyFlowState,
    val duplicateCount: Int,
    val outOfOrderCount: Int,
    val dataQuality: SessionDataQuality
)

/**
 * Full snapshot produced by [BatteryAnalyticsEngine.analyze].
 * Derived strictly from genuine JK BMS telemetry, history samples, and active BMS config.
 */
data class BatteryAnalyticsSnapshot(
    val overview: BatteryOverviewAnalytics,
    val energy: EnergyIntegrationReport,
    val voltageSag: VoltageSagReport,
    val cells: IndividualCellAnalyticsReport,
    val socCapacity: SocCapacityReport,
    val runtime: RuntimeEstimationReport,
    val quality: TelemetryQualityReport,
    val sessions: List<BatteryTelemetrySession>,
    val alerts: List<BatteryAnalyticsAlert>
)

/**
 * Pure Kotlin Battery Analytics calculation engine (zero Android/Firebase dependencies).
 *
 * Scientific & integrity guarantees:
 * - Timestamp-based trapezoidal integration: Wh = Σ [(|P1| + |P2|) / 2] * (Δt_ms / 3,600,000).
 * - Deduplicates identical timestamps and sorts strictly by timestampMs, never sequenceNumber.
 * - Splits independent sessions across long communication gaps; never interpolates across gaps.
 * - Labels apparent pack resistance explicitly as an estimate (NOT true cell internal resistance).
 * - Never auto-modifies configured pack capacity and refuses reliable capacity estimation on
 *   short or rounded integer SOC changes (e.g., 5 percentage points).
 * - Never flags a weak cell without repeated supporting voltage evidence.
 * - Keeps analytics alerts strictly separate from BMS protection controls and anchored to
 *   actual BMS configuration limits whenever available.
 */
object BatteryAnalyticsEngine {
    const val CURRENT_IDLE_DEADBAND_A = 0.15
    const val LOAD_SAG_MIN_CURRENT_A = 2.0
    const val RUNTIME_MIN_CURRENT_A = 1.0
    const val RUNTIME_MIN_POWER_W = 15.0
    const val MAX_SESSION_GAP_MS = 10L * 60L * 1000L
    const val DAY_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val MIN_CAPACITY_ESTIMATE_SOC_DELTA = 20.0
    const val DEFAULT_DISPLAY_CELLS = 8
    const val UNEXPECTED_SOC_JUMP_THRESHOLD = 5.0

    private const val MS_PER_HOUR = 3_600_000.0
    private const val MAX_RUNTIME_HOURS_DISPLAY = 240.0

    fun analyze(
        telemetry: RemoteTelemetryFrame?,
        rawHistory: List<TelemetryHistorySample>,
        activeConfig: RemoteActiveConfig?,
        gatewayHealth: RemoteGatewayHealth,
        freshnessState: TelemetryFreshnessState,
        freshnessLabel: String,
        reportedSamplingHz: Double?,
        nowMs: Long
    ): BatteryAnalyticsSnapshot {
        val thresholds = BmsProtectionThresholds.fromActiveConfig(activeConfig)
        val configuredCapacityAh = resolveConfiguredCapacityAh(activeConfig, telemetry)
        val maxChargeCurrentA = parseConfigDouble(activeConfig, "cont_charge_current")
        val maxDischargeCurrentA = parseConfigDouble(activeConfig, "cont_discharge_current")

        // 1. Inspect raw order to detect duplicates, out-of-order records, and sequence resets
        val qualityScan = scanRawOrderAndDeduplicate(rawHistory)
        val cleanSamples = qualityScan.sortedUnique

        // 2. Partition into independent continuous sessions across communication gaps
        val sessionSlices = splitIntoSessions(cleanSamples)

        // 3. Evaluate all 8 analytics domains
        val overview = buildOverview(
            telemetry = telemetry,
            configuredCapacityAh = configuredCapacityAh,
            gatewayHealth = gatewayHealth,
            freshnessState = freshnessState
        )
        val energy = buildEnergyReport(
            sessionSlices = sessionSlices,
            nowMs = nowMs
        )
        val voltageSag = buildVoltageSagReport(sessionSlices)
        val cells = buildCellAnalyticsReport(
            telemetry = telemetry,
            cleanSamples = cleanSamples,
            thresholds = thresholds
        )
        val socCapacity = buildSocCapacityReport(
            sessionSlices = sessionSlices,
            configuredCapacityAh = configuredCapacityAh
        )
        val runtime = buildRuntimeReport(
            overview = overview,
            sessionSlices = sessionSlices
        )
        val quality = buildQualityReport(
            telemetry = telemetry,
            scan = qualityScan,
            sessionSlices = sessionSlices,
            freshnessState = freshnessState,
            freshnessLabel = freshnessLabel,
            reportedSamplingHz = reportedSamplingHz,
            nowMs = nowMs
        )
        val sessions = buildSessionReports(sessionSlices, rawHistory)
        val alerts = buildAnalyticsAlerts(
            telemetry = telemetry,
            thresholds = thresholds,
            maxChargeCurrentA = maxChargeCurrentA,
            maxDischargeCurrentA = maxDischargeCurrentA,
            voltageSag = voltageSag,
            cells = cells,
            socCapacity = socCapacity,
            quality = quality,
            freshnessState = freshnessState
        )

        return BatteryAnalyticsSnapshot(
            overview = overview,
            energy = energy,
            voltageSag = voltageSag,
            cells = cells,
            socCapacity = socCapacity,
            runtime = runtime,
            quality = quality,
            sessions = sessions,
            alerts = alerts
        )
    }

    private data class RawScanResult(
        val rawCount: Int,
        val duplicateCount: Int,
        val outOfOrderCount: Int,
        val sequenceResetCount: Int,
        val sortedUnique: List<TelemetryHistorySample>
    )

    private fun scanRawOrderAndDeduplicate(rawHistory: List<TelemetryHistorySample>): RawScanResult {
        if (rawHistory.isEmpty()) {
            return RawScanResult(0, 0, 0, 0, emptyList())
        }
        var duplicateCount = 0
        var outOfOrderCount = 0
        var sequenceResetCount = 0
        var prevTs: Long? = null
        var prevSeq: Long? = null

        val seenTimestamps = HashSet<Long>(rawHistory.size)
        val validUnique = ArrayList<TelemetryHistorySample>(rawHistory.size)

        for (sample in rawHistory) {
            if (sample.timestampMs <= 0L) {
                duplicateCount++
                continue
            }
            if (prevTs != null && sample.timestampMs < prevTs) {
                outOfOrderCount++
            }
            if (prevSeq != null && sample.sequenceNumber > 0L && sample.sequenceNumber < prevSeq) {
                sequenceResetCount++
            }
            prevTs = sample.timestampMs
            if (sample.sequenceNumber > 0L) {
                prevSeq = sample.sequenceNumber
            }

            // Deduplicate strictly on timestampMs so duplicate records never double-count energy
            if (!seenTimestamps.add(sample.timestampMs)) {
                duplicateCount++
                continue
            }
            validUnique.add(sample)
        }

        // Always sort chronologically by timestampMs, never by sequenceNumber
        validUnique.sortBy { it.timestampMs }

        return RawScanResult(
            rawCount = rawHistory.size,
            duplicateCount = duplicateCount,
            outOfOrderCount = outOfOrderCount,
            sequenceResetCount = sequenceResetCount,
            sortedUnique = validUnique
        )
    }

    private fun splitIntoSessions(
        sortedUnique: List<TelemetryHistorySample>
    ): List<List<TelemetryHistorySample>> {
        if (sortedUnique.isEmpty()) return emptyList()
        val sessions = ArrayList<ArrayList<TelemetryHistorySample>>()
        var current = ArrayList<TelemetryHistorySample>()
        for (sample in sortedUnique) {
            val prev = current.lastOrNull()
            if (prev != null && (sample.timestampMs - prev.timestampMs) > MAX_SESSION_GAP_MS) {
                sessions.add(current)
                current = ArrayList()
            }
            current.add(sample)
        }
        if (current.isNotEmpty()) {
            sessions.add(current)
        }
        return sessions
    }

    private fun buildOverview(
        telemetry: RemoteTelemetryFrame?,
        configuredCapacityAh: Double?,
        gatewayHealth: RemoteGatewayHealth,
        freshnessState: TelemetryFreshnessState
    ): BatteryOverviewAnalytics {
        val state = EnergyAnalyticsEvaluator.resolveFlowState(
            telemetry = telemetry,
            gatewayOnline = gatewayHealth.isOnline,
            freshnessState = freshnessState
        )
        val soc = telemetry?.socPercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
        val voltage = telemetry?.packVoltageV?.takeIf { it.isFinite() && it > 0.0 }
        val current = telemetry?.packCurrentA?.takeIf { it.isFinite() }
        val power = telemetry?.packPowerW?.takeIf { it.isFinite() }
        val remAh = telemetry?.remainingCapacityAh?.takeIf { it.isFinite() && it >= 0.0 }
        val (remWh, basis) = when {
            remAh != null && voltage != null -> (remAh * voltage) to "BMS remaining Ah × live voltage"
            soc != null && configuredCapacityAh != null && voltage != null ->
                (configuredCapacityAh * (soc / 100.0) * voltage) to "Est. SOC × config Ah × live voltage"
            else -> null to "Unavailable (needs SOC/Ah & voltage)"
        }
        val cRate = if (current != null && configuredCapacityAh != null && configuredCapacityAh > 0.0) {
            abs(current) / configuredCapacityAh
        } else null
        val isLive = freshnessState == TelemetryFreshnessState.LIVE_DATA && gatewayHealth.isOnline

        return BatteryOverviewAnalytics(
            socPercent = soc,
            packVoltageV = voltage,
            packCurrentA = current,
            packPowerW = power,
            remainingCapacityAh = remAh,
            configuredCapacityAh = configuredCapacityAh,
            estimatedRemainingEnergyWh = remWh,
            remainingEnergyBasis = basis,
            cRate = cRate,
            operatingState = state,
            isLive = isLive
        )
    }

    private fun buildEnergyReport(
        sessionSlices: List<List<TelemetryHistorySample>>,
        nowMs: Long
    ): EnergyIntegrationReport {
        if (sessionSlices.isEmpty()) {
            return EnergyIntegrationReport(
                totalDischargeWh = 0.0,
                totalChargeWh = 0.0,
                dailyDischargeWh = 0.0,
                dailyChargeWh = 0.0,
                netBalanceWh = 0.0,
                totalDischargeAh = 0.0,
                totalChargeAh = 0.0,
                avgDischargePowerW = null,
                peakDischargePowerW = null,
                avgChargePowerW = null,
                peakChargePowerW = null,
                integratedIntervals = 0,
                skippedGapIntervals = (sessionSlices.size - 1).coerceAtLeast(0),
                barPoints = emptyList(),
                hasHistory = false
            )
        }

        val dailyCutoff = nowMs - DAY_WINDOW_MS
        var totalDisWh = 0.0
        var totalChgWh = 0.0
        var dailyDisWh = 0.0
        var dailyChgWh = 0.0
        var totalDisAh = 0.0
        var totalChgAh = 0.0
        var dischargeWeightedPower = 0.0
        var dischargeTimeMs = 0L
        var chargeWeightedPower = 0.0
        var chargeTimeMs = 0L
        var peakDisW = 0.0
        var peakChgW = 0.0
        var intervals = 0
        val barPoints = ArrayList<EnergyHistoryBarPoint>()

        for (session in sessionSlices) {
            var sessChgWh = 0.0
            var sessDisWh = 0.0
            for (i in 0 until session.size - 1) {
                val a = session[i]
                val b = session[i + 1]
                val dtMs = b.timestampMs - a.timestampMs
                if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
                val p1 = a.packPowerW
                val p2 = b.packPowerW
                val i1 = a.packCurrentA
                val i2 = b.packCurrentA
                if (!p1.isFinite() || !p2.isFinite() || !i1.isFinite() || !i2.isFinite()) continue

                val dtHours = dtMs.toDouble() / MS_PER_HOUR
                val avgAbsPowerW = (abs(p1) + abs(p2)) / 2.0
                val avgAbsCurrentA = (abs(i1) + abs(i2)) / 2.0
                val stepWh = avgAbsPowerW * dtHours
                val stepAh = avgAbsCurrentA * dtHours
                val meanSignedI = (i1 + i2) / 2.0

                intervals++
                when {
                    meanSignedI < -CURRENT_IDLE_DEADBAND_A -> {
                        totalDisWh += stepWh
                        totalDisAh += stepAh
                        sessDisWh += stepWh
                        dischargeWeightedPower += avgAbsPowerW * dtMs
                        dischargeTimeMs += dtMs
                        peakDisW = max(peakDisW, max(abs(p1), abs(p2)))
                        if (b.timestampMs >= dailyCutoff) {
                            dailyDisWh += stepWh
                        }
                    }
                    meanSignedI > CURRENT_IDLE_DEADBAND_A -> {
                        totalChgWh += stepWh
                        totalChgAh += stepAh
                        sessChgWh += stepWh
                        chargeWeightedPower += avgAbsPowerW * dtMs
                        chargeTimeMs += dtMs
                        peakChgW = max(peakChgW, max(abs(p1), abs(p2)))
                        if (b.timestampMs >= dailyCutoff) {
                            dailyChgWh += stepWh
                        }
                    }
                }
            }
            if (session.size >= 2) {
                barPoints.add(
                    EnergyHistoryBarPoint(
                        timestampMs = session.last().timestampMs,
                        chargeWh = sessChgWh,
                        dischargeWh = sessDisWh
                    )
                )
            }
        }

        return EnergyIntegrationReport(
            totalDischargeWh = totalDisWh,
            totalChargeWh = totalChgWh,
            dailyDischargeWh = dailyDisWh,
            dailyChargeWh = dailyChgWh,
            netBalanceWh = totalChgWh - totalDisWh,
            totalDischargeAh = totalDisAh,
            totalChargeAh = totalChgAh,
            avgDischargePowerW = if (dischargeTimeMs > 0L) dischargeWeightedPower / dischargeTimeMs else null,
            peakDischargePowerW = if (peakDisW > 0.0) peakDisW else null,
            avgChargePowerW = if (chargeTimeMs > 0L) chargeWeightedPower / chargeTimeMs else null,
            peakChargePowerW = if (peakChgW > 0.0) peakChgW else null,
            integratedIntervals = intervals,
            skippedGapIntervals = (sessionSlices.size - 1).coerceAtLeast(0),
            barPoints = barPoints,
            hasHistory = intervals > 0
        )
    }

    private fun buildVoltageSagReport(
        sessionSlices: List<List<TelemetryHistorySample>>
    ): VoltageSagReport {
        val unavailable = VoltageSagReport(
            restingVoltageV = null,
            loadedVoltageV = null,
            voltageDropV = null,
            voltageDropPercent = null,
            loadCurrentA = null,
            estimatedApparentResistanceOhm = null,
            recoveryVoltageV = null,
            recoveryGainV = null,
            recoveryPercent = null,
            sampleTimestampMs = null,
            statusNote = "Needs resting (|I| ≤ 0.15 A) and loaded (I ≤ -2.0 A) samples in the same continuous session.",
            hasMeasurement = false
        )
        if (sessionSlices.isEmpty()) return unavailable

        // Examine sessions newest-first to find the most recent valid resting-to-loaded transition
        for (session in sessionSlices.asReversed()) {
            var lastRestSample: TelemetryHistorySample? = null
            var bestSag: VoltageSagReport? = null

            for (i in session.indices) {
                val s = session[i]
                if (!s.packVoltageV.isFinite() || s.packVoltageV <= 0.0 || !s.packCurrentA.isFinite()) continue
                if (abs(s.packCurrentA) <= CURRENT_IDLE_DEADBAND_A) {
                    lastRestSample = s
                } else if (s.packCurrentA <= -LOAD_SAG_MIN_CURRENT_A && lastRestSample != null) {
                    val restV = lastRestSample.packVoltageV
                    val loadV = s.packVoltageV
                    val dropV = restV - loadV
                    val loadI = abs(s.packCurrentA)
                    if (dropV > 0.0 && loadI > 0.0) {
                        val dropPct = (dropV / restV) * 100.0
                        val rApparent = dropV / loadI

                        // Check if a subsequent resting sample occurred within the same session for recovery
                        var recoverySample: TelemetryHistorySample? = null
                        for (j in i + 1 until session.size) {
                            val next = session[j]
                            if (next.packVoltageV.isFinite() && next.packVoltageV > 0.0 && abs(next.packCurrentA) <= CURRENT_IDLE_DEADBAND_A) {
                                recoverySample = next
                                break
                            }
                        }
                        val recGain = recoverySample?.let { it.packVoltageV - loadV }
                        val recPct = if (recGain != null && dropV > 0.001) {
                            (recGain / dropV) * 100.0
                        } else null

                        bestSag = VoltageSagReport(
                            restingVoltageV = restV,
                            loadedVoltageV = loadV,
                            voltageDropV = dropV,
                            voltageDropPercent = dropPct,
                            loadCurrentA = loadI,
                            estimatedApparentResistanceOhm = rApparent,
                            recoveryVoltageV = recoverySample?.packVoltageV,
                            recoveryGainV = recGain,
                            recoveryPercent = recPct,
                            sampleTimestampMs = s.timestampMs,
                            statusNote = "Apparent pack resistance is an ESTIMATE (not true cell internal resistance). Includes cables, lugs, BMS MOSFETs, inverter effects, and polarization.",
                            hasMeasurement = true
                        )
                    }
                }
            }
            if (bestSag != null) return bestSag
        }
        return unavailable
    }

    private fun buildCellAnalyticsReport(
        telemetry: RemoteTelemetryFrame?,
        cleanSamples: List<TelemetryHistorySample>,
        thresholds: BmsProtectionThresholds
    ): IndividualCellAnalyticsReport {
        val rawCells = telemetry?.cellVoltagesV.orEmpty().take(DEFAULT_DISPLAY_CELLS)
        val normalized = (0 until DEFAULT_DISPLAY_CELLS).map { idx ->
            rawCells.getOrNull(idx)?.takeIf { it.isFinite() && it > 0.0 }
        }
        val validIndexed = normalized.mapIndexedNotNull { idx, v -> v?.let { idx to it } }
        val high = validIndexed.maxByOrNull { it.second }
        val low = validIndexed.minByOrNull { it.second }
        val avg = validIndexed.takeIf { it.isNotEmpty() }?.map { it.second }?.average()
        val diffMv = if (high != null && low != null) {
            (high.second - low.second) * 1000.0
        } else telemetry?.cellDiffMv?.takeIf { it.isFinite() && it >= 0.0 }

        val stdDevMv = if (validIndexed.size >= 2 && avg != null) {
            val variance = validIndexed.map { (it.second - avg) * (it.second - avg) }.average()
            sqrt(variance) * 1000.0
        } else null

        val balanceHistory = cleanSamples
            .filter { it.cellDiffMv.isFinite() && it.cellDiffMv >= 0.0 }
            .map { CellBalanceHistoryPoint(it.timestampMs, it.cellDiffMv) }

        // Behavior under charging vs discharging vs idle
        val behaviorByState = listOf(
            EnergyFlowState.CHARGING,
            EnergyFlowState.DISCHARGING,
            EnergyFlowState.IDLE
        ).map { state ->
            val diffs = cleanSamples.filter { s ->
                when (state) {
                    EnergyFlowState.CHARGING -> s.packCurrentA > CURRENT_IDLE_DEADBAND_A
                    EnergyFlowState.DISCHARGING -> s.packCurrentA < -CURRENT_IDLE_DEADBAND_A
                    EnergyFlowState.IDLE -> abs(s.packCurrentA) <= CURRENT_IDLE_DEADBAND_A
                    else -> false
                }
            }.mapNotNull { it.cellDiffMv.takeIf { d -> d.isFinite() && d >= 0.0 } }
            CellAnalyticsBehavior(
                state = state,
                sampleCount = diffs.size,
                avgDiffMv = diffs.takeIf { it.isNotEmpty() }?.average(),
                maxDiffMv = diffs.maxOrNull()
            )
        }

        // Strict weak-cell rule: require repeated low-cell evidence above configured trigger diff
        val triggerMv = thresholds.balanceTriggerDiffV
            ?.takeIf { it.isFinite() }
            ?.times(1000.0)
            ?.takeIf { it.isFinite() }
            ?.coerceAtLeast(10.0)
        var weakEvidence = false
        val weakAssessment: String
        val multiCellSamples = cleanSamples.filter { s -> s.cellVoltagesV.count { it.isFinite() && it > 0.0 } >= 2 }

        if (validIndexed.isEmpty()) {
            weakAssessment = "Unavailable — no live cell voltage array reported."
        } else if (multiCellSamples.size < 5) {
            weakAssessment = "Insufficient longitudinal history to identify a weak cell (low delta alone does not guarantee overall battery health)."
        } else if (triggerMv != null) {
            val lowCounts = IntArray(DEFAULT_DISPLAY_CELLS)
            var exceededCount = 0
            for (s in multiCellSamples) {
                val vals = s.cellVoltagesV.take(DEFAULT_DISPLAY_CELLS)
                val maxV = vals.filter { it.isFinite() && it > 0.0 }.maxOrNull() ?: continue
                val minIdx = vals.indices.filter { vals[it].isFinite() && vals[it] > 0.0 }.minByOrNull { vals[it] } ?: continue
                if ((maxV - vals[minIdx]) * 1000.0 >= triggerMv) {
                    lowCounts[minIdx]++
                    exceededCount++
                }
            }
            val topIdx = lowCounts.indices.maxByOrNull { lowCounts[it] } ?: -1
            if (topIdx >= 0 && lowCounts[topIdx] >= 3 && exceededCount >= 3) {
                weakEvidence = true
                weakAssessment = "Cell ${topIdx + 1} trailed by ≥${triggerMv.roundToInt()} mV in ${lowCounts[topIdx]}/${multiCellSamples.size} multi-cell samples. Monitor under deep discharge before drawing conclusions."
            } else {
                weakAssessment = "No repeated weak-cell evidence against BMS balance trigger (${triggerMv.roundToInt()} mV). Low delta alone does not establish full pack health."
            }
        } else {
            weakAssessment = "BMS balance trigger limit unavailable in active config; cannot confirm weak-cell threshold without device limits."
        }

        return IndividualCellAnalyticsReport(
            cellVoltagesV = normalized,
            validCellCount = validIndexed.size,
            highestCellNumber = high?.let { it.first + 1 },
            highestVoltageV = high?.second,
            lowestCellNumber = low?.let { it.first + 1 },
            lowestVoltageV = low?.second,
            averageVoltageV = avg,
            cellDiffMv = diffMv,
            distributionStdDevMv = stdDevMv,
            balanceHistory = balanceHistory,
            behaviorByState = behaviorByState,
            weakCellAssessment = weakAssessment,
            hasWeakCellEvidence = weakEvidence,
            hasData = validIndexed.isNotEmpty() || balanceHistory.isNotEmpty()
        )
    }

    private fun buildSocCapacityReport(
        sessionSlices: List<List<TelemetryHistorySample>>,
        configuredCapacityAh: Double?
    ): SocCapacityReport {
        val allSorted = sessionSlices.flatten()
        if (allSorted.isEmpty()) {
            return SocCapacityReport(
                startSocPercent = null,
                endSocPercent = null,
                socDeltaPercent = null,
                ahConsumed = 0.0,
                whConsumed = 0.0,
                configuredCapacityAh = configuredCapacityAh,
                estimatedCapacityAh = null,
                capacityEstimateConfidence = "No history available",
                canEstimateReliably = false,
                unexpectedSocJumpCount = 0,
                stabilityLabel = "Unavailable",
                roundedSocWarning = "SOC is typically reported as a rounded integer; short SOC drops cannot determine true pack capacity.",
                hasData = false
            )
        }

        val socStart = allSorted.first().socPercent.takeIf { it.isFinite() }
        val socEnd = allSorted.last().socPercent.takeIf { it.isFinite() }
        val socDelta = if (socStart != null && socEnd != null) socEnd - socStart else null

        var ahConsumed = 0.0
        var whConsumed = 0.0
        var jumps = 0
        var directionChanges = 0
        var prevSign = 0

        for (session in sessionSlices) {
            for (i in 0 until session.size - 1) {
                val a = session[i]
                val b = session[i + 1]
                val dtMs = b.timestampMs - a.timestampMs
                if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
                val dtHours = dtMs.toDouble() / MS_PER_HOUR

                val aCurrent = a.packCurrentA
                val bCurrent = b.packCurrentA
                val aPower = a.packPowerW
                val bPower = b.packPowerW
                val aSoc = a.socPercent
                val bSoc = b.socPercent
                if (!aCurrent.isFinite() || !bCurrent.isFinite() ||
                    !aPower.isFinite() || !bPower.isFinite() ||
                    !aSoc.isFinite() || !bSoc.isFinite()
                ) continue

                val iMean = (aCurrent + bCurrent) / 2.0
                val pAbsMean = (abs(aPower) + abs(bPower)) / 2.0
                val iAbsMean = (abs(aCurrent) + abs(bCurrent)) / 2.0
                val stepAh = iAbsMean * dtHours
                if (iMean < -CURRENT_IDLE_DEADBAND_A && stepAh.isFinite()) {
                    ahConsumed += stepAh
                    whConsumed += pAbsMean * dtHours
                }

                // Unexpected SOC jump check: >=5% shift in <=5 minutes incompatible with integrated Ah
                val dSoc = bSoc - aSoc
                val expectedMaxPct = if (configuredCapacityAh != null && configuredCapacityAh.isFinite() && configuredCapacityAh > 0.0) {
                    (stepAh / configuredCapacityAh) * 100.0 + 2.0
                } else 5.0
                if (abs(dSoc) >= UNEXPECTED_SOC_JUMP_THRESHOLD && abs(dSoc) > expectedMaxPct) {
                    jumps++
                }

                val sign = when {
                    dSoc > 0.01 -> 1
                    dSoc < -0.01 -> -1
                    else -> 0
                }
                if (sign != 0) {
                    if (prevSign != 0 && sign != prevSign) directionChanges++
                    prevSign = sign
                }
            }
        }

        // Only estimate implied capacity from continuous discharge sessions with >=20% SOC span
        val longestDischargeSession = sessionSlices.mapNotNull { s ->
            if (s.size < 4) return@mapNotNull null
            val firstSoc = s.first().socPercent
            val lastSoc = s.last().socPercent
            if (!firstSoc.isFinite() || !lastSoc.isFinite()) return@mapNotNull null
            val drop = firstSoc - lastSoc
            if (!drop.isFinite() || drop < MIN_CAPACITY_ESTIMATE_SOC_DELTA) return@mapNotNull null
            var sessAh = 0.0
            for (i in 0 until s.size - 1) {
                val dtMs = s[i + 1].timestampMs - s[i].timestampMs
                if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
                val i1 = s[i].packCurrentA
                val i2 = s[i + 1].packCurrentA
                if (!i1.isFinite() || !i2.isFinite()) continue
                val iMean = (i1 + i2) / 2.0
                if (iMean < -CURRENT_IDLE_DEADBAND_A) {
                    sessAh += ((abs(i1) + abs(i2)) / 2.0) * (dtMs / MS_PER_HOUR)
                }
            }
            val implied = if (sessAh.isFinite() && sessAh > 0.0) sessAh / (drop / 100.0) else Double.NaN
            if (!implied.isFinite()) null else Triple(drop, sessAh, implied)
        }.maxByOrNull { it.first }

        val canEstimate = longestDischargeSession != null
        val estimatedCap = longestDischargeSession?.third
        val confidence = if (longestDischargeSession != null) {
            val dropPct = longestDischargeSession.first.takeIf { it.isFinite() }?.roundToInt() ?: 0
            "Moderate (based on ${dropPct}% continuous discharge; configured capacity is never auto-modified)."
        } else {
            val obsDrop = if (socStart != null && socEnd != null) abs(socStart - socEnd) else 0.0
            val obsPct = obsDrop.takeIf { it.isFinite() }?.roundToInt() ?: 0
            "Insufficient data — observed SOC change (${obsPct}%) is below the ${MIN_CAPACITY_ESTIMATE_SOC_DELTA.roundToInt()}% minimum for a reliable estimate. Configured capacity is unchanged."
        }

        val stability = when {
            jumps > 0 -> "Unstable ($jumps jump${if (jumps == 1) "" else "s"})"
            directionChanges >= 3 -> "Oscillating"
            allSorted.size < 3 -> "Limited samples"
            else -> "Stable"
        }

        return SocCapacityReport(
            startSocPercent = socStart,
            endSocPercent = socEnd,
            socDeltaPercent = socDelta,
            ahConsumed = ahConsumed,
            whConsumed = whConsumed,
            configuredCapacityAh = configuredCapacityAh,
            estimatedCapacityAh = estimatedCap,
            capacityEstimateConfidence = confidence,
            canEstimateReliably = canEstimate,
            unexpectedSocJumpCount = jumps,
            stabilityLabel = stability,
            roundedSocWarning = "Integer-rounded SOC creates ±0.5–1.0% quantization error per endpoint; short spans (e.g., 5% drop) cannot determine true capacity accurately.",
            hasData = true
        )
    }

    private fun buildRuntimeReport(
        overview: BatteryOverviewAnalytics,
        sessionSlices: List<List<TelemetryHistorySample>>
    ): RuntimeEstimationReport {
        val remWh = overview.estimatedRemainingEnergyWh
        val curI = overview.packCurrentA
        val curP = overview.packPowerW?.let { abs(it) }

        val isDischargingNow = curI != null && curI < -RUNTIME_MIN_CURRENT_A && curP != null && curP >= RUNTIME_MIN_POWER_W

        // Inspect recent continuous discharge samples for stability and average power
        val latestSession = sessionSlices.lastOrNull().orEmpty()
        val recentDischargePowers = latestSession
            .filter { it.packCurrentA < -RUNTIME_MIN_CURRENT_A && abs(it.packPowerW) >= RUNTIME_MIN_POWER_W }
            .takeLast(20)
            .map { abs(it.packPowerW) }

        val avgDisW = recentDischargePowers.takeIf { it.size >= 2 }?.average()
        val isStable = if (recentDischargePowers.size >= 3 && avgDisW != null && avgDisW > 0.0) {
            val std = sqrt(recentDischargePowers.map { (it - avgDisW) * (it - avgDisW) }.average())
            (std / avgDisW) <= 0.35
        } else {
            recentDischargePowers.size >= 1
        }

        val currentRuntimeH = if (remWh != null && isDischargingNow && curP != null && isStable) {
            (remWh / curP).coerceAtMost(MAX_RUNTIME_HOURS_DISPLAY)
        } else null

        val avgRuntimeH = if (remWh != null && avgDisW != null && avgDisW >= RUNTIME_MIN_POWER_W) {
            (remWh / avgDisW).coerceAtMost(MAX_RUNTIME_HOURS_DISPLAY)
        } else null

        val currentNote = when {
            remWh == null -> "Unavailable — remaining energy unknown."
            !isDischargingNow -> "Load near zero or charging — runtime estimate suppressed."
            !isStable -> "Load is unstable — instantaneous runtime suppressed to avoid misleading values."
            else -> "Battery-side estimate at current load."
        }
        val avgNote = when {
            remWh == null -> "Unavailable — remaining energy unknown."
            avgDisW == null -> "Needs ≥2 active discharge samples in current session."
            else -> "Battery-side estimate from ${recentDischargePowers.size} recent discharge samples."
        }

        val trendPoints = if (remWh != null && latestSession.size >= 2) {
            latestSession
                .filter { it.packCurrentA < -RUNTIME_MIN_CURRENT_A && abs(it.packPowerW) >= RUNTIME_MIN_POWER_W }
                .takeLast(24)
                .map { s ->
                    RuntimeTrendPoint(
                        timestampMs = s.timestampMs,
                        estimatedHours = (remWh / abs(s.packPowerW)).coerceAtMost(MAX_RUNTIME_HOURS_DISPLAY)
                    )
                }
        } else emptyList()

        return RuntimeEstimationReport(
            estimatedRemainingWh = remWh,
            runtimeAtCurrentLoadHours = currentRuntimeH,
            runtimeAtRecentAvgLoadHours = avgRuntimeH,
            currentLoadPowerW = if (isDischargingNow) curP else null,
            recentAvgDischargePowerW = avgDisW,
            isCurrentLoadStable = isStable,
            currentLoadNote = currentNote,
            avgLoadNote = avgNote,
            inverterEfficiencyNote = "Battery-side only · Inverter efficiency is not sensor-reported and is excluded.",
            trendPoints = trendPoints,
            hasValidEstimate = currentRuntimeH != null || avgRuntimeH != null
        )
    }

    private fun buildQualityReport(
        telemetry: RemoteTelemetryFrame?,
        scan: RawScanResult,
        sessionSlices: List<List<TelemetryHistorySample>>,
        freshnessState: TelemetryFreshnessState,
        freshnessLabel: String,
        reportedSamplingHz: Double?,
        nowMs: Long
    ): TelemetryQualityReport {
        val lastTs = telemetry?.updatedAtMs?.takeIf { it > 0L }
        val lastAge = lastTs?.let { (nowMs - it).coerceAtLeast(0L) }
        val uploadLatency = if (telemetry != null && lastTs != null && telemetry.receivedAtLocalMs > 0L) {
            val delta = telemetry.receivedAtLocalMs - lastTs
            if (delta in 0L..600_000L) delta else null
        } else null

        val dts = ArrayList<Long>()
        for (session in sessionSlices) {
            for (i in 0 until session.size - 1) {
                val dt = session[i + 1].timestampMs - session[i].timestampMs
                if (dt > 0L && dt <= MAX_SESSION_GAP_MS) {
                    dts.add(dt)
                }
            }
        }
        val medianDtMs = if (dts.isNotEmpty()) {
            val sortedDts = dts.sorted()
            sortedDts[sortedDts.size / 2]
        } else null
        val measuredHz = medianDtMs?.takeIf { it > 0L }?.let { 1000.0 / it.toDouble() }
        val missingEst = if (medianDtMs != null && medianDtMs > 0L) {
            dts.sumOf { dt ->
                val ratio = dt.toDouble() / medianDtMs.toDouble()
                if (ratio.isFinite() && ratio >= 2.2) (ratio.roundToInt() - 1).coerceAtLeast(0) else 0
            }
        } else 0

        return TelemetryQualityReport(
            freshnessState = freshnessState,
            freshnessLabel = freshnessLabel,
            lastBmsUpdateMs = lastTs,
            lastBmsAgeMs = lastAge,
            reportedSamplingHz = reportedSamplingHz?.takeIf { it.isFinite() && it > 0.0 },
            measuredSamplingHz = measuredHz,
            rawSampleCount = scan.rawCount,
            deduplicatedSampleCount = scan.sortedUnique.size,
            duplicateRecordCount = scan.duplicateCount,
            outOfOrderRecordCount = scan.outOfOrderCount,
            sequenceResetCount = scan.sequenceResetCount,
            communicationGapCount = (sessionSlices.size - 1).coerceAtLeast(0),
            estimatedMissingSamples = missingEst,
            firebaseUploadLatencyMs = uploadLatency,
            sortingNote = "Sorted chronologically by timestampMs (never sequenceNumber). Sessions are separated across gaps > ${MAX_SESSION_GAP_MS / 60_000L} min."
        )
    }

    private fun buildSessionReports(
        sessionSlices: List<List<TelemetryHistorySample>>,
        rawHistory: List<TelemetryHistorySample>
    ): List<BatteryTelemetrySession> {
        if (sessionSlices.isEmpty()) return emptyList()
        // Pre-compute duplicate & out-of-order counts across all disjoint session windows in one pass.
        val sessionCount = sessionSlices.size
        val startTimes = LongArray(sessionCount) { sessionSlices[it].first().timestampMs }
        val endTimes = LongArray(sessionCount) { sessionSlices[it].last().timestampMs }
        val dupCounts = IntArray(sessionCount)
        val oooCounts = IntArray(sessionCount)
        val prevTsBySession = LongArray(sessionCount)
        val hasPrevBySession = BooleanArray(sessionCount)
        val seenTsBySession = Array<HashSet<Long>?>(sessionCount) { null }

        for (sample in rawHistory) {
            val ts = sample.timestampMs
            // Binary search for the unique disjoint session containing ts.
            var lo = 0
            var hi = sessionCount - 1
            var foundIdx = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                when {
                    ts < startTimes[mid] -> hi = mid - 1
                    ts > endTimes[mid] -> lo = mid + 1
                    else -> {
                        foundIdx = mid
                        break
                    }
                }
            }
            if (foundIdx >= 0) {
                if (hasPrevBySession[foundIdx] && ts < prevTsBySession[foundIdx]) {
                    oooCounts[foundIdx]++
                }
                prevTsBySession[foundIdx] = ts
                hasPrevBySession[foundIdx] = true
                val seen = seenTsBySession[foundIdx] ?: HashSet<Long>().also { seenTsBySession[foundIdx] = it }
                if (!seen.add(ts)) {
                    dupCounts[foundIdx]++
                }
            }
        }

        return sessionSlices.mapIndexed { idx, s ->
            val startMs = startTimes[idx]
            val endMs = endTimes[idx]
            val durationMs = (endMs - startMs).coerceAtLeast(0L)
            val voltages = s.mapNotNull { it.packVoltageV.takeIf { v -> v.isFinite() && v > 0.0 } }
            val currents = s.mapNotNull { it.packCurrentA.takeIf { c -> c.isFinite() } }
            val powers = s.mapNotNull { it.packPowerW.takeIf { p -> p.isFinite() } }
            val diffs = s.mapNotNull { it.cellDiffMv.takeIf { d -> d.isFinite() && d >= 0.0 } }

            var ahDis = 0.0
            var ahChg = 0.0
            var whDis = 0.0
            var whChg = 0.0
            var weightedDis = 0L
            var weightedChg = 0L
            for (i in 0 until s.size - 1) {
                val a = s[i]
                val b = s[i + 1]
                val dtMs = b.timestampMs - a.timestampMs
                if (dtMs <= 0L || dtMs > MAX_SESSION_GAP_MS) continue
                if (!a.packCurrentA.isFinite() || !b.packCurrentA.isFinite() ||
                    !a.packPowerW.isFinite() || !b.packPowerW.isFinite()
                ) continue
                val dtH = dtMs / MS_PER_HOUR
                val iMean = (a.packCurrentA + b.packCurrentA) / 2.0
                val iAbsMean = (abs(a.packCurrentA) + abs(b.packCurrentA)) / 2.0
                val pAbsMean = (abs(a.packPowerW) + abs(b.packPowerW)) / 2.0
                when {
                    iMean < -CURRENT_IDLE_DEADBAND_A -> {
                        ahDis += iAbsMean * dtH
                        whDis += pAbsMean * dtH
                        weightedDis += dtMs
                    }
                    iMean > CURRENT_IDLE_DEADBAND_A -> {
                        ahChg += iAbsMean * dtH
                        whChg += pAbsMean * dtH
                        weightedChg += dtMs
                    }
                }
            }

            val dupInWindow = dupCounts[idx]
            val oooInWindow = oooCounts[idx]

            val dominant = when {
                weightedDis > weightedChg && weightedDis > 0L -> EnergyFlowState.DISCHARGING
                weightedChg > weightedDis && weightedChg > 0L -> EnergyFlowState.CHARGING
                else -> EnergyFlowState.IDLE
            }
            val dataQuality = when {
                s.size >= 10 && dupInWindow == 0 && oooInWindow == 0 -> SessionDataQuality.GOOD
                s.size >= 4 -> SessionDataQuality.FAIR
                else -> SessionDataQuality.LIMITED
            }

            BatteryTelemetrySession(
                sessionIndex = idx + 1,
                startMs = startMs,
                endMs = endMs,
                durationMs = durationMs,
                sampleCount = s.size,
                startSocPercent = s.first().socPercent.takeIf { it.isFinite() },
                endSocPercent = s.last().socPercent.takeIf { it.isFinite() },
                startVoltageV = s.first().packVoltageV.takeIf { it.isFinite() && it > 0.0 },
                endVoltageV = s.last().packVoltageV.takeIf { it.isFinite() && it > 0.0 },
                minVoltageV = voltages.minOrNull(),
                maxVoltageV = voltages.maxOrNull(),
                avgCurrentA = currents.takeIf { it.isNotEmpty() }?.map { abs(it) }?.average(),
                maxCurrentA = currents.takeIf { it.isNotEmpty() }?.maxOfOrNull { abs(it) },
                avgPowerW = powers.takeIf { it.isNotEmpty() }?.map { abs(it) }?.average(),
                maxPowerW = powers.takeIf { it.isNotEmpty() }?.maxOfOrNull { abs(it) },
                ahConsumed = ahDis,
                ahCharged = ahChg,
                whConsumed = whDis,
                whCharged = whChg,
                maxCellDiffMv = diffs.maxOrNull(),
                dominantState = dominant,
                duplicateCount = dupInWindow,
                outOfOrderCount = oooInWindow,
                dataQuality = dataQuality
            )
        }.reversed() // Newest session first
    }

    private fun buildAnalyticsAlerts(
        telemetry: RemoteTelemetryFrame?,
        thresholds: BmsProtectionThresholds,
        maxChargeCurrentA: Double?,
        maxDischargeCurrentA: Double?,
        voltageSag: VoltageSagReport,
        cells: IndividualCellAnalyticsReport,
        socCapacity: SocCapacityReport,
        quality: TelemetryQualityReport,
        freshnessState: TelemetryFreshnessState
    ): List<BatteryAnalyticsAlert> {
        val alerts = ArrayList<BatteryAnalyticsAlert>()

        // 1. Stale telemetry / communication interruptions
        if (freshnessState == TelemetryFreshnessState.STALE) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.WARNING,
                    category = "Telemetry",
                    title = "Stale Telemetry Stream",
                    detail = "Live updates delayed (${quality.freshnessLabel}). Analytics paused on last verified packet.",
                    sourceLabel = "Freshness monitor"
                )
            )
        } else if (freshnessState == TelemetryFreshnessState.DISCONNECTED) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.WARNING,
                    category = "Telemetry",
                    title = "Telemetry Disconnected",
                    detail = "Gateway or BMS link is offline. Displayed analytics reflect cached history only.",
                    sourceLabel = "Freshness monitor"
                )
            )
        }
        if (quality.communicationGapCount > 0) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.INFO,
                    category = "Telemetry",
                    title = "Communication Gap(s) Detected",
                    detail = "${quality.communicationGapCount} gap(s) > ${MAX_SESSION_GAP_MS / 60_000L} min detected. Sessions are split to prevent false interpolation.",
                    sourceLabel = "History analyzer"
                )
            )
        }

        // 2. Voltage sag advisory (observed resting -> loaded difference)
        if (voltageSag.hasMeasurement && (voltageSag.voltageDropPercent ?: 0.0) >= 5.0) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.INFO,
                    category = "Voltage Sag",
                    title = "Elevated Loaded Voltage Drop",
                    detail = String.format(
                        Locale.US,
                        "Observed %.2f V sag (%.1f%%) at %.1f A. Apparent resistance is an estimate including wiring, MOSFETs, and polarization.",
                        voltageSag.voltageDropV,
                        voltageSag.voltageDropPercent,
                        voltageSag.loadCurrentA
                    ),
                    sourceLabel = "Analytics advisory"
                )
            )
        }
        if (voltageSag.hasMeasurement && voltageSag.recoveryPercent != null && voltageSag.recoveryPercent < 50.0) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.INFO,
                    category = "Voltage Sag",
                    title = "Slow / Partial Voltage Recovery",
                    detail = String.format(
                        Locale.US,
                        "Post-load recovery reached %.0f%% of the observed sag within the same session (may reflect polarization or ongoing depletion).",
                        voltageSag.recoveryPercent
                    ),
                    sourceLabel = "Analytics advisory"
                )
            )
        }

        // 3. Cell voltage limits (strictly from active BMS configuration)
        val ovp = thresholds.cellOvpV
        val uvp = thresholds.cellUvpV
        val trigDiffMv = thresholds.balanceTriggerDiffV?.times(1000.0)
        if (cells.hasData) {
            if (ovp != null && cells.highestVoltageV != null && cells.highestVoltageV >= ovp) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Cell Voltage",
                        title = "Cell Overvoltage Limit Reached",
                        detail = String.format(
                            Locale.US,
                            "Cell %d (%.3f V) is at or above BMS OVP (%.3f V).",
                            cells.highestCellNumber, cells.highestVoltageV, ovp
                        ),
                        sourceLabel = "BMS config: cell_ovp"
                    )
                )
            }
            if (uvp != null && cells.lowestVoltageV != null && cells.lowestVoltageV <= uvp) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Cell Voltage",
                        title = "Cell Undervoltage Limit Reached",
                        detail = String.format(
                            Locale.US,
                            "Cell %d (%.3f V) is at or below BMS UVP (%.3f V).",
                            cells.lowestCellNumber, cells.lowestVoltageV, uvp
                        ),
                        sourceLabel = "BMS config: cell_uvp"
                    )
                )
            }
            if (trigDiffMv != null && cells.cellDiffMv != null && cells.cellDiffMv >= trigDiffMv * 2.0) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.WARNING,
                        category = "Cell Balance",
                        title = "High Cell Voltage Difference",
                        detail = String.format(
                            Locale.US,
                            "Live spread %.0f mV exceeds 2× configured balance trigger (%.0f mV).",
                            cells.cellDiffMv, trigDiffMv
                        ),
                        sourceLabel = "BMS config: balance_trigger_diff"
                    )
                )
            }
        }

        // 4. Abnormal current (strictly from active BMS current limits)
        val curA = telemetry?.packCurrentA?.takeIf { it.isFinite() }
        if (curA != null) {
            if (maxChargeCurrentA != null && curA > maxChargeCurrentA) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Current",
                        title = "Charge Current Above BMS Limit",
                        detail = String.format(Locale.US, "Live +%.1f A exceeds cont_charge_current (%.1f A).", curA, maxChargeCurrentA),
                        sourceLabel = "BMS config: cont_charge_current"
                    )
                )
            }
            if (maxDischargeCurrentA != null && curA < -maxDischargeCurrentA) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Current",
                        title = "Discharge Current Above BMS Limit",
                        detail = String.format(Locale.US, "Live %.1f A exceeds cont_discharge_current (%.1f A).", abs(curA), maxDischargeCurrentA),
                        sourceLabel = "BMS config: cont_discharge_current"
                    )
                )
            }
        }

        // 5. Unexpected SOC jumps
        if (socCapacity.unexpectedSocJumpCount > 0) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.WARNING,
                    category = "SOC",
                    title = "Unexpected SOC Jump(s)",
                    detail = "${socCapacity.unexpectedSocJumpCount} rapid SOC step(s) differed from integrated Ah beyond rounding margin.",
                    sourceLabel = "SOC consistency check"
                )
            )
        }

        // 6. Genuine temperature alerts (ONLY when both sensor data and BMS OTP/UTP limits exist)
        val isCharging = curA != null && curA > CURRENT_IDLE_DEADBAND_A
        val isDischarging = curA != null && curA < -CURRENT_IDLE_DEADBAND_A
        val probeTemps = listOfNotNull(
            telemetry?.batteryTemp1C?.takeIf { it.isFinite() }?.let { "Battery T1" to it },
            telemetry?.batteryTemp2C?.takeIf { it.isFinite() }?.let { "Battery T2" to it }
        )
        for ((label, tempC) in probeTemps) {
            if (isCharging && thresholds.chargeOtpC != null && tempC >= thresholds.chargeOtpC) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Temperature",
                        title = "$label Charge Over-Temp",
                        detail = String.format(Locale.US, "%.1f°C meets/exceeds charge_otp (%.1f°C).", tempC, thresholds.chargeOtpC),
                        sourceLabel = "BMS config: charge_otp"
                    )
                )
            }
            if (isCharging && thresholds.chargeUtpC != null && tempC <= thresholds.chargeUtpC) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Temperature",
                        title = "$label Charge Under-Temp",
                        detail = String.format(Locale.US, "%.1f°C is at/below charge_utp (%.1f°C).", tempC, thresholds.chargeUtpC),
                        sourceLabel = "BMS config: charge_utp"
                    )
                )
            }
            if (isDischarging && thresholds.dischargeOtpC != null && tempC >= thresholds.dischargeOtpC) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Temperature",
                        title = "$label Discharge Over-Temp",
                        detail = String.format(Locale.US, "%.1f°C meets/exceeds discharge_otp (%.1f°C).", tempC, thresholds.dischargeOtpC),
                        sourceLabel = "BMS config: discharge_otp"
                    )
                )
            }
            if (isDischarging && thresholds.dischargeUtpC != null && tempC <= thresholds.dischargeUtpC) {
                alerts.add(
                    BatteryAnalyticsAlert(
                        severity = AnalyticsAlertSeverity.CRITICAL,
                        category = "Temperature",
                        title = "$label Discharge Under-Temp",
                        detail = String.format(Locale.US, "%.1f°C is at/below discharge_utp (%.1f°C).", tempC, thresholds.dischargeUtpC),
                        sourceLabel = "BMS config: discharge_utp"
                    )
                )
            }
        }
        val mosTemp = telemetry?.mosfetTempC?.takeIf { it.isFinite() }
        if (mosTemp != null && thresholds.mosfetOtpC != null && mosTemp >= thresholds.mosfetOtpC) {
            alerts.add(
                BatteryAnalyticsAlert(
                    severity = AnalyticsAlertSeverity.CRITICAL,
                    category = "Temperature",
                    title = "MOSFET Over-Temperature",
                    detail = String.format(Locale.US, "%.1f°C meets/exceeds mosfet_otp (%.1f°C).", mosTemp, thresholds.mosfetOtpC),
                    sourceLabel = "BMS config: mosfet_otp"
                )
            )
        }

        return alerts.sortedByDescending { it.severity.ordinal }
    }

    private fun resolveConfiguredCapacityAh(
        config: RemoteActiveConfig?,
        telemetry: RemoteTelemetryFrame?
    ): Double? {
        return config?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
            ?: parseConfigDouble(config, "battery_capacity")?.takeIf { it > 0.0 }
            ?: telemetry?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun parseConfigDouble(config: RemoteActiveConfig?, key: String): Double? {
        val raw = config?.parameters?.get(key)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return raw.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun formatEnergy(wh: Double): String {
        val absWh = abs(wh)
        return if (absWh >= 1000.0) {
            String.format(Locale.US, "%.3f kWh", wh / 1000.0)
        } else {
            String.format(Locale.US, "%.1f Wh", wh)
        }
    }

    fun formatRuntimeHours(hours: Double?): String {
        if (hours == null || !hours.isFinite() || hours <= 0.0) return "--"
        if (hours >= MAX_RUNTIME_HOURS_DISPLAY) return "> 10d"
        val totalMins = (hours * 60.0).roundToInt()
        val h = totalMins / 60
        val m = totalMins % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0s"
        val sec = ms / 1000L
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return when {
            h > 0L -> "${h}h ${m}m"
            m > 0L -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }
}
