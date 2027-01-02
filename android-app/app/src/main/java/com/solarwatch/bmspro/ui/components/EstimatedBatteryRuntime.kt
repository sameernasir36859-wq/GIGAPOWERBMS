package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteActiveConfig
import com.solarwatch.bmspro.sync.RemoteGatewayDevice
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Operating status for the Overview Estimated Battery Runtime card.
 */
enum class EstimatedRuntimeStatus(
    val badgeText: String,
    val defaultMessage: String
) {
    DISCHARGING_ESTIMATE("ESTIMATE", "Estimate only — not guaranteed runtime"),
    DISCHARGING_UNAVAILABLE("ESTIMATE", "Estimate unavailable"),
    CHARGING("CHARGING", "Charging — runtime unavailable"),
    IDLE("STANDBY", "Standby — runtime unavailable"),
    STALE("STALE", "Telemetry stale"),
    OFFLINE("OFFLINE", "Battery disconnected"),
    WAITING("WAIT", "Waiting for telemetry")
}

/**
 * Immutable display state derived strictly from genuine JK BMS telemetry,
 * configured battery capacity, and recent non-stale discharge samples.
 */
data class EstimatedBatteryRuntimeState(
    val status: EstimatedRuntimeStatus,
    val primaryText: String,
    val secondaryText: String,
    val detailLine: String?,
    val estimatedHours: Double?,
    val remainingAh: Double?,
    val remainingEnergyWh: Double?,
    val configuredCapacityAh: Double?,
    val avgDischargeCurrentA: Double?,
    val avgDischargePowerW: Double?,
    val sampleCountUsed: Int,
    val usesRollingAverage: Boolean
) {
    val hasEstimate: Boolean
        get() = status == EstimatedRuntimeStatus.DISCHARGING_ESTIMATE &&
            estimatedHours != null &&
            estimatedHours.isFinite() &&
            estimatedHours > 0.0
}

/**
 * Pure-JVM calculator for the Overview Estimated Battery Runtime card.
 *
 * Integrity & safety guarantees:
 * - Zero hardcoded battery capacity fallback; reads configured Ah from [RemoteActiveConfig],
 *   `parameters["battery_capacity"]`, [RemoteTelemetryFrame], or [RemoteGatewayDevice].
 * - Rejects NaN, infinity, negative capacity, out-of-range SOC, division by zero, and stale samples.
 * - Never computes discharge runtime from charging or idle current.
 * - Uses a time-weighted rolling average of genuine recent discharge samples within
 *   [RECENT_DISCHARGE_WINDOW_MS] to prevent noisy jumping.
 */
object EstimatedBatteryRuntimeEvaluator {
    const val DEFAULT_DEADBAND_A = DEFAULT_ENERGY_FLOW_DEADBAND_A
    const val MIN_RELIABLE_DISCHARGE_A = 0.30
    const val MIN_RELIABLE_DISCHARGE_W = 5.0
    const val MAX_REALISTIC_RUNTIME_HOURS = 240.0 // 10 days
    const val RECENT_DISCHARGE_WINDOW_MS = 10L * 60L * 1000L // 10 minutes
    const val MAX_CONTINUOUS_SAMPLE_GAP_MS = 2L * 60L * 1000L // 2 minutes
    const val MAX_FUTURE_SKEW_MS = 30_000L

    fun evaluate(
        telemetry: RemoteTelemetryFrame?,
        gatewayOnline: Boolean,
        freshnessState: TelemetryFreshnessState,
        activeConfig: RemoteActiveConfig? = null,
        selectedDevice: RemoteGatewayDevice? = null,
        historySamples: List<TelemetryHistorySample> = emptyList(),
        nowMs: Long = telemetry?.updatedAtMs ?: 0L,
        deadbandA: Double = DEFAULT_DEADBAND_A,
        minReliableDischargeA: Double = MIN_RELIABLE_DISCHARGE_A
    ): EstimatedBatteryRuntimeState {
        val safeDeadband = if (deadbandA.isFinite() && deadbandA >= 0.0) deadbandA else DEFAULT_DEADBAND_A
        val safeMinDischargeA = if (minReliableDischargeA.isFinite() && minReliableDischargeA > 0.0) {
            minReliableDischargeA
        } else {
            MIN_RELIABLE_DISCHARGE_A
        }

        // 1. Offline / Disconnected
        if (!gatewayOnline || freshnessState == TelemetryFreshnessState.DISCONNECTED) {
            return unavailableState(
                status = EstimatedRuntimeStatus.OFFLINE,
                primaryText = "Battery disconnected",
                secondaryText = "Estimate unavailable until gateway reconnects"
            )
        }

        // 2. Waiting / Missing telemetry / Invalid current
        if (telemetry == null || freshnessState == TelemetryFreshnessState.WAITING || !telemetry.packCurrentA.isFinite()) {
            return unavailableState(
                status = EstimatedRuntimeStatus.WAITING,
                primaryText = "Waiting for telemetry",
                secondaryText = "Awaiting live JK BMS discharge readings"
            )
        }

        // 3. Stale telemetry — never treat stale packets as active live runtime
        if (freshnessState == TelemetryFreshnessState.STALE) {
            return unavailableState(
                status = EstimatedRuntimeStatus.STALE,
                primaryText = "Telemetry stale",
                secondaryText = "Estimate paused until fresh BMS telemetry arrives"
            )
        }

        // 4. Charging — never compute remaining discharge runtime from charging current
        val liveCurrentA = telemetry.packCurrentA
        if (liveCurrentA > safeDeadband) {
            return unavailableState(
                status = EstimatedRuntimeStatus.CHARGING,
                primaryText = "Charging — runtime unavailable",
                secondaryText = "Runtime is estimated only while discharging"
            )
        }

        // 5. Idle / Standby within deadband
        if (abs(liveCurrentA) <= safeDeadband) {
            return unavailableState(
                status = EstimatedRuntimeStatus.IDLE,
                primaryText = "Standby — runtime unavailable",
                secondaryText = "Minimal load within ±${String.format(Locale.US, "%.2f", safeDeadband)} A deadband"
            )
        }

        // 6. Active Discharging — validate configured capacity & SOC
        val configuredCapacityAh = resolveConfiguredCapacityAh(
            activeConfig = activeConfig,
            telemetry = telemetry,
            selectedDevice = selectedDevice
        )
        if (configuredCapacityAh == null) {
            return unavailableState(
                status = EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE,
                primaryText = "Capacity not configured",
                secondaryText = "Configure nominal battery capacity (Ah) for estimate"
            )
        }

        val socPercent = telemetry.socPercent.takeIf { it.isFinite() && it in 0.0..100.0 }
        if (socPercent == null) {
            return unavailableState(
                status = EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE,
                primaryText = "SOC unavailable",
                secondaryText = "Valid BMS state of charge (0–100%) required",
                configuredCapacityAh = configuredCapacityAh
            )
        }

        val remainingAh = (configuredCapacityAh * socPercent / 100.0).takeIf { it.isFinite() && it >= 0.0 }
        if (remainingAh == null) {
            return unavailableState(
                status = EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE,
                primaryText = "Estimate unavailable",
                secondaryText = "Invalid remaining capacity calculation",
                configuredCapacityAh = configuredCapacityAh
            )
        }

        if (socPercent <= 0.0 || remainingAh <= 0.0) {
            return EstimatedBatteryRuntimeState(
                status = EstimatedRuntimeStatus.DISCHARGING_ESTIMATE,
                primaryText = "00h 00m",
                secondaryText = "Estimate only — battery at 0% SOC",
                detailLine = "Rem. 0.0 Ah · ${formatCapacity(configuredCapacityAh)} cfg",
                estimatedHours = 0.0,
                remainingAh = 0.0,
                remainingEnergyWh = 0.0,
                configuredCapacityAh = configuredCapacityAh,
                avgDischargeCurrentA = abs(liveCurrentA),
                avgDischargePowerW = resolveLiveDischargePowerW(telemetry),
                sampleCountUsed = 1,
                usesRollingAverage = false
            )
        }

        val liveVoltageV = telemetry.packVoltageV.takeIf { it.isFinite() && it > 0.0 }
        val remainingEnergyWh = liveVoltageV?.let { v ->
            (remainingAh * v).takeIf { it.isFinite() && it >= 0.0 }
        }

        // 7. Compute stable rolling average from recent, non-stale, active discharge samples
        val referenceNowMs = if (nowMs > 0L) nowMs else (telemetry.updatedAtMs ?: 0L)
        val rollingStats = computeRecentDischargeStats(
            samples = historySamples,
            nowMs = referenceNowMs,
            deadbandA = safeDeadband
        )

        val liveDischargeA = abs(liveCurrentA)
        val liveDischargeW = resolveLiveDischargePowerW(telemetry)

        val effectiveCurrentA = rollingStats.avgCurrentA ?: liveDischargeA
        val effectivePowerW = rollingStats.avgPowerW ?: liveDischargeW
        val usesRolling = rollingStats.sampleCount >= 2

        // Guard against division by zero & unrealistic very-low-load estimates
        if (!effectiveCurrentA.isFinite() || effectiveCurrentA < safeMinDischargeA) {
            return unavailableState(
                status = EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE,
                primaryText = "Load too low for estimate",
                secondaryText = "Active discharge below ${String.format(Locale.US, "%.2f", safeMinDischargeA)} A threshold",
                remainingAh = remainingAh,
                remainingEnergyWh = remainingEnergyWh,
                configuredCapacityAh = configuredCapacityAh,
                avgDischargeCurrentA = effectiveCurrentA.takeIf { it.isFinite() && it >= 0.0 }
            )
        }

        // Prefer energy-based calculation when reliable voltage & discharge power are available;
        // otherwise compute directly from Remaining Ah / Average discharge current.
        val usePowerBasis = remainingEnergyWh != null &&
            effectivePowerW != null &&
            effectivePowerW.isFinite() &&
            effectivePowerW >= MIN_RELIABLE_DISCHARGE_W

        val rawHours = if (usePowerBasis && remainingEnergyWh != null && effectivePowerW != null) {
            remainingEnergyWh / effectivePowerW
        } else {
            remainingAh / effectiveCurrentA
        }

        if (!rawHours.isFinite() || rawHours <= 0.0 || rawHours > MAX_REALISTIC_RUNTIME_HOURS) {
            val isTooLong = rawHours.isFinite() && rawHours > MAX_REALISTIC_RUNTIME_HOURS
            return unavailableState(
                status = EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE,
                primaryText = if (isTooLong) "Load too low for estimate" else "Estimate unavailable",
                secondaryText = if (isTooLong) {
                    "Exceeds 10-day reliable estimate ceiling"
                } else {
                    "Invalid discharge telemetry values"
                },
                remainingAh = remainingAh,
                remainingEnergyWh = remainingEnergyWh,
                configuredCapacityAh = configuredCapacityAh,
                avgDischargeCurrentA = effectiveCurrentA
            )
        }

        val basisLabel = when {
            usesRolling && usePowerBasis -> "Rolling avg (${rollingStats.sampleCount} pts)"
            usesRolling -> "Rolling avg (${rollingStats.sampleCount} pts)"
            else -> "Live discharge reading"
        }
        val detail = if (usePowerBasis && remainingEnergyWh != null && effectivePowerW != null) {
            val remEnergyText = if (remainingEnergyWh >= 1000.0) {
                String.format(Locale.US, "%.2f kWh", remainingEnergyWh / 1000.0)
            } else {
                String.format(Locale.US, "%.0f Wh", remainingEnergyWh)
            }
            val avgPText = "${effectivePowerW.roundToInt()} W"
            "Rem. $remEnergyText · Avg $avgPText · ${formatCapacity(configuredCapacityAh)} cfg"
        } else {
            val remAhText = String.format(Locale.US, "%.1f Ah", remainingAh)
            val avgAText = String.format(Locale.US, "%.1f A", effectiveCurrentA)
            "Rem. $remAhText · Avg $avgAText · ${formatCapacity(configuredCapacityAh)} cfg"
        }

        return EstimatedBatteryRuntimeState(
            status = EstimatedRuntimeStatus.DISCHARGING_ESTIMATE,
            primaryText = formatRuntimeHHMM(rawHours),
            secondaryText = "Estimate only — not guaranteed · $basisLabel",
            detailLine = detail,
            estimatedHours = rawHours,
            remainingAh = remainingAh,
            remainingEnergyWh = remainingEnergyWh,
            configuredCapacityAh = configuredCapacityAh,
            avgDischargeCurrentA = effectiveCurrentA,
            avgDischargePowerW = effectivePowerW,
            sampleCountUsed = if (usesRolling) rollingStats.sampleCount else 1,
            usesRollingAverage = usesRolling
        )
    }

    /**
     * Resolves configured nominal battery capacity (Ah) strictly from existing app models.
     * Never returns a hardcoded fallback value.
     */
    fun resolveConfiguredCapacityAh(
        activeConfig: RemoteActiveConfig?,
        telemetry: RemoteTelemetryFrame?,
        selectedDevice: RemoteGatewayDevice? = null
    ): Double? {
        val paramCap = activeConfig?.parameters?.get("battery_capacity")
            ?.trim()
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0.0 }
        return activeConfig?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
            ?: paramCap
            ?: telemetry?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
            ?: selectedDevice?.nominalCapacityAh?.takeIf { it.isFinite() && it > 0.0 }
    }

    /**
     * Formats duration hours as `HHh MMm` (e.g., `05h 35m`) using safe Kotlin templates.
     */
    fun formatRuntimeHHMM(hours: Double?): String {
        if (hours == null || !hours.isFinite() || hours < 0.0) return "--"
        if (hours == 0.0) return "00h 00m"
        val totalMinutes = (hours * 60.0).roundToInt().coerceAtLeast(1)
        val hh = (totalMinutes / 60).toString().padStart(2, '0')
        val mm = (totalMinutes % 60).toString().padStart(2, '0')
        return "${hh}h ${mm}m"
    }

    private fun resolveLiveDischargePowerW(telemetry: RemoteTelemetryFrame): Double? {
        if (telemetry.packPowerW.isFinite() && abs(telemetry.packPowerW) > 0.0) {
            return abs(telemetry.packPowerW)
        }
        val v = telemetry.packVoltageV
        val i = telemetry.packCurrentA
        if (v.isFinite() && v > 0.0 && i.isFinite()) {
            val p = abs(v * i)
            if (p.isFinite() && p > 0.0) return p
        }
        return null
    }

    private data class RollingDischargeStats(
        val avgCurrentA: Double?,
        val avgPowerW: Double?,
        val sampleCount: Int
    )

    private fun computeRecentDischargeStats(
        samples: List<TelemetryHistorySample>,
        nowMs: Long,
        deadbandA: Double
    ): RollingDischargeStats {
        if (samples.isEmpty() || nowMs <= 0L) {
            return RollingDischargeStats(null, null, 0)
        }
        val cutoffMs = nowMs - RECENT_DISCHARGE_WINDOW_MS
        val recentDischarging = samples
            .asSequence()
            .filter { s ->
                s.timestampMs in cutoffMs..(nowMs + MAX_FUTURE_SKEW_MS) &&
                    s.packCurrentA.isFinite() &&
                    s.packCurrentA < -deadbandA
            }
            .sortedBy { it.timestampMs }
            .toList()

        if (recentDischarging.isEmpty()) {
            return RollingDischargeStats(null, null, 0)
        }

        // Prefer elapsed-time-weighted average across continuous discharge intervals.
        var currentWeightedSum = 0.0
        var currentDtMs = 0L
        var powerWeightedSum = 0.0
        var powerDtMs = 0L
        var usedIntervalCount = 0

        for (idx in 0 until recentDischarging.size - 1) {
            val a = recentDischarging[idx]
            val b = recentDischarging[idx + 1]
            val dtMs = b.timestampMs - a.timestampMs
            if (dtMs <= 0L || dtMs > MAX_CONTINUOUS_SAMPLE_GAP_MS) continue

            val avgAbsA = (abs(a.packCurrentA) + abs(b.packCurrentA)) / 2.0
            if (avgAbsA.isFinite() && avgAbsA > deadbandA) {
                currentWeightedSum += avgAbsA * dtMs.toDouble()
                currentDtMs += dtMs
                usedIntervalCount++
            }

            val pA = sampleDischargePowerW(a)
            val pB = sampleDischargePowerW(b)
            if (pA != null && pB != null) {
                val avgW = (pA + pB) / 2.0
                if (avgW.isFinite() && avgW > 0.0) {
                    powerWeightedSum += avgW * dtMs.toDouble()
                    powerDtMs += dtMs
                }
            }
        }

        if (currentDtMs > 0L && usedIntervalCount > 0) {
            val avgA = (currentWeightedSum / currentDtMs.toDouble()).takeIf { it.isFinite() && it > 0.0 }
            val avgW = if (powerDtMs > 0L) {
                (powerWeightedSum / powerDtMs.toDouble()).takeIf { it.isFinite() && it > 0.0 }
            } else null
            return RollingDischargeStats(
                avgCurrentA = avgA,
                avgPowerW = avgW,
                sampleCount = recentDischarging.size
            )
        }

        // Fallback to simple arithmetic mean of non-stale recent discharge samples if gaps prevented pairing.
        if (recentDischarging.size >= 2) {
            val meanA = recentDischarging.map { abs(it.packCurrentA) }.average()
                .takeIf { it.isFinite() && it > 0.0 }
            val powerValues = recentDischarging.mapNotNull(::sampleDischargePowerW)
            val meanW = if (powerValues.size >= 2) {
                powerValues.average().takeIf { it.isFinite() && it > 0.0 }
            } else null
            return RollingDischargeStats(
                avgCurrentA = meanA,
                avgPowerW = meanW,
                sampleCount = recentDischarging.size
            )
        }

        return RollingDischargeStats(null, null, 0)
    }

    private fun sampleDischargePowerW(sample: TelemetryHistorySample): Double? {
        val raw = when {
            sample.packPowerW.isFinite() && abs(sample.packPowerW) > 0.0 -> abs(sample.packPowerW)
            sample.packVoltageV.isFinite() && sample.packVoltageV > 0.0 && sample.packCurrentA.isFinite() ->
                abs(sample.packVoltageV * sample.packCurrentA)
            else -> return null
        }
        return raw.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun formatCapacity(capacityAh: Double): String {
        val rounded = capacityAh.roundToInt()
        return if (abs(capacityAh - rounded.toDouble()) < 0.05) {
            "$rounded Ah"
        } else {
            String.format(Locale.US, "%.1f Ah", capacityAh)
        }
    }

    private fun unavailableState(
        status: EstimatedRuntimeStatus,
        primaryText: String,
        secondaryText: String,
        remainingAh: Double? = null,
        remainingEnergyWh: Double? = null,
        configuredCapacityAh: Double? = null,
        avgDischargeCurrentA: Double? = null
    ) = EstimatedBatteryRuntimeState(
        status = status,
        primaryText = primaryText,
        secondaryText = secondaryText,
        detailLine = null,
        estimatedHours = null,
        remainingAh = remainingAh,
        remainingEnergyWh = remainingEnergyWh,
        configuredCapacityAh = configuredCapacityAh,
        avgDischargeCurrentA = avgDischargeCurrentA,
        avgDischargePowerW = null,
        sampleCountUsed = 0,
        usesRollingAverage = false
    )
}
