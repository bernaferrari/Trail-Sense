package com.kylecorry.trail_sense.tools.pedometer.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

fun interface HourlyStepHistory {
    suspend fun resolve(recorded: List<HourlyStepCount>, now: Instant, retention: Duration): List<HourlyStepCount>
}

/** Reconciles the system's seven-day history with recorded hours, without importing steps into a session. */
internal class RecentStepHistory(
    private val canRead: () -> Boolean,
    private val read: suspend (from: Instant, to: Instant) -> Long?
) : HourlyStepHistory {
    private val lock = Mutex()
    private val completed = mutableMapOf<Pair<Instant, Instant>, Long>()

    override suspend fun resolve(
        recorded: List<HourlyStepCount>,
        now: Instant,
        retention: Duration
    ): List<HourlyStepCount> = lock.withLock {
        val earliest = now - retention.coerceIn(Duration.ZERO, 7.days)
        completed.keys.removeAll { it.first < earliest }
        if (!canRead()) {
            completed.clear()
            return@withLock recorded
        }
        val result = recorded.map { hour ->
            val end = minOf(hour.endTime, now)
            // A partial hour at the seven-day boundary cannot replace a whole recorded hour.
            if (hour.startTime < earliest || hour.startTime >= end) return@map hour
            val key = hour.startTime to hour.endTime
            val steps = completed[key] ?: read(hour.startTime, end)?.takeIf { it >= 0 }?.also {
                if (hour.endTime <= now) completed[key] = it
            }
            if (steps == null) hour else hour.copy(steps = steps)
        }
        if (canRead()) result else {
            completed.clear()
            recorded
        }
    }
}
