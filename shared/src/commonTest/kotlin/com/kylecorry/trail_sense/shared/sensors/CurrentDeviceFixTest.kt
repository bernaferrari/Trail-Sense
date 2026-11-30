package com.kylecorry.trail_sense.shared.sensors

import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Reading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class CurrentDeviceFixTest {
    private val now = Instant.parse("2026-11-01T14:00:00Z")
    private fun fix(coordinate: Coordinate, accuracy: Float?) = LocationReading(coordinate, null, accuracy)

    @Test
    fun acceptsTheOriginOnlyWhenItIsARecentMeasuredFix() = runTest {
        val origin = fix(Coordinate.zero, 6f)
        val readings = flowOf(
            Reading(fix(Coordinate(40.0, -73.0), 3f), now - 5.minutes),
            Reading(fix(Coordinate(40.0, -73.0), 3f), now + 5.seconds),
            Reading(fix(Coordinate.zero, null), now),
            Reading(fix(Coordinate.zero, -1f), now),
            Reading(fix(Coordinate.zero, Float.POSITIVE_INFINITY), now),
            Reading(origin, now)
        )
        assertEquals(origin, currentDeviceFix(readings) { now })
    }

    @Test
    fun returnsNoFixIfTheSensorNeverProducesOne() = runTest {
        assertNull(currentDeviceFix(flow { awaitCancellation() }) { now })
    }

    @Test
    fun distinguishesSensorFailureFromCancellation() = runTest {
        assertNull(currentDeviceFix(flow { error("Location permission revoked") }) { now })
        assertFailsWith<CancellationException> {
            currentDeviceFix(flow { throw CancellationException("Screen closed") }) { now }
        }
    }
}
