package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteActiveConfig
import com.solarwatch.bmspro.sync.RemoteGatewayDevice
import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for [EstimatedBatteryRuntimeEvaluator].
 */
class EstimatedBatteryRuntimeTest {

    private val baseNowMs = 1_760_000_000_000L

    private fun frame(
        socPercent: Double = 70.0,
        voltageV: Double = 26.4,
        currentA: Double = -25.0,
        powerW: Double = voltageV * currentA,
        nominalCapacityAh: Double? = 200.0,
        updatedAtMs: Long? = baseNowMs
    ): RemoteTelemetryFrame = RemoteTelemetryFrame(
        deviceId = "bms-1",
        ownerUid = "uid-1",
        sourceMode = "hardware_ble",
        socPercent = socPercent,
        sohPercent = null,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        remainingCapacityAh = null,
        nominalCapacityAh = nominalCapacityAh,
        cycleCount = 18L,
        mosfetTempC = 32.0,
        batteryTemp1C = 26.0,
        batteryTemp2C = 25.8,
        cellAvgV = voltageV / 8.0,
        cellMaxV = (voltageV / 8.0) + 0.004,
        cellMinV = (voltageV / 8.0) - 0.004,
        cellDiffMv = 8.0,
        balancingCurrentA = 0.0,
        chargeMosfetOn = true,
        dischargeMosfetOn = true,
        balancerEnabled = true,
        isBalancingActive = false,
        alarmCount = 0,
        cellVoltagesV = List(8) { voltageV / 8.0 },
        updatedAtMs = updatedAtMs,
        receivedAtLocalMs = baseNowMs,
        source = "RTDB"
    )

    private fun activeConfig(
        nominalCapacityAh: Double? = 200.0,
        paramCapacity: String? = null
    ): RemoteActiveConfig = RemoteActiveConfig(
        deviceId = "bms-1",
        chemistry = "LiFePO4",
        cellCount = 8,
        nominalCapacityAh = nominalCapacityAh,
        parameters = if (paramCapacity != null) mapOf("battery_capacity" to paramCapacity) else emptyMap(),
        updatedAtMs = baseNowMs,
        source = "RTDB"
    )

    private fun sample(
        tsMs: Long,
        seq: Long,
        currentA: Double,
        voltageV: Double = 26.4,
        powerW: Double = voltageV * currentA
    ): TelemetryHistorySample = TelemetryHistorySample(
        timestampMs = tsMs,
        sequenceNumber = seq,
        socPercent = 70.0,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        cellDiffMv = 10.0,
        cellVoltagesV = emptyList()
    )

    @Test
    fun calculatesRuntimeAcrossDifferentSocLevelsAndDischargeCurrents() {
        // 200 Ah * 70% = 140 Ah; / 25 A = 5.6 h = 05h 36m
        val state70 = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = 70.0, voltageV = 26.4, currentA = -25.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = 200.0),
            nowMs = baseNowMs
        )
        assertTrue(state70.hasEstimate)
        assertEquals(EstimatedRuntimeStatus.DISCHARGING_ESTIMATE, state70.status)
        assertEquals("05h 36m", state70.primaryText)
        assertEquals(140.0, state70.remainingAh)

        // 200 Ah * 30% = 60 Ah; / 15 A = 4.0 h = 04h 00m
        val state30 = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = 30.0, voltageV = 26.0, currentA = -15.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = 200.0),
            nowMs = baseNowMs
        )
        assertTrue(state30.hasEstimate)
        assertEquals("04h 00m", state30.primaryText)
    }

    @Test
    fun prefersRollingAverageOfRecentDischargeSamplesAndIgnoresStaleOrChargingSamples() {
        val history = listOf(
            // Stale 30 minutes ago (must be ignored)
            sample(baseNowMs - 30 * 60_000L, 1L, currentA = -100.0),
            // Charging sample inside window (must be ignored)
            sample(baseNowMs - 3 * 60_000L, 2L, currentA = 20.0),
            // Recent steady discharge samples averaging 20 A
            sample(baseNowMs - 2 * 60_000L, 3L, currentA = -20.0, voltageV = 26.0),
            sample(baseNowMs - 1 * 60_000L, 4L, currentA = -20.0, voltageV = 26.0),
            sample(baseNowMs - 10_000L, 5L, currentA = -20.0, voltageV = 26.0)
        )
        // Live spike is -40 A, but rolling avg is 20 A -> 100 Ah / 20 A = 05h 00m
        val state = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = 50.0, voltageV = 26.0, currentA = -40.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = 200.0),
            historySamples = history,
            nowMs = baseNowMs
        )
        assertTrue(state.usesRollingAverage)
        assertEquals(3, state.sampleCountUsed)
        assertEquals("05h 00m", state.primaryText)
    }

    @Test
    fun returnsCorrectMessagesForChargingIdleZeroStaleOfflineAndWaiting() {
        val charging = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = 12.5),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertFalse(charging.hasEstimate)
        assertEquals(EstimatedRuntimeStatus.CHARGING, charging.status)
        assertEquals("Charging — runtime unavailable", charging.primaryText)

        val idle = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = 0.05),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.IDLE, idle.status)
        assertEquals("Standby — runtime unavailable", idle.primaryText)

        val zeroCurrent = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = 0.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.IDLE, zeroCurrent.status)
        assertEquals("Standby — runtime unavailable", zeroCurrent.primaryText)

        val stale = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = -25.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.STALE,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.STALE, stale.status)
        assertEquals("Telemetry stale", stale.primaryText)

        val offline = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = -25.0),
            gatewayOnline = false,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.OFFLINE, offline.status)
        assertEquals("Battery disconnected", offline.primaryText)

        val waiting = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = null,
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.WAITING,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.WAITING, waiting.status)
        assertEquals("Waiting for telemetry", waiting.primaryText)
    }

    @Test
    fun rejectsMissingOrInvalidCapacityAndLowUnrealisticLoad() {
        val missingCap = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = -10.0, nominalCapacityAh = null),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = null),
            selectedDevice = RemoteGatewayDevice("bms-1", "BMS", "LiFePO4", 8, 0.0, baseNowMs),
            nowMs = baseNowMs
        )
        assertFalse(missingCap.hasEstimate)
        assertEquals(EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE, missingCap.status)
        assertEquals("Capacity not configured", missingCap.primaryText)

        val negativeCap = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = -10.0, nominalCapacityAh = -50.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = -100.0),
            nowMs = baseNowMs
        )
        assertFalse(negativeCap.hasEstimate)
        assertNull(negativeCap.configuredCapacityAh)

        val veryLowLoad = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = 90.0, currentA = -0.20),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = 200.0),
            nowMs = baseNowMs
        )
        assertFalse(veryLowLoad.hasEstimate)
        assertEquals("Load too low for estimate", veryLowLoad.primaryText)
    }

    @Test
    fun resolvesCapacityFromConfigParameterAndRejectsInvalidNumbers() {
        val fromParam = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = 50.0, voltageV = 25.6, currentA = -20.0, nominalCapacityAh = null),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(nominalCapacityAh = null, paramCapacity = "100"),
            nowMs = baseNowMs
        )
        assertTrue(fromParam.hasEstimate)
        assertEquals(100.0, fromParam.configuredCapacityAh)
        assertEquals("02h 30m", fromParam.primaryText)

        val nanCurrent = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(currentA = Double.NaN),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertEquals(EstimatedRuntimeStatus.WAITING, nanCurrent.status)

        val infSoc = EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = frame(socPercent = Double.POSITIVE_INFINITY, currentA = -15.0),
            gatewayOnline = true,
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            activeConfig = activeConfig(),
            nowMs = baseNowMs
        )
        assertFalse(infSoc.hasEstimate)
        assertEquals("SOC unavailable", infSoc.primaryText)

        assertNotNull(EstimatedBatteryRuntimeEvaluator.formatRuntimeHHMM(5.583))
        assertEquals("05h 35m", EstimatedBatteryRuntimeEvaluator.formatRuntimeHHMM(5.0 + 35.0 / 60.0))
        assertEquals("--", EstimatedBatteryRuntimeEvaluator.formatRuntimeHHMM(Double.NaN))
    }
}
