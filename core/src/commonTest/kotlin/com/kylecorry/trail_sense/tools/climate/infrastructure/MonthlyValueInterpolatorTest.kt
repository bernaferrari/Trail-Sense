package com.kylecorry.trail_sense.tools.climate.infrastructure

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.units.Temperature
import com.kylecorry.trail_sense.tools.climate.infrastructure.temperatures.DailyTemperatureRanges
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonthlyValueInterpolatorTest {

    @Test
    fun canInterpolateFromDecemberTowardJanuary() {
        val monthlyValues = Month.entries.associateWith { (it.ordinal + 1).toFloat() }
        val interpolator = MonthlyValueInterpolator(2025, monthlyValues)

        val decemberValue = interpolator.interpolate(LocalDate(2025, Month.DECEMBER, 15))
        val lateDecemberValue = interpolator.interpolate(LocalDate(2025, Month.DECEMBER, 16))

        assertTrue(
            lateDecemberValue < decemberValue,
            "December 16 should move from December's value toward January's lower value"
        )
    }

    @Test
    fun yearlyAndDailyRangesFollowTheSelectedLocationAcrossLeapYears() = runTest {
        val ranges = DailyTemperatureRanges()
        val cold = Range(Temperature.celsius(-10f), Temperature.celsius(-2f))
        val warm = Range(Temperature.celsius(12f), Temperature.celsius(24f))
        val coldMonths = Month.entries.associateWith { cold }
        val warmMonths = Month.entries.associateWith { warm }

        val leapYear = ranges.forYear(2024, coldMonths)
        assertEquals(366, leapYear.size)
        val leapDay = LocalDate(2024, Month.FEBRUARY, 29)
        assertEquals(cold, leapYear.single { it.first == leapDay }.second)
        assertEquals(warm, ranges.forDate(leapDay, warmMonths))
        assertEquals(cold, ranges.forDate(leapDay, coldMonths))
        assertEquals(365, ranges.forYear(2025, warmMonths).size)
    }
}
