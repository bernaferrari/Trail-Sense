package com.kylecorry.trail_sense.tools.paths.infrastructure

import com.kylecorry.andromeda.core.sensors.Altimeter
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.shared.sensors.gps.ModularGPSData
import com.kylecorry.trail_sense.tools.paths.infrastructure.commands.backtrackWaypoint
import kotlin.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class BacktrackWaypointTest {
    @Test
    fun invalidElevationDoesNotDiscardAValidLocationOrSaveAnOldAltitude() {
        val gps = ModularGPSData(location = Coordinate(44.0, -71.0), hasValidReading = true)
        val altimeter = mock<Altimeter>()
        whenever(altimeter.altitude).thenReturn(580f)
        val time = Instant.fromEpochMilliseconds(1000)
        val point = backtrackWaypoint(gps, altimeter, time, null)
        assertEquals(gps.location, point?.coordinate)
        assertNull(point?.elevation)

        whenever(altimeter.hasValidReading).thenReturn(true)
        whenever(altimeter.altitude).thenReturn(0f)
        assertEquals(0f, backtrackWaypoint(gps, altimeter, time, null)?.elevation)
        gps.hasValidReading = false
        assertNull(backtrackWaypoint(gps, altimeter, time, null))
    }
}
