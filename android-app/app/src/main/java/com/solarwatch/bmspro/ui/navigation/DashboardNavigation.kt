package com.solarwatch.bmspro.ui.navigation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Stable string identifiers for every top-level GIGAPOWERBMS dashboard destination.
 * Never use mutable display names as persistence keys.
 */
object DashboardSectionId {
    const val OVERVIEW = "overview"
    const val CELLS = "cells"
    const val HISTORY = "history"
    const val CONTROLS = "controls"
    const val CONFIG = "config"
    const val BATTERY_ANALYTICS = "battery_analytics"
    const val CONNECTION = "connection"
    const val GATEWAY = "gateway"
    const val USAGE = "usage"
    const val ALARMS = "alarms"
    const val MORE = "more"
}

enum class DashboardNavLocation(val storageKey: String, val label: String) {
    BOTTOM_BAR("bottom", "Bottom Navigation"),
    MORE_MENU("more", "More Menu")
}

/**
 * Immutable metadata definition for a registered top-level navigation destination.
 */
data class DashboardSectionDefinition(
    val id: String,
    val shortLabel: String,
    val fullTitle: String,
    val group: String,
    val defaultLocation: DashboardNavLocation,
    val defaultOrder: Int,
    val isEssential: Boolean = false,
    val isMovableBetweenAreas: Boolean = true,
    val isHideable: Boolean = true
)

/**
 * Separated user navigation preferences model.
 * - [bottomBarIds]: ordered movable section IDs assigned to the bottom navigation bar
 *   (the protected [DashboardSectionId.MORE] trigger is always anchored at the end).
 * - [moreMenuIds]: ordered section IDs assigned to the More menu.
 * - [hiddenIds]: eligible section IDs currently hidden from navigation (always recoverable).
 */
data class DashboardNavigationConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val bottomBarIds: List<String>,
    val moreMenuIds: List<String>,
    val hiddenIds: Set<String> = emptySet()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class NavigationMutationResult(
    val config: DashboardNavigationConfig,
    val changed: Boolean,
    val notice: String? = null
)

/**
 * Centralized registry of all eligible top-level GIGAPOWERBMS dashboard sections.
 * Single source of truth for section metadata, defaults, and ID validation.
 */
object NavigationRegistry {
    const val MAX_MOVABLE_BOTTOM_ITEMS = 6
    const val MIN_MOVABLE_BOTTOM_ITEMS = 1

    val ALL_SECTIONS: List<DashboardSectionDefinition> = listOf(
        DashboardSectionDefinition(
            id = DashboardSectionId.OVERVIEW,
            shortLabel = "Overview",
            fullTitle = "Overview",
            group = "Monitor",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 0,
            isEssential = true,
            isMovableBetweenAreas = true,
            isHideable = false
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.CELLS,
            shortLabel = "Cells",
            fullTitle = "Cell Matrix",
            group = "Monitor",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 1
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.HISTORY,
            shortLabel = "History",
            fullTitle = "History & Exports",
            group = "Monitor",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 2
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.CONTROLS,
            shortLabel = "Controls",
            fullTitle = "Controls",
            group = "Control",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 3
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.CONFIG,
            shortLabel = "Config",
            fullTitle = "Configuration",
            group = "Control",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 4
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.BATTERY_ANALYTICS,
            shortLabel = "Analytics",
            fullTitle = "Battery Analytics",
            group = "Monitor",
            defaultLocation = DashboardNavLocation.MORE_MENU,
            defaultOrder = 5
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.CONNECTION,
            shortLabel = "Connect",
            fullTitle = "Connection",
            group = "System",
            defaultLocation = DashboardNavLocation.MORE_MENU,
            defaultOrder = 6
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.GATEWAY,
            shortLabel = "Gateway",
            fullTitle = "Gateway & Cloud",
            group = "System",
            defaultLocation = DashboardNavLocation.MORE_MENU,
            defaultOrder = 7
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.USAGE,
            shortLabel = "Usage",
            fullTitle = "Firebase Usage",
            group = "System",
            defaultLocation = DashboardNavLocation.MORE_MENU,
            defaultOrder = 8
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.ALARMS,
            shortLabel = "Alarms",
            fullTitle = "Alarm Settings",
            group = "System",
            defaultLocation = DashboardNavLocation.MORE_MENU,
            defaultOrder = 9
        ),
        DashboardSectionDefinition(
            id = DashboardSectionId.MORE,
            shortLabel = "More",
            fullTitle = "More",
            group = "Navigation",
            defaultLocation = DashboardNavLocation.BOTTOM_BAR,
            defaultOrder = 999,
            isEssential = true,
            isMovableBetweenAreas = false,
            isHideable = false
        )
    )

    private val byId: Map<String, DashboardSectionDefinition> = ALL_SECTIONS.associateBy { it.id }

    val MOVABLE_SECTIONS: List<DashboardSectionDefinition> =
        ALL_SECTIONS.filter { it.id != DashboardSectionId.MORE }

    val MOVABLE_IDS: Set<String> = MOVABLE_SECTIONS.map { it.id }.toSet()

    fun findById(id: String?): DashboardSectionDefinition? =
        id?.trim()?.let { byId[it] }

    fun requireById(id: String): DashboardSectionDefinition =
        byId[id] ?: byId.getValue(DashboardSectionId.OVERVIEW)

    fun defaultConfig(): DashboardNavigationConfig {
        val bottom = MOVABLE_SECTIONS
            .filter { it.defaultLocation == DashboardNavLocation.BOTTOM_BAR }
            .sortedBy { it.defaultOrder }
            .map { it.id }
        val more = MOVABLE_SECTIONS
            .filter { it.defaultLocation == DashboardNavLocation.MORE_MENU }
            .sortedBy { it.defaultOrder }
            .map { it.id }
        return DashboardNavigationConfig(
            schemaVersion = DashboardNavigationConfig.CURRENT_SCHEMA_VERSION,
            bottomBarIds = bottom,
            moreMenuIds = more,
            hiddenIds = emptySet()
        )
    }
}

/**
 * Pure-JVM navigation customization rules, normalization, and serialization.
 * Zero Android or Firebase dependencies so every invariant is host JUnit-testable.
 */
object DashboardNavigationPolicy {
    private const val HEADER_PREFIX = "v="
    private const val BOTTOM_PREFIX = "bottom="
    private const val MORE_PREFIX = "more="
    private const val HIDDEN_PREFIX = "hidden="

    /**
     * Guarantees every invariant:
     * - Zero duplicates across or within Bottom Navigation and More Menu.
     * - Unknown or deprecated section IDs are ignored safely.
     * - Newly added sections in future app updates are appended to their default area
     *   without discarding the user's saved arrangement.
     * - Protected [DashboardSectionId.MORE] is never inside movable lists or hidden.
     * - Non-hideable essential sections (e.g. Overview) are never hidden.
     * - Overflowing bottom bar assignments beyond [NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS]
     *   spill cleanly to the top of the More menu.
     */
    fun normalize(raw: DashboardNavigationConfig): DashboardNavigationConfig {
        val seen = LinkedHashSet<String>()
        val cleanBottom = ArrayList<String>()
        val cleanMore = ArrayList<String>()

        for (rawId in raw.bottomBarIds) {
            val id = rawId.trim()
            if (id in NavigationRegistry.MOVABLE_IDS && seen.add(id)) {
                if (cleanBottom.size < NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS) {
                    cleanBottom.add(id)
                } else {
                    cleanMore.add(id)
                }
            }
        }

        for (rawId in raw.moreMenuIds) {
            val id = rawId.trim()
            if (id in NavigationRegistry.MOVABLE_IDS && seen.add(id)) {
                cleanMore.add(id)
            }
        }

        // Forward-compatible migration: append any newly registered section to its default area.
        val missing = NavigationRegistry.MOVABLE_SECTIONS
            .filter { it.id !in seen }
            .sortedBy { it.defaultOrder }
        for (def in missing) {
            if (def.defaultLocation == DashboardNavLocation.BOTTOM_BAR &&
                cleanBottom.size < NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS
            ) {
                cleanBottom.add(def.id)
            } else {
                cleanMore.add(def.id)
            }
            seen.add(def.id)
        }

        val cleanHidden = LinkedHashSet<String>()
        for (rawId in raw.hiddenIds) {
            val def = NavigationRegistry.findById(rawId) ?: continue
            if (def.isHideable && def.id != DashboardSectionId.MORE) {
                cleanHidden.add(def.id)
            }
        }

        // Safety fallback: ensure bottom bar never drops to zero visible movable items.
        if (cleanBottom.none { it !in cleanHidden }) {
            val firstVisibleInBottom = cleanBottom.firstOrNull()
            if (firstVisibleInBottom != null) {
                cleanHidden.remove(firstVisibleInBottom)
            } else {
                val rescueId = if (DashboardSectionId.OVERVIEW in cleanMore) {
                    cleanMore.remove(DashboardSectionId.OVERVIEW)
                    DashboardSectionId.OVERVIEW
                } else {
                    cleanMore.removeAt(0)
                }
                cleanBottom.add(rescueId)
                cleanHidden.remove(rescueId)
            }
        }

        return DashboardNavigationConfig(
            schemaVersion = DashboardNavigationConfig.CURRENT_SCHEMA_VERSION,
            bottomBarIds = cleanBottom,
            moreMenuIds = cleanMore,
            hiddenIds = cleanHidden
        )
    }

    fun locationOf(config: DashboardNavigationConfig, sectionId: String): DashboardNavLocation? {
        if (sectionId == DashboardSectionId.MORE) return DashboardNavLocation.BOTTOM_BAR
        val norm = normalize(config)
        return when (sectionId) {
            in norm.bottomBarIds -> DashboardNavLocation.BOTTOM_BAR
            in norm.moreMenuIds -> DashboardNavLocation.MORE_MENU
            else -> null
        }
    }

    fun isHidden(config: DashboardNavigationConfig, sectionId: String): Boolean {
        val def = NavigationRegistry.findById(sectionId) ?: return false
        if (!def.isHideable) return false
        return sectionId in config.hiddenIds
    }

    fun visibleBottomBarIds(config: DashboardNavigationConfig): List<String> {
        val norm = normalize(config)
        return norm.bottomBarIds.filter { it !in norm.hiddenIds }
    }

    fun visibleMoreMenuIds(config: DashboardNavigationConfig): List<String> {
        val norm = normalize(config)
        return norm.moreMenuIds.filter { it !in norm.hiddenIds }
    }

    fun hiddenSectionIds(config: DashboardNavigationConfig): List<String> {
        val norm = normalize(config)
        return (norm.bottomBarIds + norm.moreMenuIds).filter { it in norm.hiddenIds }
    }

    /**
     * Moves [sectionId] to [targetLocation] at insertion index [targetIndex]
     * (measured against the target list after removing [sectionId] if moving within the same list).
     */
    fun moveSection(
        config: DashboardNavigationConfig,
        sectionId: String,
        targetLocation: DashboardNavLocation,
        targetIndex: Int
    ): NavigationMutationResult {
        val def = NavigationRegistry.findById(sectionId)
            ?: return NavigationMutationResult(config, changed = false)

        if (!def.isMovableBetweenAreas) {
            return NavigationMutationResult(
                config = config,
                changed = false,
                notice = "${def.fullTitle} is locked to the Bottom Navigation bar so it stays accessible."
            )
        }

        val norm = normalize(config)
        val bottom = norm.bottomBarIds.toMutableList()
        val more = norm.moreMenuIds.toMutableList()

        val sourceLocation = when {
            sectionId in bottom -> DashboardNavLocation.BOTTOM_BAR
            sectionId in more -> DashboardNavLocation.MORE_MENU
            else -> return NavigationMutationResult(norm, changed = false)
        }

        if (sourceLocation != targetLocation) {
            if (targetLocation == DashboardNavLocation.BOTTOM_BAR &&
                bottom.size >= NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS
            ) {
                return NavigationMutationResult(
                    config = norm,
                    changed = false,
                    notice = "Bottom bar holds up to ${NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS} tabs + More. Move one section to More first."
                )
            }
            if (targetLocation == DashboardNavLocation.MORE_MENU &&
                bottom.size <= NavigationRegistry.MIN_MOVABLE_BOTTOM_ITEMS
            ) {
                return NavigationMutationResult(
                    config = norm,
                    changed = false,
                    notice = "Keep at least ${NavigationRegistry.MIN_MOVABLE_BOTTOM_ITEMS} section in Bottom Navigation."
                )
            }
            if (targetLocation == DashboardNavLocation.MORE_MENU &&
                bottom.filter { it != sectionId }.none { it !in norm.hiddenIds }
            ) {
                return NavigationMutationResult(
                    config = norm,
                    changed = false,
                    notice = "Keep at least 1 visible section in Bottom Navigation."
                )
            }
        }

        val sourceList = if (sourceLocation == DashboardNavLocation.BOTTOM_BAR) bottom else more
        val targetList = if (targetLocation == DashboardNavLocation.BOTTOM_BAR) bottom else more
        val originalIdx = sourceList.indexOf(sectionId)
        if (originalIdx < 0) return NavigationMutationResult(norm, changed = false)

        sourceList.removeAt(originalIdx)
        val adjustedTarget = if (sourceLocation == targetLocation && targetIndex > originalIdx) {
            targetIndex - 1
        } else {
            targetIndex
        }.coerceIn(0, targetList.size)
        targetList.add(adjustedTarget, sectionId)

        val next = normalize(
            norm.copy(
                bottomBarIds = bottom,
                moreMenuIds = more
            )
        )
        val changed = next.bottomBarIds != norm.bottomBarIds || next.moreMenuIds != norm.moreMenuIds
        val notice = if (changed && sourceLocation != targetLocation) {
            "Moved ${def.fullTitle} to ${targetLocation.label}"
        } else {
            null
        }
        return NavigationMutationResult(next, changed = changed, notice = notice)
    }

    fun reorderWithin(
        config: DashboardNavigationConfig,
        location: DashboardNavLocation,
        fromIndex: Int,
        toIndex: Int
    ): NavigationMutationResult {
        val norm = normalize(config)
        val list = if (location == DashboardNavLocation.BOTTOM_BAR) norm.bottomBarIds else norm.moreMenuIds
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
            return NavigationMutationResult(norm, changed = false)
        }
        val sectionId = list[fromIndex]
        val insertIndex = if (toIndex > fromIndex) toIndex + 1 else toIndex
        return moveSection(norm, sectionId, location, insertIndex)
    }

    fun setVisibility(
        config: DashboardNavigationConfig,
        sectionId: String,
        visible: Boolean
    ): NavigationMutationResult {
        val def = NavigationRegistry.findById(sectionId)
            ?: return NavigationMutationResult(config, changed = false)

        if (!visible && !def.isHideable) {
            return NavigationMutationResult(
                config = config,
                changed = false,
                notice = "${def.fullTitle} is essential and cannot be hidden."
            )
        }

        val norm = normalize(config)
        val nextHidden = norm.hiddenIds.toMutableSet()
        if (visible) {
            if (!nextHidden.remove(sectionId)) {
                return NavigationMutationResult(norm, changed = false)
            }
            return NavigationMutationResult(
                config = normalize(norm.copy(hiddenIds = nextHidden)),
                changed = true,
                notice = "Restored ${def.fullTitle}"
            )
        }

        // Prevent hiding the last visible bottom bar section.
        if (sectionId in norm.bottomBarIds) {
            val remainingVisible = norm.bottomBarIds.count { it != sectionId && it !in norm.hiddenIds }
            if (remainingVisible == 0) {
                return NavigationMutationResult(
                    config = norm,
                    changed = false,
                    notice = "Keep at least 1 visible section in Bottom Navigation."
                )
            }
        }

        if (!nextHidden.add(sectionId)) {
            return NavigationMutationResult(norm, changed = false)
        }
        return NavigationMutationResult(
            config = normalize(norm.copy(hiddenIds = nextHidden)),
            changed = true,
            notice = "Hidden ${def.fullTitle} (recoverable anytime below)"
        )
    }

    fun toggleVisibility(
        config: DashboardNavigationConfig,
        sectionId: String
    ): NavigationMutationResult {
        val currentlyHidden = isHidden(config, sectionId)
        return setVisibility(config, sectionId, visible = currentlyHidden)
    }

    /**
     * Pure-Kotlin versioned text serializer (zero Android `org.json` dependency).
     */
    fun serialize(config: DashboardNavigationConfig): String {
        val norm = normalize(config)
        return buildString {
            append(HEADER_PREFIX).append(DashboardNavigationConfig.CURRENT_SCHEMA_VERSION).append('\n')
            append(BOTTOM_PREFIX).append(norm.bottomBarIds.joinToString(",")).append('\n')
            append(MORE_PREFIX).append(norm.moreMenuIds.joinToString(",")).append('\n')
            append(HIDDEN_PREFIX).append(norm.hiddenIds.sorted().joinToString(","))
        }
    }

    /**
     * Parses a persisted navigation layout string. Falls back cleanly to defaults if blank
     * or malformed, and migrates partial/older layouts without losing valid user assignments.
     */
    fun deserialize(raw: String?): DashboardNavigationConfig {
        if (raw.isNullOrBlank()) return NavigationRegistry.defaultConfig()
        var version = DashboardNavigationConfig.CURRENT_SCHEMA_VERSION
        var bottom: List<String>? = null
        var more: List<String>? = null
        var hidden: Set<String> = emptySet()

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith(HEADER_PREFIX) -> {
                    version = trimmed.removePrefix(HEADER_PREFIX).trim().toIntOrNull() ?: version
                }
                trimmed.startsWith(BOTTOM_PREFIX) -> {
                    bottom = parseIdList(trimmed.removePrefix(BOTTOM_PREFIX))
                }
                trimmed.startsWith(MORE_PREFIX) -> {
                    more = parseIdList(trimmed.removePrefix(MORE_PREFIX))
                }
                trimmed.startsWith(HIDDEN_PREFIX) -> {
                    hidden = parseIdList(trimmed.removePrefix(HIDDEN_PREFIX)).toSet()
                }
            }
        }

        if (bottom == null && more == null) {
            return NavigationRegistry.defaultConfig()
        }

        return normalize(
            DashboardNavigationConfig(
                schemaVersion = version,
                bottomBarIds = bottom.orEmpty(),
                moreMenuIds = more.orEmpty(),
                hiddenIds = hidden
            )
        )
    }

    private fun parseIdList(raw: String): List<String> =
        raw.split(",")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() && it in NavigationRegistry.MOVABLE_IDS }
}

/**
 * Local-only persistent storage using a dedicated SharedPreferences file
 * (`gigapowerbms_navigation_prefs`). Completely isolated from Firebase, Firestore,
 * BLE, gateway, and alarm storage.
 */
class NavigationPreferencesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): DashboardNavigationConfig {
        val raw = prefs.getString(KEY_LAYOUT, null)
        return DashboardNavigationPolicy.deserialize(raw)
    }

    fun save(config: DashboardNavigationConfig) {
        val serialized = DashboardNavigationPolicy.serialize(config)
        prefs.edit()
            .putString(KEY_LAYOUT, serialized)
            .apply()
    }

    fun reset(): DashboardNavigationConfig {
        val defaults = NavigationRegistry.defaultConfig()
        prefs.edit()
            .remove(KEY_LAYOUT)
            .apply()
        return defaults
    }

    companion object {
        const val PREFS_NAME = "gigapowerbms_navigation_prefs"
        private const val KEY_LAYOUT = "nav_layout_v1"
    }
}

/**
 * Observable state controller driving Bottom Navigation, More Menu, and the
 * Customize Dashboard screen from a single source of truth.
 */
class NavigationLayoutController(
    private val repository: NavigationPreferencesRepository
) {
    var config: DashboardNavigationConfig by mutableStateOf(repository.load())
        private set

    var statusMessage: String? by mutableStateOf(null)
        private set

    fun applyResult(result: NavigationMutationResult) {
        if (result.changed) {
            config = result.config
            repository.save(result.config)
        }
        statusMessage = result.notice
    }

    fun moveSection(
        sectionId: String,
        targetLocation: DashboardNavLocation,
        targetIndex: Int
    ) {
        applyResult(
            DashboardNavigationPolicy.moveSection(
                config = config,
                sectionId = sectionId,
                targetLocation = targetLocation,
                targetIndex = targetIndex
            )
        )
    }

    fun moveToBottom(sectionId: String) {
        applyResult(
            DashboardNavigationPolicy.moveSection(
                config = config,
                sectionId = sectionId,
                targetLocation = DashboardNavLocation.BOTTOM_BAR,
                targetIndex = config.bottomBarIds.size
            )
        )
    }

    fun moveToMore(sectionId: String) {
        applyResult(
            DashboardNavigationPolicy.moveSection(
                config = config,
                sectionId = sectionId,
                targetLocation = DashboardNavLocation.MORE_MENU,
                targetIndex = 0
            )
        )
    }

    fun moveStep(sectionId: String, location: DashboardNavLocation, delta: Int) {
        val list = if (location == DashboardNavLocation.BOTTOM_BAR) config.bottomBarIds else config.moreMenuIds
        val fromIdx = list.indexOf(sectionId)
        val toIdx = fromIdx + delta
        if (fromIdx in list.indices && toIdx in list.indices) {
            applyResult(DashboardNavigationPolicy.reorderWithin(config, location, fromIdx, toIdx))
        }
    }

    fun toggleVisibility(sectionId: String) {
        applyResult(DashboardNavigationPolicy.toggleVisibility(config, sectionId))
    }

    fun setVisibility(sectionId: String, visible: Boolean) {
        applyResult(DashboardNavigationPolicy.setVisibility(config, sectionId, visible))
    }

    fun resetToDefault() {
        config = repository.reset()
        statusMessage = "Navigation restored to default layout."
    }

    fun dismissStatus() {
        statusMessage = null
    }
}

val LocalNavigationLayoutController = staticCompositionLocalOf<NavigationLayoutController?> { null }
