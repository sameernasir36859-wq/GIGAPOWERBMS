package com.solarwatch.bmspro.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardNavigationPolicyTest {

    @Test
    fun defaultLayout_matchesExistingNavigationAndRegistersAllSections() {
        val defaults = NavigationRegistry.defaultConfig()
        assertEquals(
            listOf(
                DashboardSectionId.OVERVIEW,
                DashboardSectionId.CELLS,
                DashboardSectionId.HISTORY,
                DashboardSectionId.CONTROLS,
                DashboardSectionId.CONFIG
            ),
            defaults.bottomBarIds
        )
        assertEquals(
            listOf(
                DashboardSectionId.BATTERY_ANALYTICS,
                DashboardSectionId.CONNECTION,
                DashboardSectionId.GATEWAY,
                DashboardSectionId.USAGE,
                DashboardSectionId.ALARMS
            ),
            defaults.moreMenuIds
        )
        assertTrue(defaults.hiddenIds.isEmpty())
        assertEquals(DashboardNavLocation.BOTTOM_BAR, DashboardNavigationPolicy.locationOf(defaults, DashboardSectionId.MORE))
        assertFalse(NavigationRegistry.requireById(DashboardSectionId.MORE).isMovableBetweenAreas)
        assertFalse(NavigationRegistry.requireById(DashboardSectionId.MORE).isHideable)
    }

    @Test
    fun moveHistoryToMore_andBatteryAnalyticsToBottom_withoutDuplicates() {
        var config = NavigationRegistry.defaultConfig()

        // 1. Move History from Bottom Nav into More Menu
        val moveHistory = DashboardNavigationPolicy.moveSection(
            config = config,
            sectionId = DashboardSectionId.HISTORY,
            targetLocation = DashboardNavLocation.MORE_MENU,
            targetIndex = 0
        )
        assertTrue(moveHistory.changed)
        config = moveHistory.config
        assertFalse(DashboardSectionId.HISTORY in config.bottomBarIds)
        assertEquals(DashboardSectionId.HISTORY, config.moreMenuIds.first())

        // 2. Move Battery Analytics from More Menu into Bottom Nav (where History was)
        val moveAnalytics = DashboardNavigationPolicy.moveSection(
            config = config,
            sectionId = DashboardSectionId.BATTERY_ANALYTICS,
            targetLocation = DashboardNavLocation.BOTTOM_BAR,
            targetIndex = 2
        )
        assertTrue(moveAnalytics.changed)
        config = moveAnalytics.config
        assertEquals(
            listOf(
                DashboardSectionId.OVERVIEW,
                DashboardSectionId.CELLS,
                DashboardSectionId.BATTERY_ANALYTICS,
                DashboardSectionId.CONTROLS,
                DashboardSectionId.CONFIG
            ),
            config.bottomBarIds
        )
        assertFalse(DashboardSectionId.BATTERY_ANALYTICS in config.moreMenuIds)

        // Verify unique assignment across all movable sections
        val combined = config.bottomBarIds + config.moreMenuIds
        assertEquals(NavigationRegistry.MOVABLE_IDS.size, combined.size)
        assertEquals(NavigationRegistry.MOVABLE_IDS, combined.toSet())
    }

    @Test
    fun reorderBottomNavigation_andMoreMenu_preservesOrder() {
        var config = NavigationRegistry.defaultConfig()

        // Move Config (index 4) to index 1
        val bottomReorder = DashboardNavigationPolicy.reorderWithin(
            config = config,
            location = DashboardNavLocation.BOTTOM_BAR,
            fromIndex = 4,
            toIndex = 1
        )
        assertTrue(bottomReorder.changed)
        config = bottomReorder.config
        assertEquals(
            listOf(
                DashboardSectionId.OVERVIEW,
                DashboardSectionId.CONFIG,
                DashboardSectionId.CELLS,
                DashboardSectionId.HISTORY,
                DashboardSectionId.CONTROLS
            ),
            config.bottomBarIds
        )

        // Move Alarms (index 4) to top of More Menu (index 0)
        val moreReorder = DashboardNavigationPolicy.reorderWithin(
            config = config,
            location = DashboardNavLocation.MORE_MENU,
            fromIndex = 4,
            toIndex = 0
        )
        assertTrue(moreReorder.changed)
        config = moreReorder.config
        assertEquals(DashboardSectionId.ALARMS, config.moreMenuIds.first())
        assertEquals(DashboardSectionId.BATTERY_ANALYTICS, config.moreMenuIds[1])
    }

    @Test
    fun serializeDeserialize_roundTripsExactLayoutAndHiddenState() {
        var config = NavigationRegistry.defaultConfig()
        config = DashboardNavigationPolicy.moveSection(
            config, DashboardSectionId.HISTORY, DashboardNavLocation.MORE_MENU, 1
        ).config
        config = DashboardNavigationPolicy.moveSection(
            config, DashboardSectionId.BATTERY_ANALYTICS, DashboardNavLocation.BOTTOM_BAR, 2
        ).config
        config = DashboardNavigationPolicy.setVisibility(
            config, DashboardSectionId.USAGE, visible = false
        ).config

        val encoded = DashboardNavigationPolicy.serialize(config)
        val restored = DashboardNavigationPolicy.deserialize(encoded)

        assertEquals(config.bottomBarIds, restored.bottomBarIds)
        assertEquals(config.moreMenuIds, restored.moreMenuIds)
        assertEquals(config.hiddenIds, restored.hiddenIds)
        assertFalse(DashboardSectionId.USAGE in DashboardNavigationPolicy.visibleMoreMenuIds(restored))
        assertTrue(DashboardSectionId.USAGE in DashboardNavigationPolicy.hiddenSectionIds(restored))
    }

    @Test
    fun normalize_removesDuplicates_ignoresUnknownIds_andAppendsMissingSections() {
        val corrupted = DashboardNavigationConfig(
            schemaVersion = 1,
            bottomBarIds = listOf(
                DashboardSectionId.OVERVIEW,
                DashboardSectionId.OVERVIEW, // duplicate
                DashboardSectionId.MORE,     // protected anchor cannot be duplicated
                "nonexistent_future_tab",
                DashboardSectionId.CELLS
            ),
            moreMenuIds = listOf(
                DashboardSectionId.CELLS,    // already in bottom bar
                DashboardSectionId.ALARMS
            ),
            hiddenIds = setOf(
                DashboardSectionId.OVERVIEW, // essential cannot be hidden
                DashboardSectionId.MORE,     // essential cannot be hidden
                DashboardSectionId.USAGE
            )
        )

        val normalized = DashboardNavigationPolicy.normalize(corrupted)
        val combined = normalized.bottomBarIds + normalized.moreMenuIds

        assertEquals(NavigationRegistry.MOVABLE_IDS.size, combined.size)
        assertEquals(NavigationRegistry.MOVABLE_IDS, combined.toSet())
        assertFalse(DashboardSectionId.MORE in combined)
        assertFalse(DashboardSectionId.OVERVIEW in normalized.hiddenIds)
        assertFalse(DashboardSectionId.MORE in normalized.hiddenIds)
        assertTrue(DashboardSectionId.USAGE in normalized.hiddenIds)
    }

    @Test
    fun visibilityControls_hideAndRestoreEligibleSections_protectEssential() {
        var config = NavigationRegistry.defaultConfig()

        // Cannot hide Overview or More
        val hideOverview = DashboardNavigationPolicy.setVisibility(config, DashboardSectionId.OVERVIEW, false)
        assertFalse(hideOverview.changed)
        assertNotNull(hideOverview.notice)

        val hideMore = DashboardNavigationPolicy.setVisibility(config, DashboardSectionId.MORE, false)
        assertFalse(hideMore.changed)
        assertNotNull(hideMore.notice)

        // Hide History
        val hideHistory = DashboardNavigationPolicy.setVisibility(config, DashboardSectionId.HISTORY, false)
        assertTrue(hideHistory.changed)
        config = hideHistory.config
        assertFalse(DashboardSectionId.HISTORY in DashboardNavigationPolicy.visibleBottomBarIds(config))
        assertTrue(DashboardSectionId.HISTORY in DashboardNavigationPolicy.hiddenSectionIds(config))

        // Restore History back to its exact slot
        val restoreHistory = DashboardNavigationPolicy.setVisibility(config, DashboardSectionId.HISTORY, true)
        assertTrue(restoreHistory.changed)
        config = restoreHistory.config
        assertTrue(DashboardSectionId.HISTORY in DashboardNavigationPolicy.visibleBottomBarIds(config))
        assertTrue(DashboardNavigationPolicy.hiddenSectionIds(config).isEmpty())
    }

    @Test
    fun bottomBarLimit_andMoreAnchorProtection_areEnforced() {
        var config = NavigationRegistry.defaultConfig()

        // Try moving locked More button into More menu
        val moveMore = DashboardNavigationPolicy.moveSection(
            config, DashboardSectionId.MORE, DashboardNavLocation.MORE_MENU, 0
        )
        assertFalse(moveMore.changed)
        assertNotNull(moveMore.notice)

        // Add 1 more (6th movable item = allowed)
        val add6 = DashboardNavigationPolicy.moveSection(
            config, DashboardSectionId.BATTERY_ANALYTICS, DashboardNavLocation.BOTTOM_BAR, 5
        )
        assertTrue(add6.changed)
        config = add6.config
        assertEquals(NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS, config.bottomBarIds.size)

        // Try adding 7th movable item (rejected cleanly)
        val add7 = DashboardNavigationPolicy.moveSection(
            config, DashboardSectionId.CONNECTION, DashboardNavLocation.BOTTOM_BAR, 6
        )
        assertFalse(add7.changed)
        assertNotNull(add7.notice)
    }

    @Test
    fun deserializeMalformedOrBlank_fallsBackToDefaultsSafely() {
        assertEquals(NavigationRegistry.defaultConfig(), DashboardNavigationPolicy.deserialize(null))
        assertEquals(NavigationRegistry.defaultConfig(), DashboardNavigationPolicy.deserialize(""))
        assertEquals(NavigationRegistry.defaultConfig(), DashboardNavigationPolicy.deserialize("corrupted garbage"))
        assertNull(NavigationRegistry.findById("unknown_id"))
    }

    @Test
    fun partialUpgradePayload_retainsUserChoicesAndAppendsNewSections() {
        val legacySaved = """
            v=1
            bottom=overview,battery_analytics,cells
            more=history,config
            hidden=
        """.trimIndent()

        val restored = DashboardNavigationPolicy.deserialize(legacySaved)
        assertEquals(DashboardSectionId.OVERVIEW, restored.bottomBarIds[0])
        assertEquals(DashboardSectionId.BATTERY_ANALYTICS, restored.bottomBarIds[1])
        assertEquals(DashboardSectionId.CELLS, restored.bottomBarIds[2])
        assertTrue(DashboardSectionId.HISTORY in restored.moreMenuIds)
        assertTrue(DashboardSectionId.CONFIG in restored.moreMenuIds)
        // All remaining registered sections are present exactly once
        val all = restored.bottomBarIds + restored.moreMenuIds
        assertEquals(NavigationRegistry.MOVABLE_IDS, all.toSet())
        assertEquals(NavigationRegistry.MOVABLE_IDS.size, all.size)
    }
}
