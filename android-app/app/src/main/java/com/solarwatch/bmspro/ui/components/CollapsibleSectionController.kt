package com.solarwatch.bmspro.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette

/**
 * Centralized registry of collapsible section keys organized by screen.
 * Keeps screen and section states completely independent and deterministic.
 */
object AppSectionKeys {
    // Overview Dashboard
    const val OVERVIEW_GATEWAY_LINK = "overview.gateway_link"
    const val OVERVIEW_CLOCK = "overview.clock"
    const val OVERVIEW_LIVE_FLOW = "overview.live_energy_flow"
    const val OVERVIEW_CYCLE_COUNT = "overview.battery_cycle_count"
    const val OVERVIEW_ESTIMATED_RUNTIME = "overview.estimated_battery_runtime"
    const val OVERVIEW_ALARM_STRIP = "overview.soc_alarm_strip"
    const val OVERVIEW_THERMAL = "overview.thermal_protection"
    const val OVERVIEW_LIVE_HEALTH = "overview.live_data_health"
    const val OVERVIEW_BATTERY_HEALTH = "overview.battery_health"
    const val OVERVIEW_CELL_MATRIX = "overview.cell_matrix"
    const val OVERVIEW_TELEMETRY_GRAPH = "overview.telemetry_graphs"

    val OVERVIEW_ALL = listOf(
        OVERVIEW_LIVE_FLOW,
        OVERVIEW_CYCLE_COUNT,
        OVERVIEW_ESTIMATED_RUNTIME,
        OVERVIEW_ALARM_STRIP,
        OVERVIEW_THERMAL,
        OVERVIEW_LIVE_HEALTH,
        OVERVIEW_BATTERY_HEALTH,
        OVERVIEW_CELL_MATRIX,
        OVERVIEW_TELEMETRY_GRAPH
    )

    // Cells Screen
    const val CELLS_MATRIX = "cells.matrix"
    const val CELLS_HEALTH = "cells.health"

    val CELLS_ALL = listOf(
        CELLS_MATRIX,
        CELLS_HEALTH
    )

    // History & Exports Screen
    const val HISTORY_EXPORTS = "history.exports"
    const val HISTORY_ANALYTICS_SUITE = "history.analytics_suite"

    val HISTORY_ALL = listOf(
        HISTORY_EXPORTS,
        HISTORY_ANALYTICS_SUITE
    )

    // Battery Analytics Screen
    const val ANALYTICS_OVERVIEW = "analytics.battery_overview"
    const val ANALYTICS_RUNTIME_EST = "analytics.runtime_estimate"
    const val ANALYTICS_MEASUREMENTS = "analytics.live_measurements"
    const val ANALYTICS_ALERTS = "analytics.alerts"
    const val ANALYTICS_ENERGY = "analytics.energy_analytics"
    const val ANALYTICS_VOLTAGE_SAG = "analytics.voltage_sag"
    const val ANALYTICS_CELL_ANALYSIS = "analytics.cell_analysis"
    const val ANALYTICS_SOC_CAPACITY = "analytics.soc_capacity"
    const val ANALYTICS_RUNTIME_TREND = "analytics.runtime_trend"
    const val ANALYTICS_QUALITY = "analytics.telemetry_quality"
    const val ANALYTICS_SESSIONS = "analytics.sessions"

    val ANALYTICS_ALL = listOf(
        ANALYTICS_OVERVIEW,
        ANALYTICS_RUNTIME_EST,
        ANALYTICS_MEASUREMENTS,
        ANALYTICS_ALERTS,
        ANALYTICS_ENERGY,
        ANALYTICS_VOLTAGE_SAG,
        ANALYTICS_CELL_ANALYSIS,
        ANALYTICS_SOC_CAPACITY,
        ANALYTICS_RUNTIME_TREND,
        ANALYTICS_QUALITY,
        ANALYTICS_SESSIONS
    )

    // Remote Controls Screen
    const val CONTROLS_MOSFET = "controls.mosfet_controls"
    const val CONTROLS_HISTORY = "controls.command_history"

    val CONTROLS_ALL = listOf(
        CONTROLS_MOSFET,
        CONTROLS_HISTORY
    )

    // Config Command Center & Updates Screen
    const val CONFIG_APP_UPDATES = "config.app_updates"
    const val CONFIG_COMMAND_HERO = "config.command_hero"
    const val CONFIG_MOSFET_DECK = "config.mosfet_deck"
    const val CONFIG_CATEGORIES = "config.categories"
    const val CONFIG_PARAMETERS = "config.parameters"
    const val CONFIG_COMMAND_QUEUE = "config.command_queue"
    const val CONFIG_THEME_CLOCK = "config.theme_clock"

    val CONFIG_ALL = listOf(
        CONFIG_APP_UPDATES,
        CONFIG_COMMAND_HERO,
        CONFIG_MOSFET_DECK,
        CONFIG_CATEGORIES,
        CONFIG_PARAMETERS,
        CONFIG_COMMAND_QUEUE,
        CONFIG_THEME_CLOCK
    )

    // Connection Screen
    const val CONNECTION_GATEWAY = "connection.gateway_link"
    const val CONNECTION_SUMMARY = "connection.summary"

    val CONNECTION_ALL = listOf(
        CONNECTION_GATEWAY,
        CONNECTION_SUMMARY
    )

    // Gateway & Diagnostics Screen
    const val GATEWAY_MONITOR = "gateway.monitor"
    const val GATEWAY_THEME_CLOCK = "gateway.theme_clock"
    const val GATEWAY_DIAGNOSTICS = "gateway.diagnostics"

    val GATEWAY_ALL = listOf(
        GATEWAY_MONITOR,
        GATEWAY_THEME_CLOCK,
        GATEWAY_DIAGNOSTICS
    )

    // Firebase Usage Screen
    const val USAGE_HEADER = "usage.header"
    const val USAGE_OFFICIAL_NOTICE = "usage.official_notice"
    const val USAGE_FIRESTORE_CAP = "usage.firestore_quota"
    const val USAGE_RTDB_BREAKDOWN = "usage.rtdb_breakdown"
    const val USAGE_HISTORICAL_GRAPH = "usage.historical_graph"
    const val USAGE_OPTIMIZATION = "usage.optimization_controls"

    val USAGE_ALL = listOf(
        USAGE_HEADER,
        USAGE_OFFICIAL_NOTICE,
        USAGE_FIRESTORE_CAP,
        USAGE_RTDB_BREAKDOWN,
        USAGE_HISTORICAL_GRAPH,
        USAGE_OPTIMIZATION
    )

    // Alarms Screen
    const val ALARMS_SOC_SETTINGS = "alarms.soc_alarm"
    const val ALARMS_SOUND_PICKER = "alarms.sound_picker"
    const val ALARMS_BACKGROUND = "alarms.background_continuity"
    const val ALARMS_SYSTEM_ACTIONS = "alarms.system_actions"

    val ALARMS_ALL = listOf(
        ALARMS_SOC_SETTINGS,
        ALARMS_SOUND_PICKER,
        ALARMS_BACKGROUND,
        ALARMS_SYSTEM_ACTIONS
    )
}

/**
 * Pure-JVM state & serialization logic for local collapsible UI sections.
 * Zero Android/Firebase dependencies so it is 100% host JUnit-testable.
 */
object SectionCollapsePolicy {
    const val DEFAULT_EXPANDED = true
    private val ENTRY_REGEX = Regex("""^[a-zA-Z0-9._-]{1,96}$""")

    fun isExpanded(
        overrides: Map<String, Boolean>,
        sectionKey: String,
        defaultExpanded: Boolean = DEFAULT_EXPANDED
    ): Boolean = overrides[sectionKey] ?: defaultExpanded

    fun toggle(
        overrides: Map<String, Boolean>,
        sectionKey: String,
        defaultExpanded: Boolean = DEFAULT_EXPANDED
    ): Map<String, Boolean> {
        val current = isExpanded(overrides, sectionKey, defaultExpanded)
        val next = overrides.toMutableMap()
        next[sectionKey] = !current
        return next
    }

    fun setExpanded(
        overrides: Map<String, Boolean>,
        sectionKey: String,
        expanded: Boolean
    ): Map<String, Boolean> {
        val next = overrides.toMutableMap()
        next[sectionKey] = expanded
        return next
    }

    fun setAllForScreen(
        overrides: Map<String, Boolean>,
        screenKeys: Collection<String>,
        expanded: Boolean
    ): Map<String, Boolean> {
        val next = overrides.toMutableMap()
        screenKeys.forEach { key -> next[key] = expanded }
        return next
    }

    fun resetForScreen(
        overrides: Map<String, Boolean>,
        screenKeys: Collection<String>
    ): Map<String, Boolean> {
        val next = overrides.toMutableMap()
        screenKeys.forEach { key -> next.remove(key) }
        return next
    }

    fun countExpanded(
        overrides: Map<String, Boolean>,
        screenKeys: Collection<String>,
        defaultExpanded: Boolean = DEFAULT_EXPANDED
    ): Int = screenKeys.count { isExpanded(overrides, it, defaultExpanded) }

    fun serialize(overrides: Map<String, Boolean>): String {
        if (overrides.isEmpty()) return ""
        return overrides.entries
            .filter { ENTRY_REGEX.matches(it.key) }
            .sortedBy { it.key }
            .joinToString("\n") { (k, v) -> "$k=${if (v) "1" else "0"}" }
    }

    fun deserialize(raw: String?): Map<String, Boolean> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, Boolean>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val idx = trimmed.indexOf('=')
            if (idx <= 0 || idx >= trimmed.lastIndex) return@forEach
            val key = trimmed.substring(0, idx).trim()
            val valStr = trimmed.substring(idx + 1).trim()
            if (!ENTRY_REGEX.matches(key)) return@forEach
            when (valStr) {
                "1", "true" -> result[key] = true
                "0", "false" -> result[key] = false
            }
        }
        return result
    }
}

/**
 * Local-only SharedPreferences store for expanded/collapsed section states.
 * Never touches Firebase, Firestore, RTDB, BLE, or alarm settings.
 */
class SectionCollapsePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Map<String, Boolean> {
        return SectionCollapsePolicy.deserialize(prefs.getString(KEY_STATES, null))
    }

    fun save(states: Map<String, Boolean>) {
        prefs.edit().putString(KEY_STATES, SectionCollapsePolicy.serialize(states)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_STATES).apply()
    }

    companion object {
        const val PREFS_NAME = "gigapowerbms_section_layout_prefs"
        private const val KEY_STATES = "section_expand_states_v1"
    }
}

/**
 * Reactive Compose controller holding expanded/collapsed states for every section
 * across the app, persisted immediately to local SharedPreferences.
 */
class SectionCollapseController(
    private val storage: SectionCollapsePreferences? = null,
    initialStates: Map<String, Boolean> = storage?.load().orEmpty()
) {
    private val stateMap = mutableStateMapOf<String, Boolean>().apply {
        putAll(initialStates)
    }

    fun isExpanded(
        sectionKey: String,
        defaultExpanded: Boolean = SectionCollapsePolicy.DEFAULT_EXPANDED
    ): Boolean = stateMap[sectionKey] ?: defaultExpanded

    fun setExpanded(sectionKey: String, expanded: Boolean) {
        if (stateMap[sectionKey] == expanded) return
        stateMap[sectionKey] = expanded
        persist()
    }

    fun toggle(
        sectionKey: String,
        defaultExpanded: Boolean = SectionCollapsePolicy.DEFAULT_EXPANDED
    ) {
        val next = !isExpanded(sectionKey, defaultExpanded)
        stateMap[sectionKey] = next
        persist()
    }

    fun expandAll(screenKeys: Collection<String>) {
        var changed = false
        screenKeys.forEach { key ->
            if (stateMap[key] != true) {
                stateMap[key] = true
                changed = true
            }
        }
        if (changed) persist()
    }

    fun collapseAll(screenKeys: Collection<String>) {
        var changed = false
        screenKeys.forEach { key ->
            if (stateMap[key] != false) {
                stateMap[key] = false
                changed = true
            }
        }
        if (changed) persist()
    }

    fun resetScreen(screenKeys: Collection<String>) {
        var changed = false
        screenKeys.forEach { key ->
            if (stateMap.remove(key) != null) {
                changed = true
            }
        }
        if (changed) persist()
    }

    fun resetAll() {
        if (stateMap.isEmpty()) return
        stateMap.clear()
        storage?.clear()
    }

    fun expandedCount(
        screenKeys: Collection<String>,
        defaultExpanded: Boolean = SectionCollapsePolicy.DEFAULT_EXPANDED
    ): Int = screenKeys.count { isExpanded(it, defaultExpanded) }

    private fun persist() {
        storage?.save(stateMap.toMap())
    }
}

val LocalSectionCollapseController = staticCompositionLocalOf {
    SectionCollapseController(storage = null)
}

/**
 * Compact per-screen action strip providing Expand All, Collapse All, and Reset Layout.
 */
@Composable
fun ScreenSectionControlsBar(
    screenTitle: String,
    sectionKeys: List<String>,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val controller = LocalSectionCollapseController.current
    val openCount = controller.expandedCount(sectionKeys)
    val totalCount = sectionKeys.size
    val allExpanded = openCount == totalCount
    val allCollapsed = openCount == 0

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.surface.copy(alpha = 0.92f))
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$screenTitle · $openCount/$totalCount",
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionControlChip(
                label = "Expand",
                icon = Icons.Rounded.UnfoldMore,
                active = !allExpanded,
                onClick = { controller.expandAll(sectionKeys) }
            )
            SectionControlChip(
                label = "Collapse",
                icon = Icons.Rounded.UnfoldLess,
                active = !allCollapsed,
                onClick = { controller.collapseAll(sectionKeys) }
            )
            SectionControlChip(
                label = "Reset",
                icon = Icons.Rounded.RestartAlt,
                active = true,
                onClick = { controller.resetScreen(sectionKeys) }
            )
        }
    }
}

@Composable
private fun SectionControlChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val tint = if (active) p.accent else p.textMuted.copy(alpha = 0.55f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) p.accent.copy(alpha = 0.11f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (active) p.accent.copy(alpha = 0.30f) else p.border.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            color = tint,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

/**
 * Reusable, smooth collapsible card container used consistently across GIGAPOWERBMS.
 *
 * Key guarantees:
 * - Entire header row is clickable (min 46dp touch target) with rotating chevron indicator.
 * - Shows optional compact [summary] (and optional [badgeText]) while collapsed.
 * - [persistentAlertContent] stays visible EVEN WHEN COLLAPSED so critical alarms,
 *   safety alerts, connection failures, and urgent warnings are never hidden.
 * - Lightweight expand/shrink + fade animation for smooth scrolling.
 */
@Composable
fun CollapsibleSectionCard(
    sectionKey: String,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    borderColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    defaultExpanded: Boolean = SectionCollapsePolicy.DEFAULT_EXPANDED,
    contentPadding: Dp = 12.dp,
    trailingHeaderContent: (@Composable () -> Unit)? = null,
    persistentAlertContent: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val controller = LocalSectionCollapseController.current
    val expanded = controller.isExpanded(sectionKey, defaultExpanded)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "section_chevron_$sectionKey"
    )
    val effectiveBorder = borderColor ?: p.border
    val effectiveBadgeColor = badgeColor ?: p.accent
    val effectiveIconTint = iconTint ?: p.accent

    Card(
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, effectiveBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Entire header row is clickable for effortless expand/collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp)
                    .clickable(role = Role.Button) { controller.toggle(sectionKey, defaultExpanded) }
                    .semantics {
                        role = Role.Button
                        contentDescription = title
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(effectiveIconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = effectiveIconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!summary.isNullOrBlank()) {
                            Text(
                                text = summary,
                                color = if (expanded) p.textMuted else p.textPrimary.copy(alpha = 0.78f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (trailingHeaderContent != null) {
                        trailingHeaderContent()
                    }
                    if (!badgeText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(effectiveBadgeColor.copy(alpha = 0.14f))
                                .border(1.dp, effectiveBadgeColor.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = effectiveBadgeColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse section" else "Expand section",
                        tint = p.textMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            // Always-visible critical alerts, active alarms, and urgent failures
            if (persistentAlertContent != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = if (expanded) 4.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = persistentAlertContent
                )
            }

            // Smooth, lightweight collapsible body
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                    fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                    fadeOut(animationSpec = tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = contentPadding, end = contentPadding, bottom = contentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Compact alert strip designed to remain visible inside [CollapsibleSectionCard.persistentAlertContent]
 * even when the parent section is collapsed.
 */
@Composable
fun PersistentSectionAlert(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(accentColor.copy(alpha = if (p.isDark) 0.16f else 0.11f))
            .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(9.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accentColor)
        )
        Text(
            text = text,
            color = if (p.isDark) p.textPrimary else accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
