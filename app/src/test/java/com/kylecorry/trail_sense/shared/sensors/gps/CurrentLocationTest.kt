package com.kylecorry.trail_sense.shared.sensors.gps

import com.kylecorry.andromeda.sense.location.GpsSensor
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CurrentLocationTest {
    private val point = Coordinate(44.0, -71.0)
    private val sensor = ModularGPSData(location = point, hasValidReading = true)

    @Test
    fun deviceLocationRequiresAValidFix() {
        assertEquals(point, sensor.currentLocationOrNull())
        assertEquals(point, sensor.currentLocationOrNull(allowManual = false))
        sensor.hasValidReading = false
        assertNull(sensor.currentLocationOrNull())
        assertNull(sensor.currentLocationOrNull(allowManual = false))
    }

    @Test
    fun manualLocationIsAvailableForNavigationOnly() {
        val manual = object : GpsSensor by sensor, InactiveGPS {}
        assertEquals(point, manual.currentLocationOrNull())
        assertNull(manual.currentLocationOrNull(allowManual = false))
        sensor.hasValidReading = false
        assertNull(manual.currentLocationOrNull())
    }

    @Test
    fun cachedAndTimeZonePositionsAreNeverCurrentFixes() {
        val timeZone = object : GpsSensor by sensor, InactiveGPS, MockedGPS {}
        val cached = object : GpsSensor by sensor, InactiveGPS, MockedGPS, CachedLocationGPS {}
        for (source in listOf<GpsSensor>(timeZone, cached)) {
            assertNull(source.currentLocationOrNull())
            assertNull(source.currentLocationOrNull(allowManual = false))
        }
    }
}
