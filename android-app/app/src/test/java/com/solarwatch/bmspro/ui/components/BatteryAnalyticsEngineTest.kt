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

class BatteryAnalyticsEngineTest {

    private fun onlineGateway() = RemoteGatewayHealth(
        isOnline = true,
        label = "GATEWAY ONLINE",
        heartbeatAgeSec = 1.0,
        bmsLinkLabel = "Connected (Live JK BMS)",
        isBmsConnected = true
    )

    private fun config100Ah(extra: Map<String, String> = emptyMap()) = RemoteActiveConfig(
        deviceId = "jk-8s-test",
        chemistry = "LiFePO4",
        cellCount = 8,
        nominalCapacityAh = 100.0,
        parameters = mapOf(
            "battery_capacity" to "100",
            "balance_trigger_diff" to "0.020",
            "cell_ovp" to "3.65",
            "cell_uvp" to "2.50",
            "cont_charge_current" to "100",
            "cont_discharge_current" to "100",
            "charge_otp" to "45",
            "mosfet_otp" to "85"
        ) + extra,
        updatedAtMs = 1_700_000_000_000L,
        source = "Firestore"
    )

    private fun frame(
        soc: Double = 94.0,
        voltageV: Double = 25.98,
        currentA: Double = -27.0,
        powerW: Double = -700.0,
        cells: List<Double> = listOf(3.248, 3.247, 3.249, 3.244, 3.255, 3.242, 3.246, 3.249),
        tsMs: Long = 1_700_000_640_500L,
        temp1C: Double? = 28.0,
        mosTempC: Double? = 32.0
    ) = RemoteTelemetryFrame(
        deviceId = "jk-8s-test",
        ownerUid = "owner-uid",
        sourceMode = "live_ble",
        socPercent = soc,
        sohPercent = 100.0,
        packVoltageV = voltageV,
        packCurrentA = currentA,
        packPowerW = powerW,
        remainingCapacityAh = 94.0,
        nominalCapacityAh = 100.0,
        cycleCount = 12L,
        mosfetTempC = mosTempC,
        batteryTemp1C = temp1C,
        batteryTemp2C = 27.5,
        cellAvgV = cells.average(),
        cellMaxV = cells.maxOrNull(),
        cellMinV = cells.minOrNull(),
        cellDiffMv = ((cells.maxOrNull() ?: 0.0) - (cells.minOrNull() ?: 0.0)) * 1000.0,
        balancingCurrentA = 0.0,
        chargeMosfetOn = true,
        dischargeMosfetOn = true,
        balancerEnabled = true,
        isBalancingActive = false,
        alarmCount = 0,
        cellVoltagesV = cells,
        updatedAtMs = tsMs,
        receivedAtLocalMs = tsMs + 180L,
        source = "RTDB"
    )

    @Test
    fun referenceDischargeSession_matchesExpectedEngineeringMetrics() {
        val t0 = 1_700_000_000_000L
        val tEnd = t0 + 640_500L
        val cells8s = listOf(3.248, 3.247, 3.249, 3.244, 3.255, 3.242, 3.246, 3.249) // 13 mV spread

        // Resting sample followed by 640.5s discharge at ~27A / ~700W (25.94-26.00V)
        val history = listOf(
            TelemetryHistorySample(t0 - 10_000L, 1L, 99.0, 27.225, 0.0, 0.0, 10.0, cells8s),
            TelemetryHistorySample(t0, 2L, 99.0, 26.00, -27.0, -700.0, 13.0, cells8s),
            TelemetryHistorySample(t0 + 320_000L, 3L, 96.0, 25.97, -27.0, -700.0, 13.0, cells8s),
            TelemetryHistorySample(tEnd, 4L, 94.0, 25.94, -27.0, -700.0, 13.0, cells8s)
        )

        val result = BatteryAnalyticsEngine.analyze(
            telemetry = frame(soc = 94.0, voltageV = 25.94, currentA = -27.0, powerW = -700.0, cells = cells8s, tsMs = tEnd),
            rawHistory = history,
            activeConfig = config100Ah(),
            gatewayHealth = onlineGateway(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "Live",
            reportedSamplingHz = 1.0,
            nowMs = tEnd + 1_000L
        )

        // ~0.27C discharge on 100 Ah pack
        assertNotNull(result.overview.cRate)
        assertEquals(0.27, result.overview.cRate!!, 0.01)

        // ~0.125 kWh (~124.5 Wh) and ~4.80 Ah over 640.5s at 27A / 700W
        assertEquals(124.54, result.energy.totalDischargeWh, 3.0)
        assertEquals(4.80, result.energy.totalDischargeAh, 0.15)
        assertEquals(0.0, result.energy.totalChargeWh, 0.001)

        // Resting 27.225V -> Loaded 25.94V => ~1.22–1.29 V sag
        assertTrue(result.voltageSag.hasMeasurement)
        assertEquals(27.225, result.voltageSag.restingVoltageV!!, 0.001)
        assertTrue(result.voltageSag.voltageDropV!! in 1.20..1.35)
        assertTrue(result.voltageSag.statusNote.contains("ESTIMATE"))
        assertTrue(result.voltageSag.statusNote.contains("not true cell internal resistance"))

        // Short 5% rounded SOC drop must NOT trigger reliable capacity estimate or auto-change 100Ah
        assertFalse(result.socCapacity.canEstimateReliably)
        assertNull(result.socCapacity.estimatedCapacityAh)
        assertEquals(100.0, result.socCapacity.configuredCapacityAh!!, 0.001)

        // 13 mV cell diff must NOT flag weak cell
        assertEquals(13.0, result.cells.cellDiffMv!!, 0.5)
        assertFalse(result.cells.hasWeakCellEvidence)

        // Upload latency computed cleanly
        assertEquals(180L, result.quality.firebaseUploadLatencyMs)
    }

    @Test
    fun duplicateAndOutOfOrderSamples_areDeduplicatedAndSortedByTimestamp() {
        val base = 1_700_000_000_000L
        val raw = listOf(
            TelemetryHistorySample(base + 300_000L, 10L, 90.0, 26.0, -10.0, -260.0, 10.0, emptyList()),
            TelemetryHistorySample(base, 11L, 92.0, 26.2, -10.0, -260.0, 10.0, emptyList()), // out-of-order
            TelemetryHistorySample(base, 12L, 92.0, 26.2, -10.0, -260.0, 10.0, emptyList()), // duplicate
            TelemetryHistorySample(base + 600_000L, 3L, 89.0, 25.9, -10.0, -260.0, 10.0, emptyList()) // seq reset
        )

        val result = BatteryAnalyticsEngine.analyze(
            telemetry = null,
            rawHistory = raw,
            activeConfig = config100Ah(),
            gatewayHealth = onlineGateway(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "Live",
            reportedSamplingHz = null,
            nowMs = base + 605_000L
        )

        // 10 minutes at 260W = 43.33 Wh (NOT doubled by duplicate record)
        assertEquals(1, result.quality.duplicateRecordCount)
        assertTrue(result.quality.outOfOrderRecordCount >= 1)
        assertTrue(result.quality.sequenceResetCount >= 1)
        assertEquals(3, result.quality.deduplicatedSampleCount)
        assertEquals(260.0 * (600.0 / 3600.0), result.energy.totalDischargeWh, 0.2)
    }

    @Test
    fun longCommunicationGap_splitsIntoSeparateSessionsWithoutInterpolating() {
        val t0 = 1_700_000_000_000L
        val raw = listOf(
            TelemetryHistorySample(t0, 1L, 99.0, 26.0, -20.0, -520.0, 10.0, emptyList()),
            TelemetryHistorySample(t0 + 60_000L, 2L, 98.0, 26.0, -20.0, -520.0, 10.0, emptyList()),
            // 30-minute communication gap (> 10 min MAX_SESSION_GAP_MS)
            TelemetryHistorySample(t0 + 1_860_000L, 3L, 90.0, 25.8, -20.0, -516.0, 12.0, emptyList()),
            TelemetryHistorySample(t0 + 1_920_000L, 4L, 89.0, 25.8, -20.0, -516.0, 12.0, emptyList())
        )

        val result = BatteryAnalyticsEngine.analyze(
            telemetry = null,
            rawHistory = raw,
            activeConfig = config100Ah(),
            gatewayHealth = onlineGateway(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "Live",
            reportedSamplingHz = null,
            nowMs = t0 + 1_925_000L
        )

        assertEquals(2, result.sessions.size)
        assertEquals(1, result.quality.communicationGapCount)
        assertEquals(2, result.energy.integratedIntervals)
        // Only 2 minutes total active integrated time, NOT 32 minutes
        val expectedWh = (520.0 + 516.0) * (60.0 / 3600.0)
        assertEquals(expectedWh, result.energy.totalDischargeWh, 0.5)
    }

    @Test
    fun nearZeroLoad_suppressesMisleadingRuntimeEstimate() {
        val t0 = 1_700_000_000_000L
        val result = BatteryAnalyticsEngine.analyze(
            telemetry = frame(soc = 99.0, voltageV = 27.39, currentA = 0.0, powerW = 0.0, tsMs = t0),
            rawHistory = emptyList(),
            activeConfig = config100Ah(),
            gatewayHealth = onlineGateway(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "Live",
            reportedSamplingHz = null,
            nowMs = t0 + 1_000L
        )
        assertNull(result.runtime.runtimeAtCurrentLoadHours)
        assertFalse(result.runtime.hasValidEstimate)
        assertTrue(result.runtime.inverterEfficiencyNote.contains("excluded"))
    }

    @Test
    fun activeConfigLimitBreaches_triggerSeparateAnalyticsAlerts() {
        val t0 = 1_700_000_000_000L
        val highCells = listOf(3.66, 3.60, 3.60, 3.60, 3.60, 3.60, 3.60, 3.60)
        val result = BatteryAnalyticsEngine.analyze(
            telemetry = frame(
                soc = 100.0,
                voltageV = 28.86,
                currentA = 110.0,
                powerW = 3174.0,
                cells = highCells,
                tsMs = t0,
                temp1C = 48.0,
                mosTempC = 90.0
            ),
            rawHistory = emptyList(),
            activeConfig = config100Ah(),
            gatewayHealth = onlineGateway(),
            freshnessState = TelemetryFreshnessState.LIVE_DATA,
            freshnessLabel = "Live",
            reportedSamplingHz = null,
            nowMs = t0 + 1_000L
        )

        val titles = result.alerts.map { it.title }
        assertTrue(titles.any { it.contains("Overvoltage") })
        assertTrue(titles.any { it.contains("High Cell Voltage Difference") })
        assertTrue(titles.any { it.contains("Charge Current Above BMS Limit") })
        assertTrue(titles.any { it.contains("Charge Over-Temp") })
        assertTrue(titles.any { it.contains("MOSFET Over-Temperature") })
    }

    @Test
    fun unavailableTelemetry_producesHonestEmptyStatesWithoutFabrication() {
        val result = BatteryAnalyticsEngine.analyze(
            telemetry = null,
            rawHistory = emptyList(),
            activeConfig = null,
            gatewayHealth = RemoteGatewayHealth(false, "OFFLINE", null, "Disconnected", false),
            freshnessState = TelemetryFreshnessState.DISCONNECTED,
            freshnessLabel = "Disconnected",
            reportedSamplingHz = null,
            nowMs = 1_700_000_000_000L
        )

        assertEquals(EnergyFlowState.UNAVAILABLE, result.overview.operatingState)
        assertNull(result.overview.socPercent)
        assertFalse(result.energy.hasHistory)
        assertFalse(result.voltageSag.hasMeasurement)
        assertFalse(result.cells.hasData)
        assertFalse(result.socCapacity.hasData)
        assertTrue(result.sessions.isEmpty())
    }
}
