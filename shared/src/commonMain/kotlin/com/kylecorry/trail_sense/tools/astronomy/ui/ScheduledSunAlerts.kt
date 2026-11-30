package com.kylecorry.trail_sense.tools.astronomy.ui

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.shared.events.ToolBroadcasts
import com.kylecorry.trail_sense.tools.astronomy.AstronomyBroadcasts
import com.kylecorry.trail_sense.tools.astronomy.domain.AstronomyService
import com.kylecorry.trail_sense.tools.astronomy.infrastructure.AstronomyPreferences
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Schedules a bounded rolling horizon of almanac alerts when the host can deliver them locally. */
internal class ScheduledSunAlerts(
    override val name: String,
    private val isSunrise: Boolean,
    private val preferences: AstronomyPreferences,
    private val location: suspend () -> Coordinate?,
    private val replaceAlerts: suspend (id: String, title: String, times: List<Instant>, useAlarm: Boolean) -> Boolean,
    private val now: () -> Instant = Clock.System::now,
    override val supportsAlarmMode: Boolean = true
) : ToolService {
    override val id = if (isSunrise) AstronomyBroadcasts.SERVICE_SUNRISE_ALERTS else AstronomyBroadcasts.SERVICE_SUNSET_ALERTS
    private val astronomy = AstronomyService()
    private val changes = Mutex()
    private var lastScheduledUntil: Instant? = null

    /** Whether a schedule or clear attempt has completed since construction. */
    var hasFinishedAttempt: Boolean = false
        private set

    override fun getFrequency() = 1.days
    override fun isRunning(): Boolean {
        val until = lastScheduledUntil ?: return false
        return isEnabled() && until > now()
    }

    override fun isEnabled() = if (isSunrise) preferences.sendSunriseAlerts else preferences.sendSunsetAlerts
    override fun isBlocked() = false

    override suspend fun enable() = changes.withLock {
        val wasEnabled = isEnabled()
        val accepted = schedule()
        if (accepted && !wasEnabled) {
            setEnabledPreference(true)
            broadcastPreference(true)
        }
        hasFinishedAttempt = true
        broadcastState()
    }

    override suspend fun disable() = changes.withLock {
        val wasEnabled = isEnabled()
        val cleared = clearNativeSchedule()
        lastScheduledUntil = if (cleared) null else lastScheduledUntil
        if (cleared && wasEnabled) {
            setEnabledPreference(false)
            broadcastPreference(false)
        }
        hasFinishedAttempt = true
        broadcastState()
    }

    override suspend fun restart() = changes.withLock {
        if (isEnabled()) {
            schedule()
            hasFinishedAttempt = true
            broadcastState()
        }
    }

    override suspend fun stop() = changes.withLock {
        if (clearNativeSchedule()) lastScheduledUntil = null
        hasFinishedAttempt = true
        broadcastState()
    }

    private suspend fun schedule(): Boolean {
        val coordinate = location()
        if (coordinate == null) {
            lastScheduledUntil = null
            clearNativeSchedule()
            return false
        }

        val current = now()
        val useAlarm = useAlarm()
        val limit = if (useAlarm) ALARM_BATCH_SIZE else NOTIFICATION_BATCH_SIZE
        val horizon = if (useAlarm) ALARM_HORIZON_DAYS.days else NOTIFICATION_HORIZON_DAYS.days
        val leadTime = if (isSunrise) preferences.sunriseAlertMinutesBefore.minutes else preferences.sunsetAlertMinutesBefore.minutes
        val times = withContext(Dispatchers.Default) {
            val mode = preferences.sunTimesMode
            var after = current + leadTime
            buildList {
                repeat(limit) {
                    val event = if (isSunrise) astronomy.getNextSunrise(coordinate, mode, after)
                    else astronomy.getNextSunset(coordinate, mode, after)
                    if (event == null || event - current > horizon) return@buildList
                    val alertAt = event - leadTime
                    if (alertAt > current) add(alertAt)
                    after = event + 1.seconds
                }
            }
        }

        if (times.isEmpty()) {
            lastScheduledUntil = null
            clearNativeSchedule()
            return false
        }

        val accepted = withContext(NonCancellable) { replaceAlerts(id, name, times, useAlarm) }
        lastScheduledUntil = if (accepted) times.last() else null
        return accepted
    }

    private suspend fun clearNativeSchedule(): Boolean =
        withContext(NonCancellable) { replaceAlerts(id, name, emptyList(), false) }

    private fun useAlarm(): Boolean =
        if (isSunrise) preferences.useAlarmForSunriseAlert else preferences.useAlarmForSunsetAlert

    private fun setEnabledPreference(value: Boolean) {
        if (isSunrise) preferences.sendSunriseAlerts = value else preferences.sendSunsetAlerts = value
    }

    private fun broadcastPreference(enabled: Boolean) {
        ToolBroadcasts.broadcast(
            if (isSunrise) {
                if (enabled) AstronomyBroadcasts.SUNRISE_ALERTS_ENABLED else AstronomyBroadcasts.SUNRISE_ALERTS_DISABLED
            } else {
                if (enabled) AstronomyBroadcasts.SUNSET_ALERTS_ENABLED else AstronomyBroadcasts.SUNSET_ALERTS_DISABLED
            }
        )
    }

    private fun broadcastState() {
        ToolBroadcasts.broadcast(
            if (isSunrise) AstronomyBroadcasts.SUNRISE_ALERTS_STATE_CHANGED else AstronomyBroadcasts.SUNSET_ALERTS_STATE_CHANGED
        )
    }

    companion object {
        const val NOTIFICATION_BATCH_SIZE = 28
        const val ALARM_BATCH_SIZE = 7
        private const val NOTIFICATION_HORIZON_DAYS = 28L
        private const val ALARM_HORIZON_DAYS = 7L
    }
}
