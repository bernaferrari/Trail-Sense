package com.kylecorry.trail_sense.tools.waterpurification.infrastructure

import com.kylecorry.andromeda.preferences.Preferences
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class WaterBoilCountdownTest {
    private val now = Instant.parse("2026-11-01T14:00:00Z")

    @Test
    fun persistsDeadlineOnlyWhenScheduleIsAccepted() = runTest {
        val cache = Preferences(MapSettings())
        var scheduled = true
        val timer = WaterBoilCountdown(cache, true, { end, seconds ->
            assertEquals(60, seconds)
            assertEquals(now + 60.seconds, end)
            scheduled
        }, { true }) { now }

        assertTrue(timer.start(60))
        assertEquals(now + 60.seconds, cache.getInstant(WATER_PURIFICATION_END_TIME_KEY))
        assertEquals(60, cache.getLong(WATER_PURIFICATION_DURATION_SECONDS_KEY))

        scheduled = false
        assertFalse(timer.start(60))
        assertNull(cache.getInstant(WATER_PURIFICATION_END_TIME_KEY))
        assertNull(cache.getLong(WATER_PURIFICATION_DURATION_SECONDS_KEY))
    }

    @Test
    fun removesDeadlineOnlyWhenCancellationIsAccepted() = runTest {
        val cache = Preferences(MapSettings())
        var cancelAccepted = false
        val timer = WaterBoilCountdown(cache, true, { _, _ -> true }, { cancelAccepted }) { now }
        assertTrue(timer.start(60))
        val end = cache.getInstant(WATER_PURIFICATION_END_TIME_KEY)

        assertFalse(timer.stop())
        assertEquals(end, cache.getInstant(WATER_PURIFICATION_END_TIME_KEY))
        assertEquals(60, cache.getLong(WATER_PURIFICATION_DURATION_SECONDS_KEY))

        cancelAccepted = true
        assertTrue(timer.stop())
        assertNull(cache.getInstant(WATER_PURIFICATION_END_TIME_KEY))
        assertNull(cache.getLong(WATER_PURIFICATION_DURATION_SECONDS_KEY))
    }

    @Test
    fun rejectsNonPositiveDurations() = runTest {
        val timer = WaterBoilCountdown(Preferences(MapSettings()), false, { _, _ -> true }, { true }) { now }
        assertFailsWith<IllegalArgumentException> { timer.start(0) }
    }
}
