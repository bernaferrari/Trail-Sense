package com.kylecorry.trail_sense.tools.waterpurification

import com.kylecorry.trail_sense.tools.waterpurification.ui.BoilDialState
import com.kylecorry.trail_sense.tools.waterpurification.ui.boilDialState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class BoilDialStateTest {
    private val now = Instant.parse("2026-11-01T14:00:00Z")

    @Test
    fun restoredRunUsesStoredTotalForHalfOfOneMinute() {
        val state = boilDialState(
            BoilDialState.Ready,
            end = now + 30.seconds,
            durationSeconds = 60,
            now = now
        )

        assertEquals(0.5f, (state as BoilDialState.Running).fraction)
    }

    @Test
    fun restoredRunUsesStoredTotalForThirtySecondsOfThreeMinutes() {
        val state = boilDialState(
            BoilDialState.Ready,
            end = now + 30.seconds,
            durationSeconds = 3.minutes.inWholeSeconds,
            now = now
        )

        assertEquals(1f / 6f, (state as BoilDialState.Running).fraction)
    }

    @Test
    fun finalFractionOfASecondStillReadsOneSecond() {
        val state = boilDialState(
            BoilDialState.Ready,
            end = now + 0.2.seconds,
            durationSeconds = 60,
            now = now
        )

        assertEquals(1, (state as BoilDialState.Running).secondsLeft)
    }

    @Test
    fun naturalExpiryObservedWhileRunningFinishes() {
        val end = now - 1.seconds
        val running = BoilDialState.Running(end, 0, 0f)

        assertEquals(BoilDialState.Finished, boilDialState(running, end, 60, now))
    }

    @Test
    fun externalCancelBeforeDeadlineReturnsReady() {
        val end = now + 30.seconds
        val running = BoilDialState.Running(end, 30, 0.5f)

        assertEquals(BoilDialState.Ready, boilDialState(running, null, null, now))
    }

    @Test
    fun legacyDeadlineWithoutTotalHasNeutralFraction() {
        val state = boilDialState(
            BoilDialState.Ready,
            end = now + 30.seconds,
            durationSeconds = null,
            now = now
        ) as BoilDialState.Running

        assertEquals(30, state.secondsLeft)
        assertEquals(null, state.fraction)
    }

    @Test
    fun expiredRecordFromEarlierSessionReturnsReady() {
        assertEquals(
            BoilDialState.Ready,
            boilDialState(BoilDialState.Ready, now - 1.seconds, 60, now)
        )
    }
}
