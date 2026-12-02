package com.kylecorry.trail_sense.tools.climate.infrastructure

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.interpolation.LocalNewtonInterpolator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil

/** A curve through the mid-month values, extended across both year boundaries. */
class MonthlyValueInterpolator(year: Int, monthlyValues: Map<Month, Float>) {
    private val midYear = LocalDate(year, Month.JULY, 1)
    private val curve = run {
        val dates = buildList {
            add(LocalDate(year - 1, Month.NOVEMBER, 15))
            add(LocalDate(year - 1, Month.DECEMBER, 15))
            for (month in Month.entries) add(LocalDate(year, month, 15))
            add(LocalDate(year + 1, Month.JANUARY, 15))
            add(LocalDate(year + 1, Month.FEBRUARY, 15))
        }
        val points = dates.map { date ->
            Vector2(midYear.daysUntil(date).toFloat(), monthlyValues[date.month] ?: 0f)
        }
        LocalNewtonInterpolator(points, 3)
    }

    fun interpolate(date: LocalDate): Float = curve.interpolate(midYear.daysUntil(date).toFloat())
}
