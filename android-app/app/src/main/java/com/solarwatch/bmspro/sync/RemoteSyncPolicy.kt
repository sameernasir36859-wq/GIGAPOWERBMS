package com.solarwatch.bmspro.sync

import java.util.Locale

/**
 * Pure JVM-testable policy helpers for RTDB-first gateway discovery, ownership verification,
 * and non-blocking Firestore quota cooldown handling.
 *
 * Zero Android or Firebase SDK dependencies so every rule is directly verifiable with host JUnit.
 */
object RemoteSyncDefaults {
    /**
     * Known primary physical gateway ID matching the working web dashboard
     * (`DEFAULT_PRIMARY_GATEWAY_ID` in `src/services/firebaseSyncService.ts`).
     *
     * SECURITY: This ID is ONLY a candidate to probe via authenticated RTDB ownership rules
     * (`devices/{deviceId}/ownerUid == auth.uid`). It is NEVER trusted or displayed without
     * verified ownership matching the signed-in user's verified UID.
     */
    const val DEFAULT_PRIMARY_GATEWAY_ID = "A4_C1_38_06_B8_4A"

    const val FIRESTORE_STATUS_QUOTA_EXHAUSTED = "QUOTA_EXHAUSTED"
    const val BASE_QUOTA_COOLDOWN_MS = 5 * 60_000L   // 5 minutes (matches web firestoreQuotaGuard.ts)
    const val MAX_QUOTA_COOLDOWN_MS = 15 * 60_000L   // 15 minutes
}

/**
 * Classifies Firestore quota exhaustion errors across error codes and human-readable messages.
 */
fun isFirestoreQuotaError(code: String?, message: String?): Boolean {
    val c = code?.trim()?.lowercase(Locale.US).orEmpty()
    val m = message?.trim()?.lowercase(Locale.US).orEmpty()
    return c.contains("resource_exhausted") ||
        c.contains("resource-exhausted") ||
        m.contains("resource_exhausted") ||
        m.contains("resource-exhausted") ||
        m.contains("quota exceeded") ||
        m.contains("quota limit") ||
        m.contains("daily quota") ||
        m.contains("free daily read units")
}

/**
 * Thread-safe Firestore quota cooldown guard aligned with the web dashboard's
 * `firestoreQuotaGuard.ts` backoff strategy (5m -> 10m -> 15m cap).
 *
 * Prevents repeated Firestore read/listener loops during free-tier daily exhaustion
 * while keeping RTDB live telemetry, gateway status, config, and commands unaffected.
 */
class FirestoreQuotaGuard(
    private val baseCooldownMs: Long = RemoteSyncDefaults.BASE_QUOTA_COOLDOWN_MS,
    private val maxCooldownMs: Long = RemoteSyncDefaults.MAX_QUOTA_COOLDOWN_MS
) {
    @Volatile private var cooldownUntilMs: Long? = null
    @Volatile private var consecutiveQuotaErrors: Int = 0
    @Volatile var lastQuotaErrorMessage: String? = null
        private set
    @Volatile var lastQuotaErrorAtMs: Long? = null
        private set
    @Volatile var quotaErrorCount: Int = 0
        private set

    @Synchronized
    fun isInCooldown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = cooldownUntilMs ?: return false
        return nowMs < until
    }

    @Synchronized
    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val until = cooldownUntilMs ?: return 0L
        return ((until - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    }

    @Synchronized
    fun recordQuotaError(message: String, nowMs: Long = System.currentTimeMillis()): Long {
        quotaErrorCount += 1
        consecutiveQuotaErrors += 1
        lastQuotaErrorAtMs = nowMs
        lastQuotaErrorMessage = message
        val multiplier = consecutiveQuotaErrors.coerceIn(1, 3).toLong()
        val durationMs = (baseCooldownMs * multiplier).coerceAtMost(maxCooldownMs)
        val until = nowMs + durationMs
        cooldownUntilMs = until
        return until
    }

    @Synchronized
    fun recordSuccess() {
        consecutiveQuotaErrors = 0
        cooldownUntilMs = null
    }

    @Synchronized
    fun reset() {
        cooldownUntilMs = null
        consecutiveQuotaErrors = 0
        lastQuotaErrorMessage = null
        lastQuotaErrorAtMs = null
        quotaErrorCount = 0
    }
}

enum class RtdbOwnershipOutcome {
    VERIFIED_OWNER,
    UID_MISMATCH,
    MISSING_OWNER,
    PERMISSION_DENIED,
    INVALID_OR_DEMO_ID,
    UNAUTHENTICATED,
    ERROR
}

data class RtdbOwnershipDecision(
    val ok: Boolean,
    val outcome: RtdbOwnershipOutcome,
    val deviceId: String,
    val message: String
)

object DeviceDiscoveryPolicy {
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")

    fun sanitizeDeviceId(raw: String?): String =
        raw?.trim()?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").orEmpty()

    fun isValidDeviceId(raw: String?): Boolean {
        val cleaned = sanitizeDeviceId(raw)
        if (cleaned.isEmpty() || !VALID_ID_REGEX.matches(cleaned)) return false
        return !RemoteFreshnessEvaluator.isDemoOrPlaceholderId(null, cleaned) &&
            !isPlaceholderGatewayId(cleaned)
    }

    private fun isPlaceholderGatewayId(id: String): Boolean {
        val lower = id.trim().lowercase(Locale.US)
        return lower == "jk_bms_unit" || lower == "default_jk_bms"
    }

    /**
     * Strict fail-closed RTDB ownership check.
     *
     * Manual device ID entry alone is NEVER proof of ownership: access is granted ONLY when
     * the signed-in account is verified AND the authoritative RTDB `ownerUid` matches `signedInUid`.
     */
    fun evaluateRtdbOwnership(
        signedInUid: String?,
        emailVerified: Boolean,
        rawDeviceId: String?,
        rtdbOwnerUid: String?,
        permissionDenied: Boolean = false
    ): RtdbOwnershipDecision {
        val deviceId = sanitizeDeviceId(rawDeviceId)
        if (signedInUid.isNullOrBlank()) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.UNAUTHENTICATED,
                deviceId = deviceId,
                message = "Sign in with Google before connecting to a gateway device."
            )
        }
        if (!emailVerified) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.UNAUTHENTICATED,
                deviceId = deviceId,
                message = "Verified Google email is required by Firebase security rules."
            )
        }
        if (!isValidDeviceId(deviceId)) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.INVALID_OR_DEMO_ID,
                deviceId = deviceId,
                message = "Invalid or demo/placeholder gateway device ID rejected."
            )
        }
        if (permissionDenied) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.PERMISSION_DENIED,
                deviceId = deviceId,
                message = "Access denied for gateway '$deviceId'. Verify this Google account owns the device in Firebase."
            )
        }
        val owner = rtdbOwnerUid?.trim().orEmpty()
        if (owner.isEmpty()) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.MISSING_OWNER,
                deviceId = deviceId,
                message = "Gateway '$deviceId' has no registered owner in RTDB yet. Ensure the gateway app has uploaded at least once."
            )
        }
        if (owner != signedInUid) {
            return RtdbOwnershipDecision(
                ok = false,
                outcome = RtdbOwnershipOutcome.UID_MISMATCH,
                deviceId = deviceId,
                message = "Gateway '$deviceId' belongs to a different account (ownerUid mismatch)."
            )
        }
        return RtdbOwnershipDecision(
            ok = true,
            outcome = RtdbOwnershipOutcome.VERIFIED_OWNER,
            deviceId = deviceId,
            message = "Ownership verified via Firebase RTDB for $deviceId."
        )
    }

    /**
     * Produces a deduplicated, ordered list of candidate gateway IDs to probe via RTDB
     * `devices/{deviceId}/ownerUid` when Firestore discovery is unavailable or cold.
     *
     * Every candidate returned here still requires `evaluateRtdbOwnership(...).ok == true`
     * before being selected, persisted, or subscribed.
     */
    fun candidateProbeIds(
        persistedSelectedId: String?,
        persistedSelectedOwnerUid: String?,
        signedInUid: String,
        cachedIdsForUid: List<String> = emptyList(),
        primaryGatewayId: String = RemoteSyncDefaults.DEFAULT_PRIMARY_GATEWAY_ID
    ): List<String> {
        val result = LinkedHashSet<String>()
        if (isValidDeviceId(persistedSelectedId)) {
            val cleanSelected = sanitizeDeviceId(persistedSelectedId)
            val ownerAllowed = persistedSelectedOwnerUid.isNullOrBlank() ||
                persistedSelectedOwnerUid == signedInUid
            if (ownerAllowed) {
                result.add(cleanSelected)
            }
        }
        for (raw in cachedIdsForUid) {
            if (isValidDeviceId(raw)) {
                result.add(sanitizeDeviceId(raw))
            }
        }
        if (isValidDeviceId(primaryGatewayId)) {
            result.add(sanitizeDeviceId(primaryGatewayId))
        }
        return result.toList()
    }

    fun buildRtdbFallbackDevice(
        deviceId: String,
        deviceName: String? = null,
        chemistry: String? = null,
        cellCount: Int? = null,
        nominalCapacityAh: Double? = null,
        updatedAtMs: Long? = null
    ): RemoteGatewayDevice {
        val cleanId = sanitizeDeviceId(deviceId)
        val safeChem = chemistry?.trim()?.uppercase(Locale.US)
            ?.takeIf { it == "LFP" || it == "NCM" || it == "LTO" }
            ?: "LFP"
        val safeCells = cellCount?.takeIf { it in 1..32 } ?: 8
        val safeCap = nominalCapacityAh?.takeIf { it.isFinite() && it in 1.0..5000.0 } ?: 100.0
        return RemoteGatewayDevice(
            deviceId = cleanId,
            deviceName = deviceName?.trim()?.takeIf { it.isNotBlank() } ?: cleanId,
            chemistry = safeChem,
            cellCount = safeCells,
            nominalCapacityAh = safeCap,
            updatedAtMs = updatedAtMs
        )
    }

    /**
     * Merges an RTDB-verified device into the discovered list without erasing richer
     * Firestore metadata or producing duplicate entries.
     */
    fun mergeDiscoveredDevices(
        existing: List<RemoteGatewayDevice>,
        verified: RemoteGatewayDevice
    ): List<RemoteGatewayDevice> {
        val match = existing.firstOrNull { it.deviceId == verified.deviceId }
        val merged = if (match == null) {
            existing + verified
        } else {
            val resolvedName = when {
                verified.deviceName != verified.deviceId && verified.deviceName.isNotBlank() -> verified.deviceName
                match.deviceName.isNotBlank() -> match.deviceName
                else -> verified.deviceId
            }
            existing.map { item ->
                if (item.deviceId != verified.deviceId) {
                    item
                } else {
                    item.copy(
                        deviceName = resolvedName,
                        chemistry = if (verified.chemistry.isNotBlank()) verified.chemistry else item.chemistry,
                        cellCount = if (verified.cellCount in 1..32) verified.cellCount else item.cellCount,
                        nominalCapacityAh = if (verified.nominalCapacityAh > 0.0) verified.nominalCapacityAh else item.nominalCapacityAh,
                        updatedAtMs = listOfNotNull(item.updatedAtMs, verified.updatedAtMs).maxOrNull()
                    )
                }
            }
        }
        return merged.sortedByDescending { it.updatedAtMs ?: 0L }
    }
}
