package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteActiveConfig
import com.solarwatch.bmspro.sync.RemoteGatewayHealth
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Deterministic pure-JVM unit tests for [BatteryIntelligenceEngine] covering Sections A, B, and E.
 */
class BatteryIntelligenceEngineTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val baseNowMs: Long = Calendar.getInstance(utc).apply {
        set(2026, Calendar.MAY, 15, 14, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun gatewayOnline() = RemoteGatewayHealth(
        isOnline = true,
        label = "GATEWAY ONLINE",
        heartbeatAgeSec = 2.0,
        bmsLinkLabel = "BMS CONNECTED",
        isBmsConnected = true
    )

    private fun gatewayOffline() = RemoteGatewayHealth(
        isOnline = false,
        label = "GATEWAY OFFLINE",
        heartbeatAgeSec = 180.0,
        bmsLinkLabel = "BMS DISCONNECTED",
        isBmsConnected = false
    )

    private fun frame(
        soc: Double = 70.0,
        soh: Double? = null,
        voltageV: Double = 25.6,
        currentA: Double = -10.0,
        powerW: Double = -256.0,
        remAh: Double? = 70.0,
        nomAh: Double? = 100.0,
        cycles: Long? = 42L,
        cellVoltages: List<Double> = List(8) { voltageV / 8.0 }
    ) = RemoteTelemetryFrame(
        deviceId = "dev_test",
        ownerUid = "uid_test",
        sourceMode = "BLE",
        socPercent = soc,
        sohPercent = soh,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        remainingCapacityAh = remAh,
        nominalCapacityAh = nomAh,
        cycleCount = cycles,
        mosfetTempC = 32.0,
        batteryTemp1C = 28.5,
        batteryTemp2C = 28.0,
        cellAvgV = cellVoltages.takeIf { it.isNotEmpty() }?.average(),
        cellMaxV = cellVoltages.maxOrNull(),
        cellMinV = cellVoltages.minOrNull(),
        cellDiffMv = 5.0,
        balancingCurrentA = 0.0,
        chargeMosfetOn = true,
        dischargeMosfetOn = true,
        balancerEnabled = false,
        isBalancingActive = false,
        alarmCount = 0,
        cellVoltagesV = cellVoltages,
        updatedAtMs = baseNowMs,
        receivedAtLocalMs = baseNowMs,
        source = "rtdb"
    )

    private fun config(
        chemistry: String = "LiFePO4",
        cellCount: Int = 8,
        nominalCapacityAh: Double? = 100.0
    ) = RemoteActiveConfig(
        deviceId = "dev_test",
        chemistry = chemistry,
        cellCount = cellCount,
        nominalCapacityAh = nominalCapacityAh,
        parameters = emptyMap(),
        updatedAtMs = baseNowMs,
        source = "rtdb"
    )

    private fun sample(
        timestampMs: Long,
        soc: Double = 70.0,
        voltageV: Double = 25.6,
        currentA: Double = -10.0,
        powerW: Double = voltageV * currentA,
        seq: Long = timestampMs
    ) = TelemetryHistorySample(
        timestampMs = timestampMs,
        sequenceNumber = seq,
        socPercent = soc,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        cellDiffMv = 5.0,
        cellVoltagesV = List(8) { voltageV / 8.0 }
    )

    // 1. Remaining energy calculation (BMS-reported Ah vs SOC-derived Ah, nominal vs live voltage)
    @Test
    fun remainingEnergyUsesNominalVoltageAndDistinguishesBmsVsDerivedAh() {
        val reported = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 60.0, voltageV = 26.8, currentA = -10.0, remAh = 64.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(chemistry = "LiFePO4", cellCount = 8, nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals("BMS reported", reported.overview.remainingCapacityBasis)
        assertEquals(64.0, reported.overview.remainingCapacityAh!!, 1e-6)
        assertEquals(25.6, reported.overview.nominalPackVoltageV!!, 1e-6)
        assertEquals(64.0 * 25.6, reported.overview.runtimePrediction.remainingEnergyWh!!, 1e-3)
        assertEquals(64.0 * 26.8, reported.overview.runtimePrediction.liveVoltageEnergyWh!!, 1e-3)
        assertEquals((64.0 - 20.0) * 25.6, reported.overview.runtimePrediction.usableRemainingEnergyWh!!, 1e-3)

        val derived = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 60.0, voltageV = 26.4, currentA = -10.0, remAh = null, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(chemistry = "LiFePO4", cellCount = 8, nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertTrue(derived.overview.remainingCapacityBasis.contains("EST"))
        assertEquals(60.0, derived.overview.remainingCapacityAh!!, 1e-6)
        assertEquals(60.0 * 25.6, derived.overview.runtimePrediction.remainingEnergyWh!!, 1e-3)
    }

    // 2. Runtime calculation (24V 100Ah LFP example AND non-hardcoded 48V 280Ah pack)
    @Test
    fun runtimePredictionScalesDynamicallyAcrossPackConfigurations() {
        // 24V (8S LFP = 25.6V nominal) 100Ah @ 50% SOC, discharging at -10A (256W live)
        val lfp24 = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 50.0, voltageV = 25.6, currentA = -10.0, powerW = -256.0, remAh = 50.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(chemistry = "LiFePO4", cellCount = 8, nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        ).overview.runtimePrediction

        assertEquals(RuntimePredictionStatus.READY, lfp24.status)
        assertEquals(5.0, lfp24.estimatedDepletionRuntimeHours!!, 1e-3) // 1280Wh / 256W = 5.0h
        assertEquals(3.0, lfp24.estimatedLowSocRuntimeHours!!, 1e-3)   // 768Wh / 256W = 3.0h
        val higher24 = lfp24.scenarios.first { it.id == "higher" }
        assertEquals(256.0 * 1.5, higher24.loadPowerW!!, 1e-3)
        assertEquals(1280.0 / (256.0 * 1.5), higher24.runtimeToDepletionHours!!, 1e-3)

        // 48V (16S LFP = 51.2V nominal) 280Ah @ 75% SOC, discharging at -20A (1024W live)
        val lfp48 = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 75.0, voltageV = 51.2, currentA = -20.0, powerW = -1024.0, remAh = 210.0, nomAh = 280.0, cellVoltages = List(16) { 3.2 }),
            rawHistory = emptyList(),
            activeConfig = config(chemistry = "LiFePO4", cellCount = 16, nominalCapacityAh = 280.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        ).overview.runtimePrediction

        assertEquals(51.2, lfp48.nominalPackVoltageV!!, 1e-6)
        assertEquals(10.5, lfp48.estimatedDepletionRuntimeHours!!, 1e-3) // 10752Wh / 1024W = 10.5h
        assertEquals(7.7, lfp48.estimatedLowSocRuntimeHours!!, 1e-3)     // (210-56)*51.2 / 1024 = 7.7h
    }

    // 3. Charging vs discharging detection
    @Test
    fun detectsChargingAndPausesDischargeRuntimeWhileCharging() {
        val snap = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 60.0, voltageV = 26.8, currentA = 15.0, powerW = 402.0, remAh = 60.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(EnergyFlowState.CHARGING, snap.overview.operatingState)
        assertEquals(RuntimePredictionStatus.CHARGING, snap.overview.runtimePrediction.status)
        assertNull(snap.overview.runtimePrediction.estimatedDepletionRuntimeHours)
        assertNull(snap.overview.runtimePrediction.estimatedLowSocRuntimeHours)
    }

    // 4. Zero-current / idle handling (no divide-by-zero)
    @Test
    fun idleCurrentProducesNotDischargingWithoutDivideByZero() {
        val snap = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 80.0, voltageV = 26.4, currentA = 0.05, powerW = 1.3, remAh = 80.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(EnergyFlowState.IDLE, snap.overview.operatingState)
        assertEquals(RuntimePredictionStatus.IDLE, snap.overview.runtimePrediction.status)
        assertEquals("Not discharging", snap.overview.runtimePrediction.headlineText)
        assertNull(snap.overview.runtimePrediction.estimatedDepletionRuntimeHours)
    }

    // 5. Missing telemetry explains exact missing inputs
    @Test
    fun missingTelemetryReportsExactMissingInputs() {
        val pred = BatteryIntelligenceEngine.buildRuntimePrediction(
            operatingState = EnergyFlowState.DISCHARGING,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            gatewayOnline = true,
            liveVoltageV = null,
            liveCurrentA = -8.0,
            instantaneousSignedPowerW = null,
            remainingCapacityAh = null,
            configuredCapacityAh = null,
            socPercent = null,
            nominalPackVoltageV = 25.6,
            reserveSocPercent = 20.0,
            isDefaultReserve = true,
            recentAvgDischargeW = null,
            recentAvgSampleCount = 0,
            historicalPeakDischargeW = null,
            nowMs = baseNowMs
        )
        assertEquals(RuntimePredictionStatus.MISSING_DATA, pred.status)
        assertEquals("Prediction unavailable", pred.headlineText)
        assertTrue(pred.explanationText.contains("voltage"))
        assertTrue(pred.explanationText.contains("remaining capacity"))
        assertTrue(pred.explanationText.contains("active discharge power"))
    }

    // 6. Stale / disconnected telemetry
    @Test
    fun staleAndDisconnectedTelemetryReturnUnavailable() {
        val stale = BatteryIntelligenceEngine.analyze(
            telemetry = frame(currentA = -12.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.STALE,
            freshnessLabel = "STALE",
            nowMs = baseNowMs,
            timeZone = utc
        ).overview.runtimePrediction
        assertEquals(RuntimePredictionStatus.STALE, stale.status)
        assertEquals("Prediction unavailable", stale.headlineText)
        assertNull(stale.estimatedDepletionRuntimeHours)

        val offline = BatteryIntelligenceEngine.analyze(
            telemetry = frame(currentA = -12.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOffline(),
            freshnessState = TelemetryFreshnessState.DISCONNECTED,
            freshnessLabel = "OFFLINE",
            nowMs = baseNowMs,
            timeZone = utc
        ).overview.runtimePrediction
        assertEquals(RuntimePredictionStatus.STALE, offline.status)
        assertNull(offline.estimatedDepletionRuntimeHours)
    }

    // 7. Low-SOC prediction & already-at/below-reserve handling
    @Test
    fun lowSocProjectionHidesPassedThresholdsAndHandlesBelowReserve() {
        val above = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 45.0, voltageV = 25.6, currentA = -10.0, remAh = 45.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 25,
            nowMs = baseNowMs,
            timeZone = utc
        )
        val targets = above.socCapacity.projections.map { it.targetSocPercent }
        assertFalse(targets.contains(50.0)) // Already below 50%
        assertTrue(targets.contains(25.0))
        assertTrue(targets.contains(20.0))
        assertTrue(targets.contains(10.0))
        assertEquals(2.0, above.socCapacity.timeToLowSocHours!!, 1e-3) // (45-25)*25.6 / 256 = 2.0h

        val below = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 18.0, voltageV = 25.6, currentA = -10.0, remAh = 18.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(RuntimePredictionStatus.BELOW_RESERVE, below.overview.runtimePrediction.status)
        assertEquals(0.0, below.overview.runtimePrediction.estimatedLowSocRuntimeHours!!, 1e-6)
        assertEquals(1.8, below.overview.runtimePrediction.estimatedDepletionRuntimeHours!!, 1e-3)
    }

    // 8. Elapsed-time-weighted rolling average discharge power
    @Test
    fun averageDischargePowerWeightsByElapsedDuration() {
        val t0 = baseNowMs - 10 * 60_000L
        val t1 = t0 + 5 * 60_000L // 5 min at 100W
        val t2 = t1 + 1 * 60_000L // 1 min at 700W
        val samples = listOf(
            sample(t0, voltageV = 25.0, currentA = -4.0),   // -100W
            sample(t1, voltageV = 25.0, currentA = -4.0),   // -100W
            sample(t2, voltageV = 25.0, currentA = -28.0)   // -700W
        )
        val (avgW, intervals) = BatteryIntelligenceEngine.computeRecentAverageDischargePower(samples, baseNowMs)
        assertEquals(2, intervals)
        // Interval 1: avg 100W * 5m = 500; Interval 2: avg (100+700)/2=400W * 1m = 400; total 900/6 = 150W
        assertEquals(150.0, avgW!!, 1e-3)
    }

    // 9. Trapezoidal energy integration (deduplicated, gap-safe, today vs total, 30D sufficiency)
    @Test
    fun trapezoidalEnergyIntegrationDeduplicatesSkipsGapsAndChecks30dSpan() {
        val todayStart = BatteryIntelligenceEngine.localDayStartMs(baseNowMs, utc)
        val yesterdayMs = todayStart - 2 * 3_600_000L
        val h1 = todayStart + 1 * 3_600_000L
        val h2 = h1 + 5 * 60_000L // 5 min = 1/12 h discharge @ 240W -> 20Wh
        val hGap = h2 + 30 * 60_000L // 30 min gap (> 10 min) -> must be skipped
        val h3 = hGap + 6 * 60_000L // 6 min = 0.1 h charge @ 300W -> 30Wh

        val history = listOf(
            sample(yesterdayMs, voltageV = 24.0, currentA = -5.0),               // -120W
            sample(yesterdayMs + 6 * 60_000L, voltageV = 24.0, currentA = -5.0), // 12Wh yesterday
            sample(h1, voltageV = 24.0, currentA = -10.0),                       // -240W
            sample(h1, voltageV = 24.0, currentA = -10.0),                       // duplicate ts!
            sample(h2, voltageV = 24.0, currentA = -10.0),                       // 20Wh today discharge
            sample(hGap, voltageV = 25.0, currentA = 12.0),                      // +300W (after gap)
            sample(h3, voltageV = 25.0, currentA = 12.0)                         // 30Wh today charge
        )

        val snap = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 75.0, voltageV = 25.0, currentA = 12.0, powerW = 300.0),
            rawHistory = history,
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(1, snap.duplicateRecordCount)

        val d7 = snap.energyByRange.getValue(AnalyticsTimeRange.D7)
        assertEquals(32.0, d7.totalConsumedWh, 1e-2)  // 12 yesterday + 20 today
        assertEquals(30.0, d7.totalChargedWh, 1e-2)
        assertEquals(20.0, d7.consumedTodayWh, 1e-2)
        assertEquals(30.0, d7.chargedTodayWh, 1e-2)

        val d30 = snap.energyByRange.getValue(AnalyticsTimeRange.D30)
        assertFalse(d30.hasSufficient30dHistory)
        assertNotNull(d30.emptyStateMessage)
    }

    // 10. Capacity calculations & no invented SOH/cycles
    @Test
    fun capacityBreakdownMatchesMathAndNeverInventsSohOrCycles() {
        val snap = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 65.0, soh = null, voltageV = 25.6, currentA = -5.0, remAh = 65.0, nomAh = 100.0, cycles = null),
            rawHistory = emptyList(),
            activeConfig = config(chemistry = "LiFePO4", cellCount = 8, nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            lowSocThresholdPercent = 20,
            nowMs = baseNowMs,
            timeZone = utc
        )
        val sc = snap.socCapacity
        assertEquals(100.0, sc.configuredCapacityAh!!, 1e-6)
        assertEquals(65.0, sc.remainingCapacityAh!!, 1e-6)
        assertEquals(35.0, sc.usedCapacityAh!!, 1e-6)
        assertEquals(20.0, sc.reserveCapacityAh!!, 1e-6)
        assertEquals(65.0 * 25.6, sc.availableEnergyWh!!, 1e-3)
        assertEquals(20.0 * 25.6, sc.reserveEnergyWh!!, 1e-3)
        assertEquals(45.0 * 25.6, sc.usableRemainingEnergyWh!!, 1e-3)
        assertNull(sc.health.reportedSohPercent)
        assertNull(sc.health.physicalCycleCount)
        assertNull(sc.health.totalCycleCapacityAh)
    }

    // 11. Charging-time prediction uses charge formula strictly & hides when not charging
    @Test
    fun timeToFullChargeUsesChargeFormulaAndHidesWhenDischarging() {
        val charging = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 60.0, voltageV = 26.8, currentA = 20.0, powerW = 536.0, remAh = 60.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        // (100 - 60) Ah / 20 A = 2.0 hours
        assertEquals(2.0, charging.socCapacity.chargeDischarge.estimatedTimeToFullChargeHours!!, 1e-3)

        val discharging = BatteryIntelligenceEngine.analyze(
            telemetry = frame(soc = 60.0, voltageV = 25.6, currentA = -20.0, powerW = -512.0, remAh = 60.0, nomAh = 100.0),
            rawHistory = emptyList(),
            activeConfig = config(nominalCapacityAh = 100.0),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertNull(discharging.socCapacity.chargeDischarge.estimatedTimeToFullChargeHours)
    }

    // 12. Negative current sign convention (-I = discharge, +I = charge)
    @Test
    fun negativeCurrentIsDischargeAndPositiveCurrentIsCharge() {
        val dsg = BatteryIntelligenceEngine.analyze(
            telemetry = frame(currentA = -8.5, powerW = -217.6),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(EnergyFlowState.DISCHARGING, dsg.overview.operatingState)
        assertEquals(8.5, dsg.overview.runtimePrediction.liveDischargeCurrentA!!, 1e-6)
        assertEquals(217.6, dsg.overview.runtimePrediction.currentDischargePowerW!!, 1e-2)

        val chg = BatteryIntelligenceEngine.analyze(
            telemetry = frame(currentA = 8.5, powerW = 217.6),
            rawHistory = emptyList(),
            activeConfig = config(),
            gatewayHealth = gatewayOnline(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "LIVE",
            nowMs = baseNowMs,
            timeZone = utc
        )
        assertEquals(EnergyFlowState.CHARGING, chg.overview.operatingState)
        assertNull(chg.overview.runtimePrediction.currentDischargePowerW)
    }
}
