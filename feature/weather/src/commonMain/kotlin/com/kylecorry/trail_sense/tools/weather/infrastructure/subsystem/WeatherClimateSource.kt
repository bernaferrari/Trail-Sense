package com.kylecorry.trail_sense.tools.weather.infrastructure.subsystem

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.tools.climate.infrastructure.temperatures.ITemperatureRepo
import kotlinx.datetime.Month

/** Climate history needed by weather forecasting. */
interface WeatherClimateSource : ITemperatureRepo {
    suspend fun getMonthlyPrecipitation(location: Coordinate): Map<Month, Distance>
}
