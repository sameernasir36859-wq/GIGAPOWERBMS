package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.sync.RemoteTelemetryFrame
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.TelemetryHistorySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyAnalyticsEvaluatorTest {

    private fun sample(
        tsMs: Long,
        seq: Long = 1L,
        soc: Double = 70.0,
        voltage: Double = 26.4,
        current: Double = 0.0,
        power: Double = 0.0,
        diffMv: Double = 10.0,
        cells: List<Double> = List(8) { 3.30 }
    ): TelemetryHistorySample = TelemetryHistorySample(
        timestampMs = tsMs,
        sequenceNumber = seq,
        socPercent = soc,
        packVoltageV = voltage,
        packCurrentA = current,
        packPowerW = power,
        cellDiffMv = diffMv,
        cellVoltagesV = cells
    )

    private fun telemetryFrame(
        currentA: Double = 0.0,
        alarmCount: Int = 0
    ): RemoteTelemetryFrame = RemoteTelemetryFrame(
        deviceId = "dev-1",
        ownerUid = "uid-1",
        sourceMode = "hardware_ble",
        socPercent = 72.0,
        sohPercent = null,
        packVoltageV = 26.5,
        packCurrentA = currentA,
        packPowerW = currentA * 26.5,
        remainingCapacityAh = 144.0,
        nominalCapacityAh = 200.0,
        cycleCount = 42L,
        mosfetTempC = 32.0,
        batteryTemp1C = 26.5,
        batteryTemp2C = 26.2,
        cellAvgV = 3.312,
        cellMaxV = 3.318,
        cellMinV = 3.306,
        cellDiffMv = 12.0,
        balancingCurrentA = 0.0,
        chargeMosfetOn = true,
        dischargeMosfetOn = true,
        balancerEnabled = true,
        isBalancingActive = false,
        alarmCount = alarmCount,
        cellVoltagesV = List(8) { 3.312 },
        updatedAtMs = 1_760_000_000_000L,
        receivedAtLocalMs = 1_760_000_000_000L,
        source = "RTDB"
    )

    @Test
    fun resolveFlowStateDistinguishesChargingDischargingIdleAndUnavailable() {
        assertEquals(
            EnergyFlowState.CHARGING,
            EnergyAnalyticsEvaluator.resolveFlowState(telemetryFrame(5.2), true, TelemetryFreshnessState.LIVE_DATA)
        )
        assertEquals(
            EnergyFlowState.DISCHARGING,
            EnergyAnalyticsEvaluator.resolveFlowState(telemetryFrame(-3.8), true, TelemetryFreshnessState.LIVE_DATA)
        )
        assertEquals(
            EnergyFlowState.IDLE,
            EnergyAnalyticsEvaluator.resolveFlowState(telemetryFrame(0.05), true, TelemetryFreshnessState.LIVE_DATA)
        )
        assertEquals(
            EnergyFlowState.UNAVAILABLE,
            EnergyAnalyticsEvaluator.resolveFlowState(null, true, TelemetryFreshnessState.WAITING)
        )
        assertEquals(
            EnergyFlowState.UNAVAILABLE,
            EnergyAnalyticsEvaluator.resolveFlowState(telemetryFrame(4.0), false, TelemetryFreshnessState.DISCONNECTED)
        )
    }

    @Test
    fun filterByRangeSupportsOneHourThroughThirtyDaysWithoutFabrication() {
        val now = 1_760_000_000_000L
        assertTrue(EnergyAnalyticsEvaluator.filterByRange(emptyList(), AnalyticsTimeRange.D30, now).isEmpty())

        val data = listOf(
            sample(now - 40L * 24L * 3600_000L, 1L), // outside 30d
            sample(now - 15L * 24L * 3600_000L, 2L), // within 30d
            sample(now - 3L * 24L * 3600_000L, 3L),  // within 7d
            sample(now - 10L * 3600_000L, 4L),       // within 24h
            sample(now - 2L * 3600_000L, 5L),        // within 6h
            sample(now - 15L * 60_000L, 6L),         // within 1h
            sample(now + 120_000L, 7L)               // invalid future
        )

        assertEquals(1, EnergyAnalyticsEvaluator.filterByRange(data, AnalyticsTimeRange.H1, now).size)
        assertEquals(2, EnergyAnalyticsEvaluator.filterByRange(data, AnalyticsTimeRange.H6, now).size)
        assertEquals(3, EnergyAnalyticsEvaluator.filterByRange(data, AnalyticsTimeRange.H24, now).size)
        assertEquals(4, EnergyAnalyticsEvaluator.filterByRange(data, AnalyticsTimeRange.D7, now).size)
        assertEquals(5, EnergyAnalyticsEvaluator.filterByRange(data, AnalyticsTimeRange.D30, now).size)
    }

    @Test
    fun computeSummaryCalculatesVoltageCurrentSocAndExcludesLargeGaps() {
        val base = 1_760_000_000_000L
        val samples = listOf(
            sample(base, 1L, soc = 60.0, voltage = 26.0, current = 10.0, power = 260.0, diffMv = 8.0),
            sample(base + 2 * 60_000L, 2L, soc = 61.5, voltage = 26.4, current = 12.0, power = 316.8, diffMv = 10.0),
            // Large 30-minute gap — MUST NOT be counted as continuous charging duration!
            sample(base + 32 * 60_000L, 3L, soc = 64.0, voltage = 26.8, current = -5.0, power = -134.0, diffMv = 18.0),
            sample(base + 35 * 60_000L, 4L, soc = 63.0, voltage = 26.2, current = -8.0, power = -209.6, diffMv = 20.0)
        )

        val summary = EnergyAnalyticsEvaluator.computeSummary(samples, nowMs = base + 36 * 60_000L)
        assertEquals(4, summary.sampleCount)
        assertEquals(26.0, summary.minVoltageV!!, 0.001)
        assertEquals(26.8, summary.maxVoltageV!!, 0.001)
        assertEquals(26.35, summary.avgVoltageV!!, 0.001)
        assertEquals(12.0, summary.peakChargeCurrentA!!, 0.001)
        assertEquals(8.0, summary.peakDischargeCurrentA!!, 0.001)
        assertEquals(2 * 60_000L, summary.chargeDurationMs)
        assertEquals(3 * 60_000L, summary.dischargeDurationMs)
        assertEquals(1, summary.skippedGapCount)
        assertEquals(3.0, summary.socDeltaPercent!!, 0.001)
        assertEquals(CellImbalanceTrend.WIDENING, summary.cellSpreadTrend)
        assertFalse(summary.hasTemperatureHistory)
        assertFalse(summary.isStaleWindow)
    }

    @Test
    fun gapDetectionAndClosestSampleSnappingUseActualTimestamps() {
        val base = 1_760_000_000_000L
        assertFalse(EnergyAnalyticsEvaluator.hasGapBetween(base, base + 60_000L, AnalyticsTimeRange.H1))
        assertTrue(EnergyAnalyticsEvaluator.hasGapBetween(base, base + 5 * 60_000L, AnalyticsTimeRange.H1))
        assertFalse(EnergyAnalyticsEvaluator.hasGapBetween(base, base + 5 * 60_000L, AnalyticsTimeRange.H6))

        val uneven = listOf(
            sample(base, 1L),
            sample(base + 10_000L, 2L),
            sample(base + 100_000L, 3L)
        )
        assertEquals(0, EnergyAnalyticsEvaluator.findClosestSampleIndex(uneven, 0.0f))
        assertEquals(1, EnergyAnalyticsEvaluator.findClosestSampleIndex(uneven, 0.1f))
        assertEquals(2, EnergyAnalyticsEvaluator.findClosestSampleIndex(uneven, 0.9f))
        assertNull(EnergyAnalyticsEvaluator.findClosestSampleIndex(emptyList(), 0.5f))
    }

    @Test
    fun temperatureMetricExplicitlyReturnsNullAndStaleFlagWorks() {
        val base = 1_760_000_000_000L
        val s = sample(base, 1L)
        assertNull(EnergyAnalyticsEvaluator.readMetricValue(s, AnalyticsChartMetric.TEMPERATURE))
        assertNotNull(EnergyAnalyticsEvaluator.readMetricValue(s, AnalyticsChartMetric.VOLTAGE))

        val staleSummary = EnergyAnalyticsEvaluator.computeSummary(
            filteredSamples = listOf(s),
            nowMs = base + 10 * 60_000L
        )
        assertTrue(staleSummary.isStaleWindow)
    }

    @Test
    fun cellMarkerPositionAndFormattingHelpersStayBounded() {
        assertEquals(0.0f, EnergyAnalyticsEvaluator.computeCellMarkerPosition(3.20, 3.20, 3.40), 0.001f)
        assertEquals(0.5f, EnergyAnalyticsEvaluator.computeCellMarkerPosition(3.30, 3.20, 3.40), 0.001f)
        assertEquals(1.0f, EnergyAnalyticsEvaluator.computeCellMarkerPosition(3.40, 3.20, 3.40), 0.001f)
        assertEquals(0.5f, EnergyAnalyticsEvaluator.computeCellMarkerPosition(3.30, 3.30, 3.30), 0.001f)

        assertEquals("2h 15m", EnergyAnalyticsEvaluator.formatDuration((2 * 3600 + 15 * 60) * 1000L))
        assertEquals("--", EnergyAnalyticsEvaluator.formatDuration(0L))
        assertEquals("+3.5%", EnergyAnalyticsEvaluator.formatSignedDelta(3.5, "%", 1))
        assertEquals("-2.0%", EnergyAnalyticsEvaluator.formatSignedDelta(-2.0, "%", 1))
    }
}
