package com.kylecorry.trail_sense.tools.climate.infrastructure.temperatures

import com.kylecorry.luna.cache.MemoryLRUCache
import com.kylecorry.sol.math.Range
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.Temperature
import com.kylecorry.trail_sense.tools.climate.infrastructure.MonthlyValueInterpolator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.math.max
import kotlin.math.min

/** Builds the high and low curves once per set of monthly normals. Both temperature repositories use it. */
class DailyTemperatureRanges {
    private val curves = MemoryLRUCache<Pair<Int, Map<Month, Range<Temperature>>>, Curve>(size = 1)

    suspend fun forYear(year: Int, months: Map<Month, Range<Temperature>>): List<Pair<LocalDate, Range<Temperature>>> {
        val curve = curve(year, months)
        return Time.getYearlyValues(year, curve::at)
    }

    suspend fun forDate(date: LocalDate, months: Map<Month, Range<Temperature>>): Range<Temperature> =
        curve(date.year, months).at(date)

    private suspend fun curve(year: Int, months: Map<Month, Range<Temperature>>): Curve =
        curves.getOrPut(year to months) { Curve(year, months) }

    private class Curve(year: Int, months: Map<Month, Range<Temperature>>) {
        private val lows = MonthlyValueInterpolator(year, months.mapValues { it.value.start.celsius().value })
        private val highs = MonthlyValueInterpolator(year, months.mapValues { it.value.end.celsius().value })

        fun at(date: LocalDate): Range<Temperature> {
            val low = lows.interpolate(date)
            val high = highs.interpolate(date)
            return Range(Temperature.celsius(min(low, high)), Temperature.celsius(max(low, high)))
        }
    }
}
