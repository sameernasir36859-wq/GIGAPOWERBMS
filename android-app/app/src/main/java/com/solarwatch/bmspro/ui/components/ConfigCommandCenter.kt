package com.solarwatch.bmspro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.protocol.AndroidBmsParamSpec
import com.solarwatch.bmspro.protocol.AndroidBmsParameterCatalog
import com.solarwatch.bmspro.protocol.AndroidConfigCategory
import com.solarwatch.bmspro.protocol.AndroidParamDataType
import com.solarwatch.bmspro.protocol.JkProtocolVersion
import com.solarwatch.bmspro.safety.Chemistry
import com.solarwatch.bmspro.safety.SafetyCheckResult
import com.solarwatch.bmspro.safety.SafetyEngine
import com.solarwatch.bmspro.sync.RemoteCommandRecord
import com.solarwatch.bmspro.sync.RemoteDashboardSnapshot
import com.solarwatch.bmspro.sync.RemoteFreshnessEvaluator
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import kotlinx.coroutines.launch
import java.util.Locale

private data class ObsidianConfigTokens(
    val isDark: Boolean,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val cardBg: Color,
    val recessedBg: Color,
    val sheetBg: Color,
    val hairline: Color,
    val emerald: Color,
    val emeraldBright: Color,
    val cyan: Color,
    val cyanBright: Color,
    val amber: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

@Composable
private fun rememberConfigTokens(): ObsidianConfigTokens {
    val p = LocalGigaPowerPalette.current
    return remember(p) {
        if (p.isDark) {
            ObsidianConfigTokens(
                isDark = true,
                surfaceTop = Color(0xFF0D141B),
                surfaceBottom = Color(0xFF080D12),
                cardBg = Color(0xFF0C1218),
                recessedBg = Color(0xFF070B0F),
                sheetBg = Color(0xFF0B1117),
                hairline = Color(0xFF1E2B38),
                emerald = Color(0xFF10B981),
                emeraldBright = Color(0xFF34D399),
                cyan = Color(0xFF06B6D4),
                cyanBright = Color(0xFF22D3EE),
                amber = Color(0xFFF59E0B),
                danger = Color(0xFFEF4444),
                textPrimary = Color(0xFFF1F5F9),
                textSecondary = Color(0xFFCBD5E1),
                textMuted = Color(0xFF8B9BB0)
            )
        } else {
            ObsidianConfigTokens(
                isDark = false,
                surfaceTop = p.surface,
                surfaceBottom = p.inset,
                cardBg = p.surface,
                recessedBg = p.inset,
                sheetBg = p.surface,
                hairline = p.border,
                emerald = Color(0xFF059669),
                emeraldBright = Color(0xFF10B981),
                cyan = Color(0xFF0891B2),
                cyanBright = Color(0xFF06B6D4),
                amber = Color(0xFFD97706),
                danger = Color(0xFFDC2626),
                textPrimary = p.textPrimary,
                textSecondary = p.textPrimary.copy(alpha = 0.85f),
                textMuted = p.textMuted
            )
        }
    }
}

private fun iconForCategory(category: AndroidConfigCategory): ImageVector = when (category) {
    AndroidConfigCategory.BATTERY -> Icons.Rounded.BatteryChargingFull
    AndroidConfigCategory.BALANCING -> Icons.Rounded.CompareArrows
    AndroidConfigCategory.VOLTAGE -> Icons.Rounded.Bolt
    AndroidConfigCategory.CURRENT -> Icons.Rounded.ElectricBolt
    AndroidConfigCategory.TEMPERATURE -> Icons.Rounded.Thermostat
    AndroidConfigCategory.SLEEP_HW -> Icons.Rounded.DarkMode
    AndroidConfigCategory.COMMS -> Icons.Rounded.SettingsInputComponent
    AndroidConfigCategory.CALIBRATION -> Icons.Rounded.Straighten
}

@Composable
fun ConfigCommandCenterSection(
    snap: RemoteDashboardSnapshot,
    gatewayOnline: Boolean,
    onDispatchCommand: suspend (paramId: String, targetName: String, prevVal: String, nextVal: String) -> Result<String>
) {
    val t = rememberConfigTokens()
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(AndroidConfigCategory.VOLTAGE) }
    var selectedFilter by remember { mutableStateOf(ConfigParamFilter.ALL) }
    var editingSpec by remember { mutableStateOf<AndroidBmsParamSpec?>(null) }
    var editInput by remember { mutableStateOf("") }
    var safetyAcknowledged by remember { mutableStateOf(false) }
    var dispatchError by remember { mutableStateOf<String?>(null) }
    var pendingMosfetToggle by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var cutoffConfirmText by remember { mutableStateOf("") }
    var queueExpanded by remember { mutableStateOf(true) }

    val activeParams = snap.activeConfig?.parameters.orEmpty()
    val chemistry = when (snap.activeConfig?.chemistry?.uppercase(Locale.US)) {
        "NCM" -> Chemistry.NCM
        "LTO" -> Chemistry.LTO
        else -> Chemistry.LFP
    }
    val cellCountLabel = snap.activeConfig?.cellCount?.takeIf { it > 0 }?.let { "${it}S" }
    val syncError = listOfNotNull(
        snap.lastCommandError?.takeIf { it.isNotBlank() },
        snap.lastRtdbError?.takeIf { it.isNotBlank() }
    ).firstOrNull()

    val canSend = snap.auth.signedIn &&
        snap.auth.emailVerified &&
        !snap.selectedDeviceId.isNullOrBlank() &&
        gatewayOnline &&
        !snap.commandDispatchBusy

    val disabledReason = when {
        !snap.auth.signedIn -> "Sign in to edit BMS settings"
        !snap.auth.emailVerified -> "Verify your email to send commands"
        snap.selectedDeviceId.isNullOrBlank() -> "Select a BMS gateway device"
        !gatewayOnline -> "Gateway offline — edits locked"
        snap.commandDispatchBusy -> "Queuing command..."
        else -> null
    }

    val queueCounts = remember(snap.remoteCommands) {
        ConfigCommandCenterPresenter.computeQueueCounts(snap.remoteCommands)
    }
    val categoryCounts = remember {
        ConfigCommandCenterPresenter.categoryCountMap(AndroidBmsParameterCatalog.ALL_PARAMS)
    }

    val sectionController = LocalSectionCollapseController.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Command Center Header
        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.CONFIG_COMMAND_HERO,
            title = "Config Command Center",
            summary = listOfNotNull(
                snap.activeConfig?.chemistry?.takeIf { it.isNotBlank() }?.uppercase(Locale.US),
                cellCountLabel,
                if (gatewayOnline) "Gateway Ready" else "Gateway Offline"
            ).joinToString(" · "),
            badgeText = if (gatewayOnline) "READY" else "LOCKED",
            badgeColor = if (gatewayOnline) t.emeraldBright else t.amber,
            borderColor = if (!syncError.isNullOrBlank()) t.danger.copy(alpha = 0.6f) else null,
            contentPadding = 10.dp,
            persistentAlertContent = if (!syncError.isNullOrBlank() || !disabledReason.isNullOrBlank()) {
                {
                    PersistentSectionAlert(
                        text = syncError ?: disabledReason.orEmpty(),
                        accentColor = if (!syncError.isNullOrBlank()) t.danger else t.amber
                    )
                }
            } else null
        ) {
            CommandCenterHeroCard(
                tokens = t,
                gatewayOnline = gatewayOnline,
                chemistryLabel = snap.activeConfig?.chemistry?.takeIf { it.isNotBlank() }?.uppercase(Locale.US),
                cellCountLabel = cellCountLabel,
                activeConfigUpdatedMs = snap.activeConfig?.updatedAtMs,
                serverNowMs = snap.serverNowMs,
                queueCounts = queueCounts,
                disabledReason = disabledReason,
                syncError = syncError,
                lastCommandMessage = snap.lastCommandMessage
            )
        }

        // 2. Remote MOSFET & Balancer Quick Control Deck
        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.CONFIG_MOSFET_DECK,
            title = "MOSFET & Balancer Quick Deck",
            summary = "CHG ${when (snap.latestTelemetry?.chargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" }} · DSG ${when (snap.latestTelemetry?.dischargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" }} · BAL ${when (snap.latestTelemetry?.balancerEnabled) { true -> "ON"; false -> "OFF"; null -> "--" }}",
            badgeText = if (canSend) "LIVE" else "LOCKED",
            badgeColor = if (canSend) t.emeraldBright else t.amber,
            contentPadding = 10.dp
        ) {
            MosfetControlDeckCard(
                tokens = t,
                chargeOn = snap.latestTelemetry?.chargeMosfetOn,
                dischargeOn = snap.latestTelemetry?.dischargeMosfetOn,
                balancerOn = snap.latestTelemetry?.balancerEnabled,
                canSend = canSend,
                disabledReason = disabledReason,
                commands = snap.remoteCommands,
                onToggleCharge = {
                    val nextOn = !(snap.latestTelemetry?.chargeMosfetOn ?: true)
                    pendingMosfetToggle = Triple("charge_mosfet", "Charge MOSFET", nextOn)
                    cutoffConfirmText = ""
                },
                onToggleDischarge = {
                    val nextOn = !(snap.latestTelemetry?.dischargeMosfetOn ?: true)
                    pendingMosfetToggle = Triple("discharge_mosfet", "Discharge MOSFET", nextOn)
                    cutoffConfirmText = ""
                },
                onToggleBalancer = {
                    val prev = snap.latestTelemetry?.balancerEnabled ?: false
                    val nextOn = !prev
                    scope.launch {
                        onDispatchCommand("balancer_enabled", "Active Balancer", prev.toString(), nextOn.toString())
                    }
                }
            )
        }

        // 3. Modern Category Navigation & Filter Strip
        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.CONFIG_CATEGORIES,
            title = "Categories & Filters",
            summary = "${selectedCategory.label} · ${selectedFilter.label}",
            badgeText = selectedCategory.label.uppercase(Locale.US),
            badgeColor = t.cyanBright,
            contentPadding = 10.dp
        ) {
            CategoryNavigationSection(
                tokens = t,
                selectedCategory = selectedCategory,
                categoryCounts = categoryCounts,
                onSelectCategory = { selectedCategory = it },
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilter = it }
            )
        }

        // 4. Parameter Cards List
        val paramsInCat = remember(selectedCategory) {
            AndroidBmsParameterCatalog.ALL_PARAMS.filter { it.category == selectedCategory }
        }
        val filteredParams = remember(paramsInCat, selectedFilter, snap.remoteCommands, syncError) {
            paramsInCat.filter { spec ->
                val summary = ConfigCommandCenterPresenter.resolveCommandSummary(
                    paramId = spec.id,
                    commands = snap.remoteCommands,
                    syncError = syncError
                )
                ConfigCommandCenterPresenter.matchesFilter(spec, selectedFilter, summary)
            }
        }

        CollapsibleSectionCard(
            sectionKey = AppSectionKeys.CONFIG_PARAMETERS,
            title = "${selectedCategory.label} Parameters",
            summary = "${filteredParams.size} of ${paramsInCat.size} shown",
            badgeText = "${filteredParams.size}/${paramsInCat.size}",
            badgeColor = t.cyanBright,
            icon = iconForCategory(selectedCategory),
            iconTint = t.cyanBright,
            contentPadding = 10.dp
        ) {
            if (filteredParams.isEmpty()) {
                Surface(
                    color = t.cardBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, t.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = t.cyanBright.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "No ${selectedFilter.label.lowercase(Locale.US)} parameters in ${selectedCategory.label}.",
                            color = t.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        TextButton(onClick = { selectedFilter = ConfigParamFilter.ALL }) {
                            Text("Show all ${paramsInCat.size} parameters", color = t.cyanBright, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                filteredParams.forEach { spec ->
                    val currentVal = activeParams[spec.id]
                    val summary = ConfigCommandCenterPresenter.resolveCommandSummary(
                        paramId = spec.id,
                        commands = snap.remoteCommands,
                        syncError = syncError
                    )
                    ParameterCommandCard(
                        tokens = t,
                        spec = spec,
                        rawCloudValue = currentVal,
                        summary = summary,
                        canSend = canSend,
                        onEdit = {
                            editingSpec = spec
                            editInput = if (currentVal.isNullOrBlank() || currentVal == "--") {
                                when (spec.dataType) {
                                    AndroidParamDataType.BOOLEAN -> "true"
                                    AndroidParamDataType.ENUM -> spec.enumOptions.firstOrNull().orEmpty()
                                    else -> ""
                                }
                            } else {
                                currentVal
                            }
                            safetyAcknowledged = false
                            dispatchError = null
                        }
                    )
                }
            }
        }

        // 5. Remote Command Queue & Lifecycle Tracker (persisted across restarts)
        val queueExpandedPersisted = sectionController.isExpanded(AppSectionKeys.CONFIG_COMMAND_QUEUE)
        CommandQueueLifecycleCard(
            tokens = t,
            commands = snap.remoteCommands,
            counts = queueCounts,
            expanded = queueExpandedPersisted,
            onToggleExpanded = {
                sectionController.toggle(AppSectionKeys.CONFIG_COMMAND_QUEUE)
                queueExpanded = sectionController.isExpanded(AppSectionKeys.CONFIG_COMMAND_QUEUE)
            }
        )
    }

    // 6. Premium Parameter Editing ModalBottomSheet
    editingSpec?.let { spec ->
        val rawCurrent = activeParams[spec.id]
        val latestSummary = ConfigCommandCenterPresenter.resolveCommandSummary(
            paramId = spec.id,
            commands = snap.remoteCommands,
            syncError = syncError
        )
        ParameterEditorBottomSheet(
            tokens = t,
            spec = spec,
            rawCurrentValue = rawCurrent,
            latestSummary = latestSummary,
            inputValue = editInput,
            currentParams = activeParams,
            chemistry = chemistry,
            safetyAcknowledged = safetyAcknowledged,
            canSend = canSend,
            busy = snap.commandDispatchBusy,
            dispatchError = dispatchError,
            onInputChange = {
                editInput = it
                safetyAcknowledged = false
                dispatchError = null
            },
            onAcknowledgedChange = { safetyAcknowledged = it },
            onDismiss = { editingSpec = null },
            onApplyAndQueue = { checkResult ->
                if (checkResult !is SafetyCheckResult.Blocked) {
                    val prev = rawCurrent ?: ""
                    val nextVal = editInput.trim()
                    scope.launch {
                        val result = onDispatchCommand(spec.id, spec.name, prev, nextVal)
                        if (result.isSuccess) {
                            editingSpec = null
                        } else {
                            dispatchError = result.exceptionOrNull()?.message ?: "Failed to queue command."
                        }
                    }
                }
            }
        )
    }

    // 7. MOSFET Safety Confirmation Dialog (preserves typed CONFIRM OFF guard)
    pendingMosfetToggle?.let { (paramId, name, nextOn) ->
        MosfetSafetyConfirmDialog(
            tokens = t,
            name = name,
            nextOn = nextOn,
            confirmText = cutoffConfirmText,
            onConfirmTextChange = { cutoffConfirmText = it },
            onDismiss = { pendingMosfetToggle = null },
            onConfirm = {
                pendingMosfetToggle = null
                scope.launch {
                    onDispatchCommand(paramId, name, (!nextOn).toString(), nextOn.toString())
                }
            }
        )
    }
}

@Composable
private fun CommandCenterHeroCard(
    tokens: ObsidianConfigTokens,
    gatewayOnline: Boolean,
    chemistryLabel: String?,
    cellCountLabel: String?,
    activeConfigUpdatedMs: Long?,
    serverNowMs: Long,
    queueCounts: QueueLifecycleCounts,
    disabledReason: String?,
    syncError: String?,
    lastCommandMessage: String?
) {
    val statusColor by animateColorAsState(
        targetValue = if (gatewayOnline) tokens.emeraldBright else tokens.danger,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "gwStatusColor"
    )
    val borderColor = if (gatewayOnline) {
        tokens.emerald.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)
    } else {
        tokens.amber.copy(alpha = 0.55f)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tokens.surfaceTop, tokens.surfaceBottom)
                    )
                )
                .padding(16.dp)
                .animateContentSize(animationSpec = tween(220))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            tokens.emerald.copy(alpha = 0.22f),
                                            tokens.cyan.copy(alpha = 0.18f)
                                        )
                                    )
                                )
                                .border(1.dp, tokens.emerald.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = tokens.emeraldBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "BMS Command Center",
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                if (chemistryLabel != null) append(chemistryLabel)
                                if (cellCountLabel != null) {
                                    if (isNotEmpty()) append(" · ")
                                    append(cellCountLabel)
                                }
                                if (isNotEmpty()) append(" · ")
                                append(ConfigCommandCenterPresenter.formatRelativeTimestamp(activeConfigUpdatedMs, serverNowMs))
                            }
                            Text(
                                text = meta,
                                color = tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    StatusTagBadge(
                        text = if (gatewayOnline) "READY" else "OFFLINE",
                        color = statusColor,
                        leadingDot = true
                    )
                }

                // Queue Metrics Strip (strictly separated lifecycle states)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "PENDING",
                            value = queueCounts.pending.toString(),
                            accent = if (queueCounts.pending > 0) tokens.amber else tokens.textMuted
                        )
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "IN PROGRESS",
                            value = queueCounts.inProgress.toString(),
                            accent = if (queueCounts.inProgress > 0) tokens.cyanBright else tokens.textMuted
                        )
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "ACK",
                            value = queueCounts.acknowledged.toString(),
                            accent = if (queueCounts.acknowledged > 0) tokens.cyanBright else tokens.textMuted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "VERIFIED",
                            value = queueCounts.verified.toString(),
                            accent = if (queueCounts.verified > 0) tokens.emeraldBright else tokens.textMuted
                        )
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "FAILED",
                            value = queueCounts.failed.toString(),
                            accent = if (queueCounts.failed > 0) tokens.danger else tokens.textMuted
                        )
                        HeroMetricTile(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            label = "EXPIRED",
                            value = queueCounts.expired.toString(),
                            accent = if (queueCounts.expired > 0) tokens.amber else tokens.textMuted
                        )
                    }
                }

                Text(
                    text = "Authenticated commands queue in Firebase RTDB for your Gateway phone to write to the JK BMS. Success is shown only after authorized physical readback is verified.",
                    color = tokens.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                // Sync Error Banner
                AnimatedVisibility(
                    visible = !syncError.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    InlineStatusBanner(
                        icon = Icons.Rounded.ErrorOutline,
                        text = "Sync Error: ${syncError.orEmpty()}",
                        color = tokens.danger,
                        tokens = tokens
                    )
                }

                // Disabled / Readiness Notice
                AnimatedVisibility(
                    visible = disabledReason != null && syncError.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    InlineStatusBanner(
                        icon = Icons.Rounded.CloudOff,
                        text = disabledReason.orEmpty(),
                        color = tokens.amber,
                        tokens = tokens
                    )
                }

                // Last Command Ribbon
                AnimatedVisibility(
                    visible = !lastCommandMessage.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.recessedBg)
                            .border(1.dp, tokens.cyan.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = tokens.cyanBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = lastCommandMessage.orEmpty(),
                            color = tokens.cyanBright,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    modifier: Modifier,
    tokens: ObsidianConfigTokens,
    label: String,
    value: String,
    accent: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.recessedBg)
            .border(1.dp, tokens.hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Text(
            text = label,
            color = tokens.textMuted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun MosfetControlDeckCard(
    tokens: ObsidianConfigTokens,
    chargeOn: Boolean?,
    dischargeOn: Boolean?,
    balancerOn: Boolean?,
    canSend: Boolean,
    disabledReason: String?,
    commands: List<RemoteCommandRecord>,
    onToggleCharge: () -> Unit,
    onToggleDischarge: () -> Unit,
    onToggleBalancer: () -> Unit
) {
    val chgSummary = ConfigCommandCenterPresenter.resolveCommandSummary("charge_mosfet", commands)
    val dsgSummary = ConfigCommandCenterPresenter.resolveCommandSummary("discharge_mosfet", commands)
    val balSummary = ConfigCommandCenterPresenter.resolveCommandSummary("balancer_enabled", commands)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tokens.cardBg),
        border = BorderStroke(1.dp, tokens.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = tokens.emeraldBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Hardware Control Deck",
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Text(
                    text = if (canSend) "MOSFET Guard Active" else "Locked",
                    color = if (canSend) tokens.textMuted else tokens.amber,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CommandSwitchTile(
                    modifier = Modifier.weight(1f),
                    tokens = tokens,
                    label = "CHARGE",
                    isOn = chargeOn,
                    activeColor = tokens.emeraldBright,
                    enabled = canSend,
                    pendingStage = chgSummary.stage,
                    onClick = onToggleCharge
                )
                CommandSwitchTile(
                    modifier = Modifier.weight(1f),
                    tokens = tokens,
                    label = "DISCHARGE",
                    isOn = dischargeOn,
                    activeColor = tokens.cyanBright,
                    enabled = canSend,
                    pendingStage = dsgSummary.stage,
                    onClick = onToggleDischarge
                )
                CommandSwitchTile(
                    modifier = Modifier.weight(1f),
                    tokens = tokens,
                    label = "BALANCER",
                    isOn = balancerOn,
                    activeColor = tokens.amber,
                    enabled = canSend,
                    pendingStage = balSummary.stage,
                    onClick = onToggleBalancer
                )
            }

            if (!canSend && disabledReason != null) {
                Text(
                    text = disabledReason,
                    color = tokens.textMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun CommandSwitchTile(
    modifier: Modifier,
    tokens: ObsidianConfigTokens,
    label: String,
    isOn: Boolean?,
    activeColor: Color,
    enabled: Boolean,
    pendingStage: ParamCommandStage,
    onClick: () -> Unit
) {
    val isInFlight = pendingStage == ParamCommandStage.PENDING_GATEWAY ||
        pendingStage == ParamCommandStage.SENT_TO_BMS ||
        pendingStage == ParamCommandStage.ACKNOWLEDGED
    val borderColor by animateColorAsState(
        targetValue = when {
            isInFlight -> tokens.amber.copy(alpha = 0.7f)
            isOn == true -> activeColor.copy(alpha = 0.55f)
            else -> tokens.hairline
        },
        animationSpec = tween(220),
        label = "switchBorder_$label"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isOn == true -> activeColor.copy(alpha = if (tokens.isDark) 0.14f else 0.10f)
            else -> tokens.recessedBg
        },
        animationSpec = tween(220),
        label = "switchBg_$label"
    )
    val stateText = when {
        isInFlight -> "PENDING"
        isOn == true -> "ON"
        isOn == false -> "OFF"
        else -> "--"
    }
    val stateColor = when {
        isInFlight -> tokens.amber
        isOn == true -> activeColor
        isOn == false -> tokens.danger
        else -> tokens.textMuted
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 66.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (enabled) stateColor else stateColor.copy(alpha = 0.45f))
                )
                Text(
                    text = stateText,
                    color = if (enabled) stateColor else stateColor.copy(alpha = 0.55f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Text(
                text = label,
                color = if (enabled) tokens.textSecondary else tokens.textMuted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryNavigationSection(
    tokens: ObsidianConfigTokens,
    selectedCategory: AndroidConfigCategory,
    categoryCounts: Map<AndroidConfigCategory, Int>,
    onSelectCategory: (AndroidConfigCategory) -> Unit,
    selectedFilter: ConfigParamFilter,
    onSelectFilter: (ConfigParamFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Horizontal Category Rail (zero clipped tabs, full readable labels + counts)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AndroidConfigCategory.entries.forEach { category ->
                val selected = selectedCategory == category
                val count = categoryCounts[category] ?: 0
                val criticalCount = remember(category) {
                    ConfigCommandCenterPresenter.criticalCountInCategory(category, AndroidBmsParameterCatalog.ALL_PARAMS)
                }
                val bgColor by animateColorAsState(
                    targetValue = if (selected) tokens.cyan.copy(alpha = if (tokens.isDark) 0.18f else 0.14f) else tokens.cardBg,
                    animationSpec = tween(200),
                    label = "catBg_${category.name}"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) tokens.cyanBright.copy(alpha = 0.72f) else tokens.hairline,
                    animationSpec = tween(200),
                    label = "catBorder_${category.name}"
                )

                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(13.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = iconForCategory(category),
                            contentDescription = null,
                            tint = if (selected) tokens.cyanBright else tokens.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = category.label,
                            color = if (selected) tokens.textPrimary else tokens.textSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (selected) tokens.cyan.copy(alpha = 0.25f) else tokens.recessedBg
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = count.toString(),
                                color = if (selected) tokens.cyanBright else tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (criticalCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(tokens.amber)
                            )
                        }
                    }
                }
            }
        }

        // Compact Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConfigParamFilter.entries.forEach { filter ->
                val active = selectedFilter == filter
                Surface(
                    onClick = { onSelectFilter(filter) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (active) tokens.emerald.copy(alpha = if (tokens.isDark) 0.18f else 0.14f) else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (active) tokens.emeraldBright.copy(alpha = 0.65f) else tokens.hairline
                    ),
                    modifier = Modifier.heightIn(min = 34.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = tokens.emeraldBright,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = filter.label,
                            color = if (active) tokens.emeraldBright else tokens.textMuted,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParameterCommandCard(
    tokens: ObsidianConfigTokens,
    spec: AndroidBmsParamSpec,
    rawCloudValue: String?,
    summary: ParamCommandSummary,
    canSend: Boolean,
    onEdit: () -> Unit
) {
    val tier = ConfigCommandCenterPresenter.tierOf(spec)
    val accentColor = when (tier) {
        ParameterTier.CRITICAL_SAFETY -> tokens.amber
        ParameterTier.PROTECTION -> tokens.cyanBright
        ParameterTier.STANDARD -> tokens.emeraldBright
        ParameterTier.READ_ONLY -> tokens.textMuted
    }
    val borderColor = when {
        summary.stage == ParamCommandStage.FAILED_OR_REJECTED || summary.stage == ParamCommandStage.SYNC_ERROR ->
            tokens.danger.copy(alpha = 0.5f)
        summary.stage == ParamCommandStage.VERIFIED_READBACK && summary.isConfirmed ->
            tokens.emerald.copy(alpha = 0.45f)
        tier == ParameterTier.CRITICAL_SAFETY ->
            tokens.amber.copy(alpha = if (tokens.isDark) 0.34f else 0.48f)
        else -> tokens.hairline
    }

    val abbr = ConfigCommandCenterPresenter.abbreviationFor(spec)
    val registerTag = ConfigCommandCenterPresenter.formatRegisterTag(spec, JkProtocolVersion.JK02_32S)
    val limitsText = ConfigCommandCenterPresenter.formatLimits(spec)
    val cloudDisplay = ConfigCommandCenterPresenter.formatDisplayValueWithUnit(rawCloudValue, spec)
    val readbackDisplay = when {
        summary.isConfirmed && !summary.verifiedValue.isNullOrBlank() ->
            ConfigCommandCenterPresenter.formatDisplayValueWithUnit(summary.verifiedValue, spec)
        summary.stage == ParamCommandStage.PENDING_GATEWAY ||
            summary.stage == ParamCommandStage.SENT_TO_BMS ||
            summary.stage == ParamCommandStage.ACKNOWLEDGED -> summary.badgeLabel
        summary.stage == ParamCommandStage.FAILED_OR_REJECTED -> summary.badgeLabel
        summary.stage == ParamCommandStage.SYNC_ERROR -> "Sync error"
        else -> "No recent write"
    }
    val readbackColor = colorForCommandStage(tokens, summary.stage)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = tokens.cardBg),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(180))
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Subtle Tier Accent Spine
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.78f))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Top Row: Abbreviation Badge + Name + Tier Tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(accentColor.copy(alpha = 0.13f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = abbr,
                            color = accentColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = spec.name,
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusTagBadge(
                                text = ConfigCommandCenterPresenter.tierBadgeLabel(tier),
                                color = accentColor
                            )
                            if (registerTag != null) {
                                Text(
                                    text = registerTag,
                                    color = tokens.textMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Description
                Text(
                    text = spec.description,
                    color = tokens.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                // Recessed Values Row: Cloud Value vs Verified Readback Status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(tokens.recessedBg)
                        .border(1.dp, tokens.hairline, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CLOUD VALUE",
                            color = tokens.textMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = cloudDisplay,
                            color = tokens.cyanBright,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(tokens.hairline)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (summary.isConfirmed) "BMS VERIFIED" else "READBACK STATUS",
                            color = tokens.textMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = iconForCommandStage(summary.stage),
                                contentDescription = null,
                                tint = readbackColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = readbackDisplay,
                                color = readbackColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Inline Command Detail / Error if Active
                if (!summary.detailText.isNullOrBlank() && summary.stage != ParamCommandStage.NONE) {
                    Text(
                        text = summary.detailText,
                        color = readbackColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }

                // Bottom Action Row: Range Limits + Edit Affordance (>= 44.dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        if (limitsText != null) {
                            Text(
                                text = "Range: $limitsText",
                                color = tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (spec.dataType == AndroidParamDataType.ENUM && spec.enumOptions.isNotEmpty()) {
                            Text(
                                text = "${spec.enumOptions.size} options",
                                color = tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        } else if (spec.readOnly) {
                            Text(
                                text = "Hardware read-only",
                                color = tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }

                    if (spec.readOnly) {
                        StatusTagBadge(
                            text = "LOCKED",
                            color = tokens.textMuted,
                            icon = Icons.Rounded.Lock
                        )
                    } else {
                        OutlinedButton(
                            onClick = onEdit,
                            enabled = canSend,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (canSend) tokens.cyanBright.copy(alpha = 0.55f) else tokens.hairline
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = tokens.cyanBright,
                                disabledContentColor = tokens.textMuted.copy(alpha = 0.55f)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandQueueLifecycleCard(
    tokens: ObsidianConfigTokens,
    commands: List<RemoteCommandRecord>,
    counts: QueueLifecycleCounts,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tokens.cardBg),
        border = BorderStroke(1.dp, tokens.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(220))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        tint = tokens.cyanBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Command Queue & Readback (${commands.size})",
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${counts.pending} pending · ${counts.inProgress} in progress · ${counts.acknowledged} ack · ${counts.verified} verified · ${counts.failed} failed · ${counts.expired} expired",
                            color = tokens.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = tokens.textMuted
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (commands.isEmpty()) {
                        Surface(
                            color = tokens.recessedBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No remote commands queued yet. Changes are never marked successful until the gateway verifies physical JK BMS readback.",
                                color = tokens.textMuted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        commands.take(12).forEach { cmd ->
                            CommandLifecycleRow(tokens = tokens, cmd = cmd)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandLifecycleRow(
    tokens: ObsidianConfigTokens,
    cmd: RemoteCommandRecord
) {
    val isConfirmed = RemoteFreshnessEvaluator.isCommandConfirmedSuccess(cmd.status, cmd.verifiedValue)
    val isFailed = cmd.status == "rejected" || cmd.status == "failed_offline" || cmd.status == "expired"
    val stepIndex = ConfigCommandCenterPresenter.lifecycleStepIndex(cmd.status, cmd.verifiedValue)
    val statusColor = when {
        isConfirmed -> tokens.emeraldBright
        isFailed -> tokens.danger
        else -> tokens.amber
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.recessedBg)
            .border(1.dp, statusColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = cmd.targetName.ifBlank { cmd.paramId },
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = cmd.previousValue.ifBlank { "--" },
                        color = tokens.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = tokens.textMuted,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = cmd.requestedValue,
                        color = tokens.cyanBright,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
            StatusTagBadge(
                text = RemoteFreshnessEvaluator.commandStatusLabel(cmd.status).uppercase(Locale.US),
                color = statusColor,
                leadingDot = true
            )
        }

        // 4-Node Lifecycle Stepper: Cloud → Gateway → BMS → Verified
        CommandLifecycleStepper(
            tokens = tokens,
            stepIndex = stepIndex,
            isConfirmed = isConfirmed,
            isFailed = isFailed
        )

        val detail = buildString {
            append(cmd.commandId)
            if (isConfirmed && !cmd.verifiedValue.isNullOrBlank()) {
                append(" · Verified: ${cmd.verifiedValue}")
            } else if (!cmd.verifiedValue.isNullOrBlank()) {
                append(" · Readback: ${cmd.verifiedValue}")
            } else if (cmd.status == "verified_readback") {
                append(" · Readback value missing (not confirmed)")
            }
            if (!cmd.errorMessage.isNullOrBlank()) {
                append(" · ${cmd.errorMessage}")
            }
        }
        Text(
            text = detail,
            color = if (isFailed) tokens.danger else tokens.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            lineHeight = 13.sp
        )
    }
}

@Composable
private fun CommandLifecycleStepper(
    tokens: ObsidianConfigTokens,
    stepIndex: Int,
    isConfirmed: Boolean,
    isFailed: Boolean
) {
    val labels = listOf("Cloud", "Gateway", "BMS", "Verified")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { idx, label ->
            val reached = !isFailed && stepIndex >= idx
            val activeGreen = reached && (isConfirmed || idx < 3)
            val nodeColor = when {
                isFailed && idx == 0 -> tokens.danger
                isFailed -> tokens.hairline
                activeGreen && isConfirmed -> tokens.emeraldBright
                reached && idx == stepIndex && idx < 3 -> tokens.amber
                reached -> tokens.cyanBright
                else -> tokens.hairline
            }
            val textColor = when {
                isFailed && idx == 0 -> tokens.danger
                reached -> if (isConfirmed) tokens.emeraldBright else tokens.textSecondary
                else -> tokens.textMuted.copy(alpha = 0.6f)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(nodeColor)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 8.sp,
                    fontWeight = if (reached) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }

            if (idx < labels.lastIndex) {
                val lineActive = !isFailed && stepIndex > idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 3.dp)
                        .padding(bottom = 11.dp)
                        .height(2.dp)
                        .background(
                            if (lineActive) {
                                if (isConfirmed) tokens.emeraldBright.copy(alpha = 0.7f) else tokens.cyanBright.copy(alpha = 0.6f)
                            } else {
                                tokens.hairline
                            }
                        )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParameterEditorBottomSheet(
    tokens: ObsidianConfigTokens,
    spec: AndroidBmsParamSpec,
    rawCurrentValue: String?,
    latestSummary: ParamCommandSummary,
    inputValue: String,
    currentParams: Map<String, String>,
    chemistry: Chemistry,
    safetyAcknowledged: Boolean,
    canSend: Boolean,
    busy: Boolean,
    dispatchError: String?,
    onInputChange: (String) -> Unit,
    onAcknowledgedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onApplyAndQueue: (SafetyCheckResult) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tier = ConfigCommandCenterPresenter.tierOf(spec)
    val tierColor = when (tier) {
        ParameterTier.CRITICAL_SAFETY -> tokens.amber
        ParameterTier.PROTECTION -> tokens.cyanBright
        ParameterTier.STANDARD -> tokens.emeraldBright
        ParameterTier.READ_ONLY -> tokens.textMuted
    }
    val limitsText = ConfigCommandCenterPresenter.formatLimits(spec)
    val registerTag = ConfigCommandCenterPresenter.formatRegisterTag(spec, JkProtocolVersion.JK02_32S)
    val cloudDisplay = ConfigCommandCenterPresenter.formatDisplayValueWithUnit(rawCurrentValue, spec)
    val readbackDisplay = if (latestSummary.isConfirmed && !latestSummary.verifiedValue.isNullOrBlank()) {
        ConfigCommandCenterPresenter.formatDisplayValueWithUnit(latestSummary.verifiedValue, spec)
    } else {
        latestSummary.badgeLabel
    }
    val checkResult = remember(spec, inputValue, currentParams, chemistry) {
        SafetyEngine.validateParameterWrite(
            spec = spec,
            rawNextValue = inputValue,
            currentValues = currentParams,
            chemistry = chemistry,
            protocolVersion = JkProtocolVersion.JK02_32S
        )
    }
    val deltaText = ConfigCommandCenterPresenter.formatValueDelta(spec, rawCurrentValue, inputValue)
    val needsAck = ConfigCommandCenterPresenter.requiresSafetyConfirmation(spec, checkResult)
    val canApply = canSend &&
        !busy &&
        checkResult !is SafetyCheckResult.Blocked &&
        (!needsAck || safetyAcknowledged)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.sheetBg,
        contentColor = tokens.textPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tokens.hairline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusTagBadge(
                            text = ConfigCommandCenterPresenter.abbreviationFor(spec),
                            color = tierColor
                        )
                        StatusTagBadge(
                            text = ConfigCommandCenterPresenter.tierBadgeLabel(tier),
                            color = tierColor
                        )
                        if (registerTag != null) {
                            Text(
                                text = registerTag,
                                color = tokens.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Text(
                        text = spec.name,
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = spec.description,
                        color = tokens.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = tokens.textMuted
                    )
                }
            }

            // Current Cloud Value vs Latest Verified Readback
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.recessedBg)
                        .border(1.dp, tokens.hairline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "CURRENT CLOUD",
                        color = tokens.textMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = cloudDisplay,
                        color = tokens.cyanBright,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.recessedBg)
                        .border(1.dp, tokens.hairline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "VERIFIED READBACK",
                        color = tokens.textMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = readbackDisplay,
                        color = colorForCommandStage(tokens, latestSummary.stage),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = tokens.hairline)

            // Type-Aware Input Editor
            when (spec.dataType) {
                AndroidParamDataType.BOOLEAN -> {
                    Text(
                        text = "Select State",
                        color = tokens.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isTrue = inputValue.equals("true", ignoreCase = true) || inputValue == "1" || inputValue.equals("on", ignoreCase = true)
                        BooleanOptionCard(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            title = "ON",
                            subtitle = "Enable",
                            selected = isTrue,
                            accent = tokens.emeraldBright,
                            onClick = { onInputChange("true") }
                        )
                        BooleanOptionCard(
                            modifier = Modifier.weight(1f),
                            tokens = tokens,
                            title = "OFF",
                            subtitle = "Disable",
                            selected = !isTrue,
                            accent = tokens.danger,
                            onClick = { onInputChange("false") }
                        )
                    }
                }

                AndroidParamDataType.ENUM -> {
                    Text(
                        text = "Select ${spec.unit.ifBlank { "Option" }}",
                        color = tokens.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        spec.enumOptions.forEach { option ->
                            val selected = inputValue.equals(option, ignoreCase = true)
                            Surface(
                                onClick = { onInputChange(option) },
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) tokens.cyan.copy(alpha = 0.2f) else tokens.recessedBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) tokens.cyanBright else tokens.hairline
                                ),
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = tokens.cyanBright,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = option,
                                        color = if (selected) tokens.textPrimary else tokens.textSecondary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                AndroidParamDataType.NUMBER, AndroidParamDataType.STRING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "New Value (${spec.unit})",
                            color = tokens.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        if (deltaText != null) {
                            Text(
                                text = "Δ $deltaText",
                                color = if (deltaText == "No change") tokens.textMuted else tokens.cyanBright,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (spec.dataType == AndroidParamDataType.NUMBER && spec.step > 0.0) {
                            Surface(
                                onClick = {
                                    onInputChange(ConfigCommandCenterPresenter.stepValue(spec, inputValue, -1))
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.recessedBg,
                                border = BorderStroke(1.dp, tokens.hairline),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Decrease",
                                        tint = tokens.textPrimary
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = inputValue,
                            onValueChange = onInputChange,
                            singleLine = true,
                            suffix = {
                                if (spec.unit.isNotBlank()) {
                                    Text(
                                        text = spec.unit,
                                        color = tokens.textMuted,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = tokens.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (spec.dataType == AndroidParamDataType.NUMBER) {
                                    KeyboardType.Decimal
                                } else {
                                    KeyboardType.Text
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.cyanBright,
                                unfocusedBorderColor = tokens.hairline,
                                focusedContainerColor = tokens.recessedBg,
                                unfocusedContainerColor = tokens.recessedBg,
                                cursorColor = tokens.cyanBright
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )

                        if (spec.dataType == AndroidParamDataType.NUMBER && spec.step > 0.0) {
                            Surface(
                                onClick = {
                                    onInputChange(ConfigCommandCenterPresenter.stepValue(spec, inputValue, 1))
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.recessedBg,
                                border = BorderStroke(1.dp, tokens.hairline),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Increase",
                                        tint = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (limitsText != null) {
                        val stepLabel = ConfigCommandCenterPresenter.formatCleanNumber(spec.step, spec.step)
                        Text(
                            text = "Allowed: $limitsText  ·  Step: $stepLabel ${spec.unit}  ·  Profile: ${chemistry.name}",
                            color = tokens.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Live Safety Validation Feedback
            when (checkResult) {
                is SafetyCheckResult.Blocked -> {
                    InlineStatusBanner(
                        icon = Icons.Rounded.ErrorOutline,
                        text = checkResult.reason,
                        color = tokens.danger,
                        tokens = tokens
                    )
                }
                is SafetyCheckResult.Warning -> {
                    InlineStatusBanner(
                        icon = Icons.Rounded.WarningAmber,
                        text = checkResult.message,
                        color = tokens.amber,
                        tokens = tokens
                    )
                }
                SafetyCheckResult.Valid -> {
                    InlineStatusBanner(
                        icon = Icons.Rounded.VerifiedUser,
                        text = "Passes ${chemistry.name} safety validation. Physical BMS readback will confirm execution.",
                        color = tokens.emeraldBright,
                        tokens = tokens
                    )
                }
            }

            // Dispatch Error (if queue call returned failure)
            dispatchError?.let { err ->
                InlineStatusBanner(
                    icon = Icons.Rounded.ErrorOutline,
                    text = err,
                    color = tokens.danger,
                    tokens = tokens
                )
            }

            // Explicit Confirmation Checkbox for Critical / Warning Parameters
            if (needsAck && checkResult !is SafetyCheckResult.Blocked) {
                Surface(
                    onClick = { onAcknowledgedChange(!safetyAcknowledged) },
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.amber.copy(alpha = if (tokens.isDark) 0.10f else 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (safetyAcknowledged) tokens.emeraldBright.copy(alpha = 0.55f) else tokens.amber.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Checkbox(
                            checked = safetyAcknowledged,
                            onCheckedChange = onAcknowledgedChange,
                            colors = CheckboxDefaults.colors(
                                checkedColor = tokens.emerald,
                                uncheckedColor = tokens.amber
                            )
                        )
                        Text(
                            text = "I acknowledge this safety-critical BMS change will be queued for physical execution and readback verification.",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                    }
                }
            }

            // Bottom Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, tokens.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textSecondary),
                    modifier = Modifier
                        .weight(0.42f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Button(
                    onClick = { onApplyAndQueue(checkResult) },
                    enabled = canApply,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (needsAck) tokens.amber else tokens.emerald,
                        contentColor = Color(0xFF061015),
                        disabledContainerColor = tokens.hairline,
                        disabledContentColor = tokens.textMuted
                    ),
                    modifier = Modifier
                        .weight(0.58f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (busy) "Queuing..." else "Apply & Queue",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BooleanOptionCard(
    modifier: Modifier,
    tokens: ObsidianConfigTokens,
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else tokens.recessedBg,
        border = BorderStroke(1.dp, if (selected) accent else tokens.hairline),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = if (selected) accent else tokens.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = tokens.textMuted,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun MosfetSafetyConfirmDialog(
    tokens: ObsidianConfigTokens,
    name: String,
    nextOn: Boolean,
    confirmText: String,
    onConfirmTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val requiresTypedConfirm = !nextOn
    val isReady = !requiresTypedConfirm || confirmText.trim().equals("CONFIRM OFF", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetBg,
        titleContentColor = tokens.textPrimary,
        textContentColor = tokens.textSecondary,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                imageVector = if (nextOn) Icons.Rounded.Shield else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (nextOn) tokens.emeraldBright else tokens.danger,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Confirm Remote $name",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (nextOn) {
                        "Send an authenticated command to turn $name ON via your gateway phone? Physical BMS readback will confirm execution."
                    } else {
                        "Disabling $name interrupts battery current flow immediately. Type CONFIRM OFF below to queue this remote command."
                    },
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                if (requiresTypedConfirm) {
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = onConfirmTextChange,
                        label = { Text("Type CONFIRM OFF", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.danger,
                            unfocusedBorderColor = tokens.hairline,
                            focusedContainerColor = tokens.recessedBg,
                            unfocusedContainerColor = tokens.recessedBg,
                            focusedLabelColor = tokens.danger
                        ),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = isReady,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (nextOn) tokens.emerald else tokens.danger,
                    contentColor = Color.White,
                    disabledContainerColor = tokens.hairline,
                    disabledContentColor = tokens.textMuted
                ),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(
                    text = if (nextOn) "Send ON" else "Send OFF",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
private fun InlineStatusBanner(
    icon: ImageVector,
    text: String,
    color: Color,
    tokens: ObsidianConfigTokens
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(color.copy(alpha = if (tokens.isDark) 0.12f else 0.09f))
            .border(1.dp, color.copy(alpha = 0.38f), RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp).padding(top = 1.dp)
        )
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatusTagBadge(
    text: String,
    color: Color,
    leadingDot: Boolean = false,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.36f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(10.dp)
            )
        }
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
    }
}

private fun colorForCommandStage(
    tokens: ObsidianConfigTokens,
    stage: ParamCommandStage
): Color = when (stage) {
    ParamCommandStage.VERIFIED_READBACK -> tokens.emeraldBright
    ParamCommandStage.FAILED_OR_REJECTED, ParamCommandStage.SYNC_ERROR -> tokens.danger
    ParamCommandStage.PENDING_GATEWAY, ParamCommandStage.SENT_TO_BMS, ParamCommandStage.ACKNOWLEDGED -> tokens.amber
    ParamCommandStage.NONE -> tokens.textMuted
}

private fun iconForCommandStage(stage: ParamCommandStage): ImageVector = when (stage) {
    ParamCommandStage.VERIFIED_READBACK -> Icons.Rounded.CheckCircle
    ParamCommandStage.FAILED_OR_REJECTED, ParamCommandStage.SYNC_ERROR -> Icons.Rounded.ErrorOutline
    ParamCommandStage.PENDING_GATEWAY -> Icons.Rounded.Schedule
    ParamCommandStage.SENT_TO_BMS -> Icons.Rounded.Router
    ParamCommandStage.ACKNOWLEDGED -> Icons.Rounded.Sync
    ParamCommandStage.NONE -> Icons.Rounded.Info
}
