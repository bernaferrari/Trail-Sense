package com.kylecorry.trail_sense.tools.climate.infrastructure.temperatures

import kotlin.time.Duration.Companion.minutes

import com.kylecorry.sol.time.Time
import com.kylecorry.luna.concurrency.onDefault
import com.kylecorry.sol.math.Range
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Reading
import com.kylecorry.sol.units.Temperature
import com.kylecorry.trail_sense.tools.climate.infrastructure.temperatures.calculators.DailyTemperatureCalculator
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal class HistoricTemperatureRepo : ITemperatureRepo {

    private val ranges = DailyTemperatureRanges()

    override suspend fun getYearlyTemperatures(
        year: Int,
        location: Coordinate
    ): List<Pair<LocalDate, Range<Temperature>>> = onDefault {
        val monthly =
            HistoricMonthlyTemperatureRangeRepo.getMonthlyTemperatureRanges(location)

        ranges.forYear(year, monthly)
    }

    override suspend fun getTemperatures(
        location: Coordinate,
        start: Instant,
        end: Instant
    ): List<Reading<Temperature>> {
        val calculator = DailyTemperatureCalculator(location, this::getDailyTemperatureRange)

        return Time.getReadings(start, end, 10.minutes) {
            calculator.calculate(it)
        }
    }

    override suspend fun getTemperature(location: Coordinate, time: Instant): Temperature {
        val calculator = DailyTemperatureCalculator(location, this::getDailyTemperatureRange)
        return calculator.calculate(time)
    }

    override suspend fun getDailyTemperatureRange(
        location: Coordinate,
        date: LocalDate
    ): Range<Temperature> = onDefault {
        val monthly = HistoricMonthlyTemperatureRangeRepo.getMonthlyTemperatureRanges(location)
        ranges.forDate(date, monthly)
    }
}
