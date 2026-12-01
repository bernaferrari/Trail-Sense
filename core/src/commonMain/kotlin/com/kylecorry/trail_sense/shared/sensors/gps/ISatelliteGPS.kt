package com.kylecorry.trail_sense.shared.sensors.gps

import com.kylecorry.andromeda.sense.location.GpsSensor
import com.kylecorry.andromeda.sense.location.SatelliteStatusSensor
import com.kylecorry.sol.units.Coordinate

interface ISatelliteGPS : GpsSensor, SatelliteStatusSensor

/** A device fix or an explicitly supplied position suitable for navigation. */
fun GpsSensor.currentLocationOrNull(allowManual: Boolean = true): Coordinate? {
    if (!hasValidReading || this is MockedGPS || (!allowManual && this is InactiveGPS)) {
        return null
    }
    return location
}
