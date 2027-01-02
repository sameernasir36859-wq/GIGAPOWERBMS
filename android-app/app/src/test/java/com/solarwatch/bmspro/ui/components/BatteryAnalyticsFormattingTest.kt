package com.solarwatch.bmspro.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-JVM regression tests for [formatRuntimeScenarioSummary], protecting against
 * UnknownFormatConversionException (Conversion = ':') from unescaped "0%:" in String.format.
 */
class BatteryAnalyticsFormattingTest {

    @Test
    fun formatsValidPowerAndDurationWithPercentColonLiteral() {
        assertEquals(
            "125 W · 0%: 4h 30m",
            formatRuntimeScenarioSummary(
                loadPowerW = 125.4,
                runtimeToDepletionHours = 4.5,
                unavailableReason = null
            )
        )
    }

    @Test
    fun formatsSubHourAndOverMaxDurationWithoutException() {
        assertEquals(
            "60 W · 0%: 45m",
            formatRuntimeScenarioSummary(
                loadPowerW = 59.6,
                runtimeToDepletionHours = 0.75,
                unavailableReason = null
            )
        )
        assertEquals(
            "15 W · 0%: > 10d",
            formatRuntimeScenarioSummary(
                loadPowerW = 15.0,
                runtimeToDepletionHours = 300.0,
                unavailableReason = null
            )
        )
    }

    @Test
    fun handlesNegativeAndDecimalPowerValues() {
        assertEquals(
            "-42 W · 0%: --",
            formatRuntimeScenarioSummary(
                loadPowerW = -42.3,
                runtimeToDepletionHours = 0.0,
                unavailableReason = null
            )
        )
        assertEquals(
            "0 W · 0%: --",
            formatRuntimeScenarioSummary(
                loadPowerW = 0.2,
                runtimeToDepletionHours = null,
                unavailableReason = null
            )
        )
    }

    @Test
    fun handlesMissingAndNonFiniteValuesGracefully() {
        assertEquals(
            "No active load",
            formatRuntimeScenarioSummary(
                loadPowerW = null,
                runtimeToDepletionHours = 2.0,
                unavailableReason = "No active load"
            )
        )
        assertEquals(
            "--",
            formatRuntimeScenarioSummary(
                loadPowerW = null,
                runtimeToDepletionHours = null,
                unavailableReason = null
            )
        )
        assertEquals(
            "Insufficient history",
            formatRuntimeScenarioSummary(
                loadPowerW = Double.NaN,
                runtimeToDepletionHours = 3.0,
                unavailableReason = "Insufficient history"
            )
        )
        assertEquals(
            "--",
            formatRuntimeScenarioSummary(
                loadPowerW = Double.POSITIVE_INFINITY,
                runtimeToDepletionHours = 3.0,
                unavailableReason = null
            )
        )
    }
}
