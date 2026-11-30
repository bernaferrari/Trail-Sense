package com.kylecorry.trail_sense.tools.waterpurification.ui

import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WATER_PURIFICATION_DURATION_SECONDS_KEY
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WATER_PURIFICATION_END_TIME_KEY
import kotlin.math.ceil
import kotlin.time.Clock
import kotlin.time.DurationUnit
import kotlin.time.Instant

internal sealed interface BoilDialState {
    data object Ready : BoilDialState
    data class Running(val end: Instant, val secondsLeft: Long, val fraction: Float?) : BoilDialState
    data object Finished : BoilDialState
}

internal fun boilDialState(
    previous: BoilDialState,
    end: Instant?,
    durationSeconds: Long?,
    now: Instant
): BoilDialState {
    if (end != null && end > now) {
        val left = ceil((end - now).toDouble(DurationUnit.SECONDS)).toLong()
        return BoilDialState.Running(
            end,
            left,
            durationSeconds?.takeIf { it > 0 }?.let { (left.toDouble() / it).coerceIn(0.0, 1.0).toFloat() }
        )
    }
    return if (previous == BoilDialState.Finished || (previous is BoilDialState.Running && previous.end <= now)) {
        BoilDialState.Finished
    } else {
        BoilDialState.Ready
    }
}

internal fun readDial(
    cache: Preferences,
    previous: BoilDialState,
    now: Instant = Clock.System.now()
): BoilDialState {
    return boilDialState(
        previous,
        cache.getInstant(WATER_PURIFICATION_END_TIME_KEY),
        cache.getLong(WATER_PURIFICATION_DURATION_SECONDS_KEY),
        now
    )
}
