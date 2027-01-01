package com.solarwatch.bmspro.sync

import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.components.DataHealthLevel
import com.solarwatch.bmspro.ui.components.LiveDataHealthEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class RemoteDiscoveryAndQuotaTest {

    private val primaryId = RemoteSyncDefaults.DEFAULT_PRIMARY_GATEWAY_ID // A4_C1_38_06_B8_4A
    private val ownerUid = "uid_owner_verified_001"
    private val otherUid = "uid_other_account_999"
    private val baseNowMs = 1_760_000_100_000L
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun ownerUidVerification_allowsOnlyVerifiedMatchingOwner() {
        val ok = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = ownerUid
        )
        assertTrue(ok.ok)
        assertEquals(RtdbOwnershipOutcome.VERIFIED_OWNER, ok.outcome)
        assertEquals(primaryId, ok.deviceId)

        val mismatch = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = otherUid
        )
        assertFalse(mismatch.ok)
        assertEquals(RtdbOwnershipOutcome.UID_MISMATCH, mismatch.outcome)

        val missing = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = ""
        )
        assertFalse(missing.ok)
        assertEquals(RtdbOwnershipOutcome.MISSING_OWNER, missing.outcome)

        val denied = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = null,
            permissionDenied = true
        )
        assertFalse(denied.ok)
        assertEquals(RtdbOwnershipOutcome.PERMISSION_DENIED, denied.outcome)

        val unverified = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = false,
            rawDeviceId = primaryId,
            rtdbOwnerUid = ownerUid
        )
        assertFalse(unverified.ok)
        assertEquals(RtdbOwnershipOutcome.UNAUTHENTICATED, unverified.outcome)

        val signedOut = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = null,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = ownerUid
        )
        assertFalse(signedOut.ok)
        assertEquals(RtdbOwnershipOutcome.UNAUTHENTICATED, signedOut.outcome)
    }

    @Test
    fun manualDeviceIdValidation_rejectsDemoPlaceholderAndRequiresOwnershipProof() {
        assertTrue(DeviceDiscoveryPolicy.isValidDeviceId(primaryId))
        assertTrue(DeviceDiscoveryPolicy.isValidDeviceId("  A4_C1_38_06_B8_4A  "))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId(""))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("   "))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("DEMO-1234"))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("demo_unit"))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("mock_bms"))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("jk_bms_unit"))
        assertFalse(DeviceDiscoveryPolicy.isValidDeviceId("default_jk_bms"))

        // Manual entry of the real physical ID alone must FAIL if RTDB ownerUid is missing or mismatched.
        val manualWithoutOwner = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = null
        )
        assertFalse(manualWithoutOwner.ok)
        assertEquals(RtdbOwnershipOutcome.MISSING_OWNER, manualWithoutOwner.outcome)

        val manualWrongOwner = DeviceDiscoveryPolicy.evaluateRtdbOwnership(
            signedInUid = ownerUid,
            emailVerified = true,
            rawDeviceId = primaryId,
            rtdbOwnerUid = otherUid
        )
        assertFalse(manualWrongOwner.ok)
        assertEquals(RtdbOwnershipOutcome.UID_MISMATCH, manualWrongOwner.outcome)
    }

    @Test
    fun candidateProbeIds_filtersCrossAccountSelectionAndIncludesPrimaryGateway() {
        // Same-owner persisted selection comes first, deduplicated with cache and primary ID.
        val sameOwner = DeviceDiscoveryPolicy.candidateProbeIds(
            persistedSelectedId = "CUSTOM_GW_01",
            persistedSelectedOwnerUid = ownerUid,
            signedInUid = ownerUid,
            cachedIdsForUid = listOf("CUSTOM_GW_01", primaryId, "DEMO-99")
        )
        assertEquals(listOf("CUSTOM_GW_01", primaryId), sameOwner)

        // Persisted selection owned by a different UID MUST be skipped on account switch.
        val crossAccount = DeviceDiscoveryPolicy.candidateProbeIds(
            persistedSelectedId = "OTHER_USER_GW",
            persistedSelectedOwnerUid = otherUid,
            signedInUid = ownerUid,
            cachedIdsForUid = emptyList()
        )
        assertEquals(listOf(primaryId), crossAccount)

        // Fresh install with no persisted selection still probes the known primary gateway candidate.
        val freshInstall = DeviceDiscoveryPolicy.candidateProbeIds(
            persistedSelectedId = null,
            persistedSelectedOwnerUid = null,
            signedInUid = ownerUid,
            cachedIdsForUid = emptyList()
        )
        assertEquals(listOf(primaryId), freshInstall)
    }

    @Test
    fun existingGatewayDiscovery_mergesRtdbFallbackDeviceAndReportsLiveWhenFresh() {
        val rtdbDevice = DeviceDiscoveryPolicy.buildRtdbFallbackDevice(
            deviceId = primaryId,
            deviceName = null,
            chemistry = "lfp",
            cellCount = 8,
            nominalCapacityAh = 280.0,
            updatedAtMs = baseNowMs - 2_000L
        )
        assertEquals(primaryId, rtdbDevice.deviceId)
        assertEquals("LFP", rtdbDevice.chemistry)
        assertEquals(8, rtdbDevice.cellCount)

        // Merge with richer Firestore metadata retains friendly name without duplicating entries.
        val fsDevice = RemoteGatewayDevice(
            deviceId = primaryId,
            deviceName = "512261K43004816",
            chemistry = "LFP",
            cellCount = 8,
            nominalCapacityAh = 280.0,
            updatedAtMs = baseNowMs - 10_000L
        )
        val merged = DeviceDiscoveryPolicy.mergeDiscoveredDevices(listOf(fsDevice), rtdbDevice)
        assertEquals(1, merged.size)
        assertEquals("512261K43004816", merged.first().deviceName)
        assertEquals(baseNowMs - 2_000L, merged.first().updatedAtMs)

        // Verify live gateway heartbeat matching real hardware status payload.
        val liveStatus = RemoteGatewayStatus(
            deviceId = primaryId,
            ownerUid = ownerUid,
            bleState = "connected_verified",
            gatewayOnline = true,
            samplingHz = 2.5,
            updatedAtMs = baseNowMs - 2_000L,
            source = "RTDB"
        )
        val liveTelemetry = RemoteTelemetryFrame(
            deviceId = primaryId,
            ownerUid = ownerUid,
            sourceMode = "hardware_ble",
            socPercent = 82.0,
            sohPercent = 100.0,
            packVoltageV = 26.8,
            packCurrentA = 12.4,
            packPowerW = 332.3,
            remainingCapacityAh = 229.6,
            nominalCapacityAh = 280.0,
            cycleCount = 15L,
            mosfetTempC = 31.0,
            batteryTemp1C = 28.0,
            batteryTemp2C = 28.2,
            cellAvgV = 3.350,
            cellMaxV = 3.356,
            cellMinV = 3.346,
            cellDiffMv = 10.0,
            balancingCurrentA = 0.0,
            chargeMosfetOn = true,
            dischargeMosfetOn = true,
            balancerEnabled = true,
            isBalancingActive = false,
            alarmCount = 0,
            cellVoltagesV = List(8) { 3.350 },
            updatedAtMs = baseNowMs - 1_500L,
            receivedAtLocalMs = baseNowMs - 1_200L,
            source = "RTDB"
        )
        val snap = RemoteDashboardSnapshot(
            auth = RemoteAuthState(signedIn = true, uid = ownerUid, email = "owner@example.com", emailVerified = true),
            rtdbConnected = true,
            networkAvailable = true,
            firestoreStatus = RemoteSyncDefaults.FIRESTORE_STATUS_QUOTA_EXHAUSTED,
            firestoreQuotaLimited = true,
            lastFirestoreError = "Device discovery error: RESOURCE_EXHAUSTED: Quota limit exceeded.",
            discoveredDevices = merged,
            selectedDeviceId = primaryId,
            selectedDeviceName = "512261K43004816",
            gatewayStatus = liveStatus,
            latestTelemetry = liveTelemetry,
            lastPacketLocalMs = baseNowMs - 1_200L,
            streamHz = 2.5,
            packetsReceivedSession = 10L
        )

        val assessment = LiveDataHealthEvaluator.evaluate(snap = snap, serverNowMs = baseNowMs, timeZone = utc)
        assertEquals(DataHealthLevel.LIVE, assessment.overallLevel)
        assertEquals("LIVE", assessment.overallBadgeLabel)
        assertEquals(DataHealthLevel.LIVE, assessment.gatewayService.level)
        assertEquals(DataHealthLevel.LIVE, assessment.bmsConnection.level)
        assertEquals(DataHealthLevel.LIVE, assessment.firebaseSync.level)
        assertEquals("Synced (RTDB)", assessment.firebaseSync.value)
        assertTrue(assessment.firebaseSync.detail.contains("FS quota exceeded"))
        assertNull(assessment.syncErrorDetail)
    }

    @Test
    fun firestoreQuotaGuard_detectsExhaustionAppliesExponentialBackoffAndRecovers() {
        assertTrue(isFirestoreQuotaError("RESOURCE_EXHAUSTED", null))
        assertTrue(isFirestoreQuotaError(null, "RESOURCE_EXHAUSTED: Quota limit exceeded."))
        assertTrue(isFirestoreQuotaError(null, "Free daily read units per project exceeded"))
        assertFalse(isFirestoreQuotaError("PERMISSION_DENIED", "Missing or insufficient permissions."))

        val guard = FirestoreQuotaGuard(baseCooldownMs = 5 * 60_000L, maxCooldownMs = 15 * 60_000L)
        assertFalse(guard.isInCooldown(baseNowMs))

        val until1 = guard.recordQuotaError("RESOURCE_EXHAUSTED", baseNowMs)
        assertEquals(baseNowMs + 5 * 60_000L, until1)
        assertTrue(guard.isInCooldown(baseNowMs + 60_000L))
        assertEquals(240L, guard.remainingSeconds(baseNowMs + 60_000L))
        assertFalse(guard.isInCooldown(baseNowMs + 5 * 60_000L))

        val until2 = guard.recordQuotaError("RESOURCE_EXHAUSTED", baseNowMs + 10_000L)
        assertEquals(baseNowMs + 10_000L + 10 * 60_000L, until2)

        val until3 = guard.recordQuotaError("RESOURCE_EXHAUSTED", baseNowMs + 20_000L)
        assertEquals(baseNowMs + 20_000L + 15 * 60_000L, until3)

        val until4 = guard.recordQuotaError("RESOURCE_EXHAUSTED", baseNowMs + 30_000L)
        assertEquals(baseNowMs + 30_000L + 15 * 60_000L, until4)

        guard.recordSuccess()
        assertFalse(guard.isInCooldown(baseNowMs + 30_000L))
        assertEquals(0L, guard.remainingSeconds(baseNowMs + 30_000L))
    }

    @Test
    fun missingOfflineAndStaleGateways_areNeverPresentedAsLive() {
        val missing = RemoteFreshnessEvaluator.evaluateGatewayHealth(null, baseNowMs)
        assertFalse(missing.isOnline)
        assertFalse(missing.isBmsConnected)
        assertEquals("WAITING FOR GATEWAY", missing.label)

        val offlineStatus = RemoteGatewayStatus(
            deviceId = primaryId,
            ownerUid = ownerUid,
            bleState = "disconnected",
            gatewayOnline = false,
            samplingHz = 0.0,
            updatedAtMs = baseNowMs - 2_000L,
            source = "RTDB"
        )
        val offline = RemoteFreshnessEvaluator.evaluateGatewayHealth(offlineStatus, baseNowMs)
        assertFalse(offline.isOnline)
        assertFalse(offline.isBmsConnected)
        assertEquals("GATEWAY OFFLINE", offline.label)

        val staleStatus = RemoteGatewayStatus(
            deviceId = primaryId,
            ownerUid = ownerUid,
            bleState = "connected_verified",
            gatewayOnline = true,
            samplingHz = 2.5,
            updatedAtMs = baseNowMs - 90_000L,
            source = "RTDB"
        )
        val stale = RemoteFreshnessEvaluator.evaluateGatewayHealth(staleStatus, baseNowMs)
        assertFalse(stale.isOnline)
        assertFalse(stale.isBmsConnected)
        assertTrue(stale.label.startsWith("GATEWAY STALE"))

        val staleFreshness = RemoteFreshnessEvaluator.evaluateTelemetryFreshness(
            authenticated = true,
            gatewayHealth = stale,
            telemetry = RemoteTelemetryFrame(
                deviceId = primaryId,
                ownerUid = ownerUid,
                sourceMode = "hardware_ble",
                socPercent = 50.0,
                sohPercent = null,
                packVoltageV = 26.0,
                packCurrentA = 0.0,
                packPowerW = 0.0,
                remainingCapacityAh = null,
                nominalCapacityAh = null,
                cycleCount = null,
                mosfetTempC = null,
                batteryTemp1C = null,
                batteryTemp2C = null,
                cellAvgV = null,
                cellMaxV = null,
                cellMinV = null,
                cellDiffMv = null,
                balancingCurrentA = null,
                chargeMosfetOn = null,
                dischargeMosfetOn = null,
                balancerEnabled = null,
                isBalancingActive = null,
                alarmCount = 0,
                cellVoltagesV = emptyList(),
                updatedAtMs = baseNowMs - 90_000L,
                receivedAtLocalMs = baseNowMs - 90_000L,
                source = "RTDB"
            ),
            serverNowMs = baseNowMs
        )
        assertEquals(TelemetryFreshnessState.STALE, staleFreshness.state)
    }
}
