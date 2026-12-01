package com.kylecorry.trail_sense.tools.astronomy.ui

import com.kylecorry.sol.units.Reading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AstroChartStateTest {
    @Test
    fun centeredChartAndSliderCoverBothSidesOfMidnight() {
        val start = Instant.parse("2026-05-10T20:00:00Z")
        val end = start + 24.hours
        val chart = AstroChartState(startTime = start, sun = listOf(Reading(0f, start), Reading(0f, end)))

        assertEquals(start + 12.hours, chart.timeAt(0.5f))
        assertEquals(end, chart.timeAt(1f))
        assertEquals(0.75f, chart.fractionAt(start + 18.hours))
    }

    @Test
    fun aLongDayUsesTheActualLastReading() {
        val start = Instant.parse("2026-11-01T04:00:00Z")
        val end = start + 25.hours
        val chart = AstroChartState(startTime = start, sun = listOf(Reading(0f, start), Reading(0f, end)))

        assertEquals(end, chart.timeAt(1f))
        assertEquals(1f, chart.fractionAt(end))
    }
}
