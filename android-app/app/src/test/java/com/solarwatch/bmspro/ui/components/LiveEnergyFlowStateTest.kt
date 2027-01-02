package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for [LiveEnergyFlowEvaluator] operating-state resolution,
 * configurable deadband handling, power fallback, safe formatting, and genuine sparkline extraction.
 */
class LiveEnergyFlowStateTest {

    private fun frame(
        voltageV: Double = 27.93,
        currentA: Double = 0.0,
        powerW: Double = voltageV * currentA,
        socPercent: Double = 99.0,
        alarmCount: Int = 0
    ): RemoteTelemetryFrame = RemoteTelemetryFrame(
        deviceId = "dev-test",
        ownerUid = "uid-test",
        sourceMode = "hardware_ble",
        socPercent = socPercent,
        sohPercent = null,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        remainingCapacityAh = 198.0,
        nominalCapacityAh = 200.0,
        cycleCount = 12L,
        mosfetTempC = 31.5,
        batteryTemp1C = 27.0,
        batteryTemp2C = 26.8,
        cellAvgV = 3.491,
        cellMaxV = 3.496,
        cellMinV = 3.486,
        cellDiffMv = 10.0,
        balancingCurrentA = 0.0,
        chargeMosfetOn = true,
        dischargeMosfetOn = true,
        balancerEnabled = true,
        isBalancingActive = false,
        alarmCount = alarmCount,
        cellVoltagesV = List(8) { 3.491 },
        updatedAtMs = 1_760_000_000_000L,
        receivedAtLocalMs = 1_760_000_000_000L,
        source = "RTDB"
    )

    private fun sample(
        tsMs: Long,
        seq: Long,
        voltageV: Double = 27.9,
        currentA: Double = 10.0,
        powerW: Double = 279.0
    ): TelemetryHistorySample = TelemetryHistorySample(
        timestampMs = tsMs,
        sequenceNumber = seq,
        socPercent = 95.0,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        cellDiffMv = 10.0,
        cellVoltagesV = emptyList()
    )

    @Test
    fun resolvesChargingDischargingIdleStaleOfflineAndWaiting() {
        assertEquals(
            LiveFlowOperatingMode.CHARGING,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 17.03),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
        assertEquals(
            LiveFlowOperatingMode.DISCHARGING,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = -12.40),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
        assertEquals(
            LiveFlowOperatingMode.IDLE,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 0.10),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
        assertEquals(
            LiveFlowOperatingMode.IDLE,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = -0.15),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
        assertEquals(
            LiveFlowOperatingMode.STALE,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 15.0),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.STALE
            )
        )
        assertEquals(
            LiveFlowOperatingMode.OFFLINE,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 15.0),
                gatewayOnline = false,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
        assertEquals(
            LiveFlowOperatingMode.OFFLINE,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 15.0),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.DISCONNECTED
            )
        )
        assertEquals(
            LiveFlowOperatingMode.WAITING,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = null,
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.WAITING
            )
        )
    }

    @Test
    fun respectsCustomDeadbandAndInvalidCurrent() {
        assertEquals(
            LiveFlowOperatingMode.CHARGING,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = 0.10),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA,
                deadbandA = 0.05
            )
        )
        assertEquals(
            LiveFlowOperatingMode.WAITING,
            LiveEnergyFlowEvaluator.resolveOperatingMode(
                telemetry = frame(currentA = Double.NaN),
                gatewayOnline = true,
                freshnessState = TelemetryFreshnessState.LIVE_DATA
            )
        )
    }

    @Test
    fun resolvesEffectivePowerWithVoltageCurrentFallback() {
        assertEquals(476.0, LiveEnergyFlowEvaluator.resolveEffectivePowerW(frame(powerW = 476.0)))
        val fallback = LiveEnergyFlowEvaluator.resolveEffectivePowerW(
            frame(voltageV = 26.0, currentA = 10.0, powerW = Double.NaN)
        )
        assertEquals(260.0, fallback)
        assertNull(
            LiveEnergyFlowEvaluator.resolveEffectivePowerW(
                frame(voltageV = Double.NaN, currentA = 10.0, powerW = Double.NaN)
            )
        )
        assertNull(LiveEnergyFlowEvaluator.resolveEffectivePowerW(null))
    }

    @Test
    fun formatsUnitsSafelyWithoutInvalidFormatSpecifiers() {
        assertEquals("27.93 V", LiveEnergyFlowEvaluator.formatVoltage(27.934))
        assertEquals("--", LiveEnergyFlowEvaluator.formatVoltage(Double.NaN))
        assertEquals("+17.03 A", LiveEnergyFlowEvaluator.formatCurrent(17.03))
        assertEquals("-12.40 A", LiveEnergyFlowEvaluator.formatCurrent(-12.4))
        assertEquals("+45 mA", LiveEnergyFlowEvaluator.formatCurrent(0.045))
        assertEquals("0.00 A", LiveEnergyFlowEvaluator.formatCurrent(0.0, compactIdleZero = true))
        assertEquals("476 W", LiveEnergyFlowEvaluator.formatPower(475.6))
        assertEquals("1.25 kW", LiveEnergyFlowEvaluator.formatPower(-1250.0))
        assertEquals("--", LiveEnergyFlowEvaluator.formatPower(Double.POSITIVE_INFINITY))
    }

    @Test
    fun sparklineExtractionNeverFabricatesPoints() {
        assertTrue(
            LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(emptyList()) { it.packVoltageV }.isEmpty()
        )
        assertTrue(
            LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(
                listOf(sample(1_000L, 1L, voltageV = 27.9))
            ) { it.packVoltageV }.isEmpty()
        )
        assertTrue(
            LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(
                listOf(
                    sample(1_000L, 1L, voltageV = 27.9),
                    sample(2_000L, 2L, voltageV = Double.NaN)
                )
            ) { it.packVoltageV }.isEmpty()
        )

        val valid = LiveEnergyFlowEvaluator.extractGenuineSparklineSeries(
            listOf(
                sample(3_000L, 3L, voltageV = 28.1),
                sample(1_000L, 1L, voltageV = 27.5),
                sample(2_000L, 2L, voltageV = 27.8)
            )
        ) { it.packVoltageV }
        assertEquals(listOf(27.5, 27.8, 28.1), valid)
    }
}
