package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.protocol.AndroidBmsParameterCatalog
import com.solarwatch.bmspro.protocol.AndroidConfigCategory
import com.solarwatch.bmspro.protocol.JkProtocolVersion
import com.solarwatch.bmspro.safety.SafetyCheckResult
import com.solarwatch.bmspro.sync.RemoteCommandRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigCommandCenterPresenterTest {

    private fun sampleCommand(
        id: String = "cmd-1",
        paramId: String = "cell_ovp",
        status: String = "pending_gateway",
        requestedValue: String = "3.60",
        verifiedValue: String? = null,
        errorMessage: String? = null,
        updatedAtMs: Long = 1000L
    ): RemoteCommandRecord = RemoteCommandRecord(
        commandId = id,
        deviceId = "dev-1",
        paramId = paramId,
        targetName = "Cell Overvoltage (OVP)",
        previousValue = "3.55",
        requestedValue = requestedValue,
        verifiedValue = verifiedValue,
        status = status,
        errorMessage = errorMessage,
        updatedAtMs = updatedAtMs,
        expiresAtMs = updatedAtMs + 60_000L
    )

    @Test
    fun allCatalogParametersHaveExplicitAbbreviations() {
        val known = ConfigCommandCenterPresenter.knownAbbreviationIds()
        AndroidBmsParameterCatalog.ALL_PARAMS.forEach { spec ->
            assertTrue("Missing explicit abbreviation for ${spec.id}", spec.id in known)
            val abbr = ConfigCommandCenterPresenter.abbreviationFor(spec)
            assertTrue("Blank abbreviation for ${spec.id}", abbr.isNotBlank())
        }
    }

    @Test
    fun tierClassificationSeparatesCriticalProtectionStandardAndReadOnly() {
        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        assertEquals(ParameterTier.CRITICAL_SAFETY, ConfigCommandCenterPresenter.tierOf(byId.getValue("cell_ovp")))
        assertEquals(ParameterTier.PROTECTION, ConfigCommandCenterPresenter.tierOf(byId.getValue("charge_ocp_delay")))
        assertEquals(ParameterTier.STANDARD, ConfigCommandCenterPresenter.tierOf(byId.getValue("battery_capacity")))
        assertEquals(ParameterTier.READ_ONLY, ConfigCommandCenterPresenter.tierOf(byId.getValue("battery_id")))
        assertEquals(ParameterTier.READ_ONLY, ConfigCommandCenterPresenter.tierOf(byId.getValue("device_address")))
    }

    @Test
    fun formatLimitsUsesExactCatalogBounds() {
        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        assertEquals("1.2 – 4.35 V", ConfigCommandCenterPresenter.formatLimits(byId.getValue("cell_ovp")))
        assertEquals("1 – 32 S", ConfigCommandCenterPresenter.formatLimits(byId.getValue("cell_count")))
        assertNull(ConfigCommandCenterPresenter.formatLimits(byId.getValue("balancer_enabled")))
        assertNull(ConfigCommandCenterPresenter.formatLimits(byId.getValue("battery_chemistry")))
    }

    @Test
    fun formatRegisterTagHandlesStandardAndAckOnlyParameters() {
        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        assertEquals(
            "Reg 0x04",
            ConfigCommandCenterPresenter.formatRegisterTag(byId.getValue("cell_ovp"), JkProtocolVersion.JK02_32S)
        )
        assertEquals(
            "Reg 0x64 · ACK",
            ConfigCommandCenterPresenter.formatRegisterTag(byId.getValue("voltage_calibration"), JkProtocolVersion.JK02_32S)
        )
        assertNull(
            ConfigCommandCenterPresenter.formatRegisterTag(byId.getValue("battery_id"), JkProtocolVersion.JK02_32S)
        )
    }

    @Test
    fun formatDisplayValueNormalizesBooleansAndNumbers() {
        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        assertEquals("ON", ConfigCommandCenterPresenter.formatDisplayValue("true", byId.getValue("balancer_enabled")))
        assertEquals("OFF", ConfigCommandCenterPresenter.formatDisplayValue("false", byId.getValue("balancer_enabled")))
        assertEquals("3.65", ConfigCommandCenterPresenter.formatDisplayValue("3.6500", byId.getValue("cell_ovp")))
        assertEquals("--", ConfigCommandCenterPresenter.formatDisplayValue(null, byId.getValue("cell_ovp")))
        assertEquals("--", ConfigCommandCenterPresenter.formatDisplayValue("--", byId.getValue("cell_ovp")))
    }

    @Test
    fun stepValueRespectsStepAndClampsToCatalogLimits() {
        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        val ovp = byId.getValue("cell_ovp")
        assertEquals("3.555", ConfigCommandCenterPresenter.stepValue(ovp, "3.55", 1))
        assertEquals("3.545", ConfigCommandCenterPresenter.stepValue(ovp, "3.55", -1))
        assertEquals("4.35", ConfigCommandCenterPresenter.stepValue(ovp, "4.35", 1))
        assertEquals("1.2", ConfigCommandCenterPresenter.stepValue(ovp, "1.2", -1))
    }

    @Test
    fun commandLifecycleNeverConfirmsSuccessWithoutNonBlankVerifiedReadback() {
        val ackOnly = sampleCommand(status = "acknowledged", verifiedValue = null)
        val ackSummary = ConfigCommandCenterPresenter.resolveCommandSummary("cell_ovp", listOf(ackOnly))
        assertEquals(ParamCommandStage.ACKNOWLEDGED, ackSummary.stage)
        assertFalse(ackSummary.isConfirmed)

        val blankReadback = sampleCommand(status = "verified_readback", verifiedValue = "  ")
        val blankSummary = ConfigCommandCenterPresenter.resolveCommandSummary("cell_ovp", listOf(blankReadback))
        assertEquals(ParamCommandStage.ACKNOWLEDGED, blankSummary.stage)
        assertFalse(blankSummary.isConfirmed)

        val verified = sampleCommand(status = "verified_readback", verifiedValue = "3.60")
        val verifiedSummary = ConfigCommandCenterPresenter.resolveCommandSummary("cell_ovp", listOf(verified))
        assertEquals(ParamCommandStage.VERIFIED_READBACK, verifiedSummary.stage)
        assertTrue(verifiedSummary.isConfirmed)
        assertEquals("3.60", verifiedSummary.verifiedValue)
    }

    @Test
    fun commandSummarySurfacesSyncErrorsAndFailures() {
        val syncSummary = ConfigCommandCenterPresenter.resolveCommandSummary(
            paramId = "cell_ovp",
            commands = emptyList(),
            syncError = "Permission denied"
        )
        assertEquals(ParamCommandStage.SYNC_ERROR, syncSummary.stage)
        assertEquals("Permission denied", syncSummary.detailText)

        val rejected = sampleCommand(status = "rejected", errorMessage = "Out of bounds")
        val rejSummary = ConfigCommandCenterPresenter.resolveCommandSummary("cell_ovp", listOf(rejected))
        assertEquals(ParamCommandStage.FAILED_OR_REJECTED, rejSummary.stage)
        assertFalse(rejSummary.isConfirmed)
        assertEquals("Out of bounds", rejSummary.detailText)
    }

    @Test
    fun resolveCommandSummaryPicksNewestTimestamp() {
        val older = sampleCommand(id = "cmd-old", status = "pending_gateway", updatedAtMs = 1000L)
        val newer = sampleCommand(id = "cmd-new", status = "verified_readback", verifiedValue = "3.60", updatedAtMs = 5000L)
        val summary = ConfigCommandCenterPresenter.resolveCommandSummary("cell_ovp", listOf(older, newer))
        assertEquals("cmd-new", summary.commandId)
        assertTrue(summary.isConfirmed)
    }

    @Test
    fun queueCountsAndLifecycleStepIndexMatchExactStatuses() {
        val cmds = listOf(
            sampleCommand(id = "c1", status = "pending_gateway"),
            sampleCommand(id = "c2", status = "sent_to_bms"),
            sampleCommand(id = "c3", status = "acknowledged"),
            sampleCommand(id = "c4", status = "verified_readback", verifiedValue = "3.55"),
            sampleCommand(id = "c5", status = "verified_readback", verifiedValue = ""),
            sampleCommand(id = "c6", status = "failed_offline"),
            sampleCommand(id = "c7", status = "rejected"),
            sampleCommand(id = "c8", status = "expired")
        )
        val counts = ConfigCommandCenterPresenter.computeQueueCounts(cmds)
        assertEquals(1, counts.pending)
        assertEquals(1, counts.inProgress)
        assertEquals(2, counts.acknowledged)
        assertEquals(3, counts.inFlight)
        assertEquals(1, counts.verified)
        assertEquals(2, counts.failed)
        assertEquals(1, counts.expired)
        assertEquals(4, counts.activeCount)

        assertEquals(3, ConfigCommandCenterPresenter.lifecycleStepIndex("verified_readback", "3.55"))
        assertEquals(2, ConfigCommandCenterPresenter.lifecycleStepIndex("verified_readback", ""))
        assertEquals(2, ConfigCommandCenterPresenter.lifecycleStepIndex("acknowledged", null))
        assertEquals(1, ConfigCommandCenterPresenter.lifecycleStepIndex("pending_gateway", null))
        assertEquals(-1, ConfigCommandCenterPresenter.lifecycleStepIndex("rejected", null))
    }

    @Test
    fun categoryCountsAndSafetyConfirmationFlagWork() {
        val counts = ConfigCommandCenterPresenter.categoryCountMap(AndroidBmsParameterCatalog.ALL_PARAMS)
        assertEquals(AndroidConfigCategory.entries.size, counts.size)
        assertEquals(AndroidBmsParameterCatalog.ALL_PARAMS.size, counts.values.sum())

        val byId = AndroidBmsParameterCatalog.ALL_PARAMS.associateBy { it.id }
        assertTrue(ConfigCommandCenterPresenter.requiresSafetyConfirmation(byId.getValue("cell_ovp"), SafetyCheckResult.Valid))
        assertTrue(ConfigCommandCenterPresenter.requiresSafetyConfirmation(byId.getValue("battery_capacity"), SafetyCheckResult.Warning("Warn")))
        assertFalse(ConfigCommandCenterPresenter.requiresSafetyConfirmation(byId.getValue("battery_capacity"), SafetyCheckResult.Valid))

        assertNotNull(ConfigCommandCenterPresenter.formatValueDelta(byId.getValue("cell_ovp"), "3.55", "3.60"))
        assertEquals("+0.05 V", ConfigCommandCenterPresenter.formatValueDelta(byId.getValue("cell_ovp"), "3.55", "3.60"))
    }
}
