package com.kylecorry.trail_sense.tools.climate

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.tools.weather.infrastructure.subsystem.IWeatherSubsystem
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Month
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateDataTest {
    @Test
    fun loadsBundledNormalsAtTwoLocationsWithoutOpeningAnActivity() = runBlocking {
        val weather = getAppService<IWeatherSubsystem>()

        suspend fun januaryLow(location: Coordinate, januaryPixel: Int): Float = coroutineScope {
            val temperatures = async { weather.getTemperatureRanges(2024, location, Distance.meters(0f), false) }
            val precipitation = async { weather.getMonthlyPrecipitation(location) }
            val monthly = precipitation.await()
            assertEquals(12, monthly.size)
            // The January asset stores mean daily millimeters × 30 in the low and high bytes.
            val january = monthly.getValue(Month.JANUARY).convertTo(DistanceUnits.Millimeters)
            assertEquals(januaryPixel * 31 / 30f, january.value, 0.01f)
            val daily = temperatures.await()
            assertEquals(366, daily.size)
            daily.first().second.start.celsius().value
        }

        val massachusetts = januaryLow(Coordinate(42.0, -72.0), 98)
        val cairo = januaryLow(Coordinate(30.0, 31.0), 5)
        assertTrue("Cairo's January low should be warmer", cairo > massachusetts)
    }
}
