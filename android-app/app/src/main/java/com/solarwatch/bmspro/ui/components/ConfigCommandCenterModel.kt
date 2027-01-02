package com.solarwatch.bmspro.ui.components

import com.solarwatch.bmspro.protocol.AndroidBmsParamSpec
import com.solarwatch.bmspro.protocol.AndroidConfigCategory
import com.solarwatch.bmspro.protocol.AndroidParamDataType
import com.solarwatch.bmspro.protocol.JkProtocolVersion
import com.solarwatch.bmspro.safety.SafetyCheckResult
import com.solarwatch.bmspro.sync.RemoteCommandRecord
import com.solarwatch.bmspro.sync.RemoteFreshnessEvaluator
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

enum class ParameterTier {
    CRITICAL_SAFETY,
    PROTECTION,
    STANDARD,
    READ_ONLY
}

enum class ConfigParamFilter(val label: String) {
    ALL("All"),
    CRITICAL("Critical"),
    PENDING("Pending"),
    READ_ONLY("Read-Only")
}

enum class ParamCommandStage {
    NONE,
    PENDING_GATEWAY,
    SENT_TO_BMS,
    ACKNOWLEDGED,
    VERIFIED_READBACK,
    FAILED_OR_REJECTED,
    SYNC_ERROR
}

data class ParamCommandSummary(
    val stage: ParamCommandStage,
    val badgeLabel: String,
    val detailText: String? = null,
    val commandId: String? = null,
    val requestedValue: String? = null,
    val verifiedValue: String? = null,
    val errorMessage: String? = null,
    val isConfirmed: Boolean = false
)

data class QueueLifecycleCounts(
    val pending: Int = 0,
    val inProgress: Int = 0,
    val acknowledged: Int = 0,
    val verified: Int = 0,
    val failed: Int = 0,
    val expired: Int = 0
) {
    val inFlight: Int
        get() = inProgress + acknowledged

    val activeCount: Int
        get() = pending + inProgress + acknowledged
}

/**
 * Pure Kotlin presentation logic for the native Android BMS Configuration Command Center.
 *
 * Keeps protocol catalog definitions, limits, register mappings, and Firebase command lifecycle
 * semantics exact and JVM-testable without Compose or Android framework dependencies.
 */
object ConfigCommandCenterPresenter {
    private val ABBREVIATIONS: Map<String, String> = mapOf(
        // Battery
        "battery_chemistry" to "CHEM",
        "cell_count" to "CELLS",
        "battery_capacity" to "CAP",
        "device_address" to "ADDR",
        "battery_id" to "SN",
        // Balancing
        "balancer_enabled" to "BAL",
        "balance_trigger_diff" to "BTRG",
        "balance_start_voltage" to "BSTR",
        "max_balance_current" to "IBAL",
        // Voltage
        "cell_ovp" to "OVP",
        "cell_ovpr" to "OVPR",
        "cell_rcv" to "RCV",
        "cell_rfv" to "RFV",
        "soc_100_voltage" to "S100",
        "cell_uvpr" to "UVPR",
        "cell_uvp" to "UVP",
        "soc_0_voltage" to "SOC0",
        "power_off_voltage" to "POFF",
        // Current
        "cont_charge_current" to "ICHG",
        "charge_ocp_delay" to "COD",
        "charge_ocp_recovery" to "COR",
        "cont_discharge_current" to "IDSG",
        "discharge_ocp_delay" to "DOD",
        "discharge_ocp_recovery" to "DOR",
        "scp_recovery_time" to "SCPR",
        "scp_delay" to "SCPD",
        // Temperature
        "charge_otp" to "COTP",
        "charge_otp_recovery" to "COTR",
        "charge_utp" to "CUTP",
        "charge_utp_recovery" to "CUTR",
        "discharge_otp" to "DOTP",
        "discharge_otp_recovery" to "DOTR",
        "discharge_utp" to "DUTP",
        "discharge_utp_recovery" to "DUTR",
        "mosfet_otp" to "MOTP",
        "mosfet_otp_recovery" to "MOTR",
        // Sleep & Hardware
        "smart_sleep_enabled" to "SLP",
        "smart_sleep_voltage" to "SLPV",
        "smart_sleep_hours" to "SLPH",
        "lcd_always_on" to "LCD",
        "heating_enabled" to "HEAT",
        "disable_pcl_module" to "PCL",
        "intermittent_alarm" to "ALRM",
        // Comms
        "uart1_protocol" to "UART",
        "can_bus_protocol" to "CAN",
        // Calibration
        "voltage_calibration" to "VCAL",
        "current_calibration" to "ICAL"
    )

    private val PROTECTION_PARAM_IDS: Set<String> = setOf(
        "cell_rcv",
        "cell_rfv",
        "soc_100_voltage",
        "soc_0_voltage",
        "charge_ocp_delay",
        "charge_ocp_recovery",
        "discharge_ocp_delay",
        "discharge_ocp_recovery",
        "scp_recovery_time",
        "charge_otp_recovery",
        "charge_utp_recovery",
        "discharge_otp_recovery",
        "discharge_utp",
        "discharge_utp_recovery",
        "mosfet_otp_recovery"
    )

    fun knownAbbreviationIds(): Set<String> = ABBREVIATIONS.keys

    fun abbreviationFor(spec: AndroidBmsParamSpec): String {
        ABBREVIATIONS[spec.id]?.let { return it }
        val token = spec.id
            .split('_')
            .filter { it.isNotBlank() }
            .joinToString("") { it.take(1) }
            .uppercase(Locale.US)
        return token.ifBlank { "PRM" }.take(4)
    }

    fun tierOf(spec: AndroidBmsParamSpec): ParameterTier = when {
        spec.readOnly -> ParameterTier.READ_ONLY
        spec.criticalSafety -> ParameterTier.CRITICAL_SAFETY
        spec.id in PROTECTION_PARAM_IDS -> ParameterTier.PROTECTION
        else -> ParameterTier.STANDARD
    }

    fun tierBadgeLabel(tier: ParameterTier): String = when (tier) {
        ParameterTier.CRITICAL_SAFETY -> "CRITICAL SAFETY"
        ParameterTier.PROTECTION -> "PROTECTION"
        ParameterTier.STANDARD -> "STANDARD"
        ParameterTier.READ_ONLY -> "READ-ONLY"
    }

    fun formatCleanNumber(value: Double, step: Double = 1.0): String {
        val decimals = decimalsForStep(step)
        val scale = 10.0.pow(decimals.toDouble())
        val rounded = (value * scale).roundToLong() / scale
        val normalized = if (rounded == -0.0) 0.0 else rounded
        val raw = String.format(Locale.US, "%.${decimals}f", normalized)
        return if (raw.contains('.')) {
            raw.trimEnd('0').trimEnd('.')
        } else {
            raw
        }
    }

    private fun decimalsForStep(step: Double): Int {
        val absStep = abs(step)
        return when {
            absStep > 0.0 && absStep < 0.005 -> 3
            absStep > 0.0 && absStep < 0.01 -> 3
            absStep > 0.0 && absStep < 0.1 -> 2
            absStep > 0.0 && absStep < 1.0 -> 1
            else -> 0
        }
    }

    fun formatLimits(spec: AndroidBmsParamSpec): String? {
        if (spec.dataType != AndroidParamDataType.NUMBER) return null
        if (spec.maxAllowed <= spec.minAllowed) return null
        val minText = formatCleanNumber(spec.minAllowed, spec.step)
        val maxText = formatCleanNumber(spec.maxAllowed, spec.step)
        val unitSuffix = if (spec.unit.isNotBlank()) " ${spec.unit}" else ""
        return "$minText – $maxText$unitSuffix"
    }

    fun formatRegisterTag(
        spec: AndroidBmsParamSpec,
        version: JkProtocolVersion = JkProtocolVersion.JK02_32S
    ): String? {
        if (spec.verifySource == "ack_only") {
            val reg = spec.resolveRegister(version)
            return if (reg != null) {
                "Reg 0x${reg.toString(16).uppercase(Locale.US).padStart(2, '0')} · ACK"
            } else {
                "ACK only"
            }
        }
        val reg = spec.resolveRegister(version) ?: return null
        return "Reg 0x${reg.toString(16).uppercase(Locale.US).padStart(2, '0')}"
    }

    fun formatDisplayValue(rawValue: String?, spec: AndroidBmsParamSpec): String {
        val trimmed = rawValue?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "--") return "--"
        return when (spec.dataType) {
            AndroidParamDataType.BOOLEAN -> when (trimmed.lowercase(Locale.US)) {
                "true", "on", "1" -> "ON"
                "false", "off", "0" -> "OFF"
                else -> trimmed
            }
            AndroidParamDataType.NUMBER -> {
                val parsed = trimmed.toDoubleOrNull()
                if (parsed != null) formatCleanNumber(parsed, spec.step) else trimmed
            }
            AndroidParamDataType.ENUM, AndroidParamDataType.STRING -> trimmed
        }
    }

    fun formatDisplayValueWithUnit(rawValue: String?, spec: AndroidBmsParamSpec): String {
        val display = formatDisplayValue(rawValue, spec)
        if (display == "--") return "--"
        return if (spec.dataType == AndroidParamDataType.NUMBER && spec.unit.isNotBlank()) {
            "$display ${spec.unit}"
        } else {
            display
        }
    }

    fun stepValue(
        spec: AndroidBmsParamSpec,
        currentInput: String,
        direction: Int
    ): String {
        if (spec.dataType != AndroidParamDataType.NUMBER || spec.step <= 0.0 || direction == 0) {
            return currentInput
        }
        val base = currentInput.trim().toDoubleOrNull() ?: spec.minAllowed
        val stepped = base + (spec.step * if (direction > 0) 1.0 else -1.0)
        val clamped = if (spec.maxAllowed > spec.minAllowed) {
            stepped.coerceIn(spec.minAllowed, spec.maxAllowed)
        } else {
            stepped
        }
        return formatCleanNumber(clamped, spec.step)
    }

    fun formatValueDelta(
        spec: AndroidBmsParamSpec,
        prevValue: String?,
        nextValue: String?
    ): String? {
        if (spec.dataType != AndroidParamDataType.NUMBER) return null
        val prev = prevValue?.trim()?.toDoubleOrNull() ?: return null
        val next = nextValue?.trim()?.toDoubleOrNull() ?: return null
        val diff = next - prev
        if (abs(diff) < 1e-9) return "No change"
        val sign = if (diff > 0.0) "+" else ""
        val unitSuffix = if (spec.unit.isNotBlank()) " ${spec.unit}" else ""
        return "$sign${formatCleanNumber(diff, spec.step)}$unitSuffix"
    }

    fun resolveCommandSummary(
        paramId: String,
        commands: List<RemoteCommandRecord>,
        syncError: String? = null
    ): ParamCommandSummary {
        val matching = commands.filter { it.paramId == paramId }
        val latest = matching.maxWithOrNull(
            compareBy<RemoteCommandRecord> { it.updatedAtMs ?: Long.MIN_VALUE }
                .thenBy { -matching.indexOf(it) }
        )
        if (latest == null) {
            return if (!syncError.isNullOrBlank()) {
                ParamCommandSummary(
                    stage = ParamCommandStage.SYNC_ERROR,
                    badgeLabel = "Sync Error",
                    detailText = syncError
                )
            } else {
                ParamCommandSummary(
                    stage = ParamCommandStage.NONE,
                    badgeLabel = "Synced"
                )
            }
        }

        val confirmed = RemoteFreshnessEvaluator.isCommandConfirmedSuccess(latest.status, latest.verifiedValue)
        return when {
            confirmed -> ParamCommandSummary(
                stage = ParamCommandStage.VERIFIED_READBACK,
                badgeLabel = "Verified",
                detailText = "Readback: ${latest.verifiedValue}",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                verifiedValue = latest.verifiedValue,
                isConfirmed = true
            )
            latest.status == "verified_readback" && latest.verifiedValue.isNullOrBlank() -> ParamCommandSummary(
                stage = ParamCommandStage.ACKNOWLEDGED,
                badgeLabel = "Awaiting Readback",
                detailText = "Status received without physical readback value",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
            latest.status == "acknowledged" -> ParamCommandSummary(
                stage = ParamCommandStage.ACKNOWLEDGED,
                badgeLabel = "Acknowledged",
                detailText = "Awaiting physical BMS readback verification",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
            latest.status == "sent_to_bms" -> ParamCommandSummary(
                stage = ParamCommandStage.SENT_TO_BMS,
                badgeLabel = "Sent to BMS",
                detailText = "Requested: ${latest.requestedValue}",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
            latest.status == "pending_validation" || latest.status == "pending_gateway" -> ParamCommandSummary(
                stage = ParamCommandStage.PENDING_GATEWAY,
                badgeLabel = if (latest.status == "pending_validation") "Validating" else "Pending Gateway",
                detailText = "Queued: ${latest.requestedValue}",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
            latest.status == "rejected" || latest.status == "failed_offline" || latest.status == "expired" -> ParamCommandSummary(
                stage = ParamCommandStage.FAILED_OR_REJECTED,
                badgeLabel = RemoteFreshnessEvaluator.commandStatusLabel(latest.status),
                detailText = latest.errorMessage ?: "Command did not complete on physical BMS",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                errorMessage = latest.errorMessage,
                isConfirmed = false
            )
            !syncError.isNullOrBlank() -> ParamCommandSummary(
                stage = ParamCommandStage.SYNC_ERROR,
                badgeLabel = "Sync Error",
                detailText = syncError,
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
            else -> ParamCommandSummary(
                stage = ParamCommandStage.PENDING_GATEWAY,
                badgeLabel = RemoteFreshnessEvaluator.commandStatusLabel(latest.status),
                detailText = "Requested: ${latest.requestedValue}",
                commandId = latest.commandId,
                requestedValue = latest.requestedValue,
                isConfirmed = false
            )
        }
    }

    fun computeQueueCounts(commands: List<RemoteCommandRecord>): QueueLifecycleCounts {
        var pending = 0
        var inProgress = 0
        var acknowledged = 0
        var verified = 0
        var failed = 0
        var expired = 0
        commands.forEach { cmd ->
            when {
                RemoteFreshnessEvaluator.isCommandConfirmedSuccess(cmd.status, cmd.verifiedValue) -> verified++
                cmd.status == "expired" -> expired++
                cmd.status == "rejected" || cmd.status == "failed_offline" -> failed++
                cmd.status == "acknowledged" ||
                    (cmd.status == "verified_readback" && cmd.verifiedValue.isNullOrBlank()) -> acknowledged++
                cmd.status == "sent_to_bms" -> inProgress++
                else -> pending++
            }
        }
        return QueueLifecycleCounts(
            pending = pending,
            inProgress = inProgress,
            acknowledged = acknowledged,
            verified = verified,
            failed = failed,
            expired = expired
        )
    }

    fun lifecycleStepIndex(status: String, verifiedValue: String?): Int = when {
        RemoteFreshnessEvaluator.isCommandConfirmedSuccess(status, verifiedValue) -> 3
        status == "rejected" || status == "failed_offline" || status == "expired" -> -1
        status == "sent_to_bms" || status == "acknowledged" ||
            (status == "verified_readback" && verifiedValue.isNullOrBlank()) -> 2
        status == "pending_gateway" -> 1
        else -> 0
    }

    fun categoryCountMap(specs: List<AndroidBmsParamSpec>): Map<AndroidConfigCategory, Int> =
        AndroidConfigCategory.entries.associateWith { cat -> specs.count { it.category == cat } }

    fun criticalCountInCategory(
        category: AndroidConfigCategory,
        specs: List<AndroidBmsParamSpec>
    ): Int = specs.count { it.category == category && it.criticalSafety }

    fun matchesFilter(
        spec: AndroidBmsParamSpec,
        filter: ConfigParamFilter,
        summary: ParamCommandSummary
    ): Boolean = when (filter) {
        ConfigParamFilter.ALL -> true
        ConfigParamFilter.CRITICAL -> spec.criticalSafety
        ConfigParamFilter.PENDING -> summary.stage == ParamCommandStage.PENDING_GATEWAY ||
            summary.stage == ParamCommandStage.SENT_TO_BMS ||
            summary.stage == ParamCommandStage.ACKNOWLEDGED
        ConfigParamFilter.READ_ONLY -> spec.readOnly
    }

    fun requiresSafetyConfirmation(
        spec: AndroidBmsParamSpec,
        checkResult: SafetyCheckResult
    ): Boolean = spec.criticalSafety || checkResult is SafetyCheckResult.Warning

    fun formatRelativeTimestamp(tsMs: Long?, nowMs: Long): String {
        if (tsMs == null || tsMs <= 0L) return "No timestamp"
        val ageMs = (nowMs - tsMs).coerceAtLeast(0L)
        return "${RemoteFreshnessEvaluator.formatAge(ageMs)} ago"
    }
}
