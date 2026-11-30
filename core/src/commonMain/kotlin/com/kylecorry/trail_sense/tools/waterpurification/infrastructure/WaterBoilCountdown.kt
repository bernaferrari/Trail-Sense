package com.kylecorry.trail_sense.tools.waterpurification.infrastructure

import com.kylecorry.andromeda.preferences.Preferences
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

const val WATER_PURIFICATION_END_TIME_KEY = "water_purification_start_time"
const val WATER_PURIFICATION_DURATION_SECONDS_KEY = "water_purification_duration_seconds"

fun clearWaterBoilCountdown(cache: Preferences) {
    cache.remove(WATER_PURIFICATION_DURATION_SECONDS_KEY)
    cache.remove(WATER_PURIFICATION_END_TIME_KEY)
}

class WaterBoilCountdown(
    private val cache: Preferences,
    override val supportsAlarmMode: Boolean,
    private val schedule: suspend (Instant, Long) -> Boolean,
    private val cancel: suspend () -> Boolean,
    private val now: () -> Instant = Clock.System::now
) : WaterPurificationTimer {
    private val changes = Mutex()

    override suspend fun start(seconds: Long): Boolean = changes.withLock {
        require(seconds > 0)
        val end = now() + seconds.seconds
        withContext(NonCancellable) {
            val accepted = schedule(end, seconds)
            if (accepted) {
                cache.putLong(WATER_PURIFICATION_DURATION_SECONDS_KEY, seconds)
                cache.putInstant(WATER_PURIFICATION_END_TIME_KEY, end)
            } else {
                clearWaterBoilCountdown(cache)
            }
            accepted
        }
    }

    override suspend fun stop(): Boolean = changes.withLock {
        withContext(NonCancellable) {
            cancel().also { if (it) clearWaterBoilCountdown(cache) }
        }
    }
}
