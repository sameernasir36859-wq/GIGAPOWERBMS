package com.solarwatch.bmspro.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for [SectionCollapsePolicy] and [AppSectionKeys].
 */
class SectionCollapsePolicyTest {

    @Test
    fun defaultsToExpandedWhenNoOverrideExists() {
        val state = emptyMap<String, Boolean>()
        assertTrue(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.OVERVIEW_LIVE_FLOW))
        assertFalse(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.OVERVIEW_LIVE_FLOW, defaultExpanded = false))
    }

    @Test
    fun toggleFlipsOnlyTargetSectionAndKeepsOtherScreensIndependent() {
        var state = emptyMap<String, Boolean>()
        state = SectionCollapsePolicy.toggle(state, AppSectionKeys.OVERVIEW_CLOCK)
        assertFalse(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.OVERVIEW_CLOCK))
        assertTrue(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.OVERVIEW_LIVE_FLOW))
        assertTrue(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.CONFIG_THEME_CLOCK))

        state = SectionCollapsePolicy.toggle(state, AppSectionKeys.OVERVIEW_CLOCK)
        assertTrue(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.OVERVIEW_CLOCK))
    }

    @Test
    fun expandAllAndCollapseAllAffectOnlySpecifiedScreen() {
        var state = SectionCollapsePolicy.setExpanded(emptyMap(), AppSectionKeys.CONFIG_APP_UPDATES, false)
        state = SectionCollapsePolicy.setAllForScreen(state, AppSectionKeys.OVERVIEW_ALL, expanded = false)
        assertEquals(0, SectionCollapsePolicy.countExpanded(state, AppSectionKeys.OVERVIEW_ALL))
        assertFalse(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.CONFIG_APP_UPDATES))

        state = SectionCollapsePolicy.setAllForScreen(state, AppSectionKeys.OVERVIEW_ALL, expanded = true)
        assertEquals(AppSectionKeys.OVERVIEW_ALL.size, SectionCollapsePolicy.countExpanded(state, AppSectionKeys.OVERVIEW_ALL))
        // Other screen state must stay untouched
        assertFalse(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.CONFIG_APP_UPDATES))
    }

    @Test
    fun resetForScreenRestoresDefaultOnlyForTargetScreen() {
        var state = emptyMap<String, Boolean>()
        state = SectionCollapsePolicy.setAllForScreen(state, AppSectionKeys.ANALYTICS_ALL, expanded = false)
        state = SectionCollapsePolicy.setExpanded(state, AppSectionKeys.ALARMS_SOC_SETTINGS, false)

        state = SectionCollapsePolicy.resetForScreen(state, AppSectionKeys.ANALYTICS_ALL)
        assertEquals(AppSectionKeys.ANALYTICS_ALL.size, SectionCollapsePolicy.countExpanded(state, AppSectionKeys.ANALYTICS_ALL))
        assertFalse(SectionCollapsePolicy.isExpanded(state, AppSectionKeys.ALARMS_SOC_SETTINGS))
    }

    @Test
    fun serializeAndDeserializeRoundTripPreservesStateAndIgnoresMalformedLines() {
        val original = mapOf(
            AppSectionKeys.OVERVIEW_LIVE_FLOW to false,
            AppSectionKeys.OVERVIEW_CLOCK to true,
            AppSectionKeys.ANALYTICS_ENERGY to false,
            AppSectionKeys.CONFIG_COMMAND_QUEUE to false,
            AppSectionKeys.USAGE_FIRESTORE_CAP to true
        )
        val encoded = SectionCollapsePolicy.serialize(original)
        val restored = SectionCollapsePolicy.deserialize(
            "$encoded\nmalformed_line\nbad key=1\nunknown.bool=maybe\n=1\n"
        )
        assertEquals(original, restored)
    }

    @Test
    fun screenKeyListsAreUniqueAndNonEmpty() {
        val allLists = listOf(
            AppSectionKeys.OVERVIEW_ALL,
            AppSectionKeys.CELLS_ALL,
            AppSectionKeys.HISTORY_ALL,
            AppSectionKeys.ANALYTICS_ALL,
            AppSectionKeys.CONTROLS_ALL,
            AppSectionKeys.CONFIG_ALL,
            AppSectionKeys.CONNECTION_ALL,
            AppSectionKeys.GATEWAY_ALL,
            AppSectionKeys.USAGE_ALL,
            AppSectionKeys.ALARMS_ALL
        )
        val flattened = allLists.flatten()
        assertTrue(allLists.all { it.isNotEmpty() })
        assertEquals(flattened.size, flattened.toSet().size)
    }
}
