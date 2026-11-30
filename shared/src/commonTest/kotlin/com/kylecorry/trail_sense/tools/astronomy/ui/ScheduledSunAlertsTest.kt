package com.kylecorry.trail_sense.tools.astronomy.ui

import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.settings.PreferenceKeys
import com.kylecorry.trail_sense.tools.astronomy.infrastructure.AstronomyPreferences
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class ScheduledSunAlertsTest {
    private val initialNow = Instant.parse("2026-03-01T00:00:00Z")
    private val newYork = Coordinate(40.7128, -74.0060)

    private class Harness(
        accept: Boolean = true,
        coordinate: Coordinate? = Coordinate(40.7128, -74.0060)
    ) {
        val cache = Preferences(MapSettings())
        val preferences = AstronomyPreferences(cache)
        var now = Instant.parse("2026-03-01T00:00:00Z")
        var accept = accept
        var coordinate = coordinate
        val calls = mutableListOf<Triple<List<Instant>, Boolean, String>>()
        lateinit var service: ScheduledSunAlerts

        init {
            service = ScheduledSunAlerts(
                "Sunrise", true, preferences, { this@Harness.coordinate },
                { id, _, times, useAlarm ->
                    calls.add(Triple(times, useAlarm, id))
                    this@Harness.accept
                },
                { now }
            )
        }
    }

    @Test
    fun enableDoesNotPrewritePreferenceAndSchedulesFutureNotificationBatch() = runTest {
        val harness = Harness()
        var preferenceDuringScheduling: Boolean? = null
        val service = ScheduledSunAlerts(
            "Sunrise", true, harness.preferences, { newYork },
            { id, _, times, useAlarm ->
                preferenceDuringScheduling = harness.preferences.sendSunriseAlerts
                harness.calls.add(Triple(times, useAlarm, id))
                true
            },
            { harness.now }
        )

        service.enable()

        assertEquals(false, preferenceDuringScheduling)
        assertTrue(service.isEnabled())
        assertTrue(service.isRunning())
        assertTrue(service.hasFinishedAttempt)
        val call = harness.calls.single()
        assertFalse(call.second)
        assertTrue(call.first.isNotEmpty())
        assertTrue(call.first.size <= ScheduledSunAlerts.NOTIFICATION_BATCH_SIZE)
        assertTrue(call.first.all { it > initialNow })
    }

    @Test
    fun firstEnableWithoutLocationDoesNotEnableAnEmptySchedule() = runTest {
        val h = Harness(coordinate = null)
        h.service.enable()
        assertTrue(h.calls.single().first.isEmpty())
        assertFalse(h.service.isEnabled())
        assertFalse(h.service.isRunning())
        assertTrue(h.service.hasFinishedAttempt)
    }

    @Test
    fun restartAfterModeChangeReschedulesWithoutPreferenceListeners() = runTest {
        val harness = Harness()
        harness.service.enable()
        val actualTimes = harness.calls.last().first

        harness.cache.putString(PreferenceKeys.sunTimeMode, "civil")
        harness.service.restart()

        assertEquals(2, harness.calls.size)
        assertNotEquals(actualTimes, harness.calls.last().first)
        assertTrue(harness.service.isRunning())
    }

    @Test
    fun failedRescheduleIsNotRunningAndAcceptedRefreshRearms() = runTest {
        val harness = Harness()
        harness.service.enable()
        assertTrue(harness.service.isRunning())

        harness.accept = false
        harness.service.restart()
        assertTrue(harness.service.isEnabled())
        assertFalse(harness.service.isRunning())

        harness.accept = true
        harness.service.restart()
        assertTrue(harness.service.isEnabled())
        assertTrue(harness.service.isRunning())
    }

    @Test
    fun failedDisableKeepsEnabledStateHonestAndSuccessfulRetryDisables() = runTest {
        val harness = Harness()
        harness.service.enable()

        harness.accept = false
        harness.service.disable()
        assertTrue(harness.service.isEnabled())
        assertTrue(harness.service.isRunning())

        harness.accept = true
        harness.service.disable()
        assertFalse(harness.service.isEnabled())
        assertFalse(harness.service.isRunning())
    }

    @Test
    fun expiredAcceptedScheduleIsNotRunning() = runTest {
        val harness = Harness()
        harness.service.enable()
        val last = harness.calls.first().first.last()

        harness.now = last + 1.seconds

        assertTrue(harness.service.isEnabled())
        assertFalse(harness.service.isRunning())
    }

    @Test
    fun alarmModeUsesTheLimitedAlarmBatchAndNoLocationClears() = runTest {
        val harness = Harness()
        harness.cache.putBoolean(PreferenceKeys.astronomyUseAlarmForSunriseAlert, true)
        harness.service.enable()

        assertTrue(harness.calls.first().second)
        assertTrue(harness.calls.first().first.size <= ScheduledSunAlerts.ALARM_BATCH_SIZE)

        harness.coordinate = null
        harness.service.restart()
        assertFalse(harness.service.isRunning())
        assertTrue(harness.calls.last().first.isEmpty())
    }
}
