package com.kylecorry.trail_sense.shared.subsystems

import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.andromeda.sound.SoundPlayer
import com.kylecorry.andromeda.sound.stream.AudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.SleepSound
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.WhiteNoisePlayer
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SharedWhiteNoisePlayerTest {
    private class FakeSession : SleepAudioSession {
        var activateResult = true
        var activateCount = 0
        var deactivateCount = 0
        val interruptions = mutableListOf<() -> Unit>()

        override fun activate(onInterrupted: () -> Unit): Boolean {
            activateCount++
            if (activateResult) interruptions.add(onInterrupted)
            return activateResult
        }

        override fun deactivate() {
            deactivateCount++
        }

        fun interrupt(index: Int = interruptions.lastIndex) {
            interruptions[index].invoke()
        }
    }

    private open class FakeSoundPlayer : SoundPlayer {
        var on = false
        var releaseCount = 0
        var fadeOnCount = 0

        override fun on() {
            on = true
        }

        override fun off() {
            on = false
        }

        override fun isOn(): Boolean = on

        override fun fadeOn() {
            fadeOnCount++
            on = true
        }

        override fun fadeOff(releaseWhenOff: Boolean) {
            on = false
            if (releaseWhenOff) release()
        }

        override fun setVolume(volume: Float) = Unit

        override fun release() {
            releaseCount++
            on = false
        }
    }

    private class Harness(
        scope: CoroutineScope,
        activateResult: Boolean = true,
        now: () -> Instant = { kotlin.time.Clock.System.now() }
    ) {
        val cache = Preferences(MapSettings())
        val session = FakeSession().apply { this.activateResult = activateResult }
        val createdPlayers = mutableListOf<FakeSoundPlayer>()
        val playerContexts = mutableListOf<CoroutineContext>()
        var factoryCalls = 0
        val player = SharedWhiteNoisePlayer(
            cache = cache,
            sleepAudioSession = session,
            controlScope = scope,
            now = now,
            playerFactory = { playerScope: CoroutineScope, _: AudioStream ->
                factoryCalls++
                playerContexts.add(playerScope.coroutineContext)
                FakeSoundPlayer().also(createdPlayers::add)
            }
        )
    }

    @Test
    fun activationFailureDoesNotStartAStreamOrDeadline() = runTest {
        val harness = Harness(backgroundScope, activateResult = false)

        assertFalse(harness.player.play(SleepSound.PinkNoise, 10.seconds))

        assertEquals(0, harness.factoryCalls)
        assertNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
        assertFalse(harness.player.isRunning)
        assertEquals(0, harness.session.deactivateCount)
        assertFalse(harness.player.consumePlaybackFailure())
    }

    @Test
    fun nativeStartFailureReleasesTheSessionAndDoesNotWriteADeadline() = runTest {
        val harness = Harness(backgroundScope)
        val failing = SharedWhiteNoisePlayer(
            cache = harness.cache,
            sleepAudioSession = harness.session,
            controlScope = backgroundScope,
            playerFactory = { _, _ ->
                object : FakeSoundPlayer() {
                    override fun fadeOn() {
                        throw IllegalStateException("native start failed")
                    }
                }
            }
        )

        assertFalse(failing.play(SleepSound.WhiteNoise, 10.seconds))

        assertFalse(failing.isRunning)
        assertNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
        assertEquals(1, harness.session.deactivateCount)
        assertFalse(failing.consumePlaybackFailure())
    }

    @Test
    fun interruptionStopsPlaybackAndReleasesTheSession() = runTest {
        val harness = Harness(backgroundScope)

        assertTrue(harness.player.play(SleepSound.Fan, 10.seconds))
        assertTrue(harness.player.isRunning)
        assertNotNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))

        harness.session.interrupt()
        runCurrent()

        assertFalse(harness.player.isRunning)
        assertEquals(1, harness.createdPlayers.single().releaseCount)
        assertEquals(1, harness.session.deactivateCount)
        assertNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
    }

    @Test
    fun staleInterruptionAfterRestartCannotStopTheNewSound() = runTest {
        val harness = Harness(backgroundScope)

        assertTrue(harness.player.play(SleepSound.WhiteNoise))
        harness.player.stop()
        assertTrue(harness.player.play(SleepSound.PinkNoise))

        harness.session.interrupt(0)

        assertTrue(harness.player.isRunning)
        assertEquals(1, harness.createdPlayers[0].releaseCount)
        assertEquals(0, harness.createdPlayers[1].releaseCount)
        assertEquals(1, harness.session.deactivateCount)
    }

    @Test
    fun interruptionAfterReplacingDuringTheSameSessionStopsTheCurrentSound() = runTest {
        val harness = Harness(backgroundScope)

        assertTrue(harness.player.play(SleepSound.WhiteNoise))
        assertTrue(harness.player.play(SleepSound.PinkNoise))

        harness.session.interrupt()
        runCurrent()

        assertFalse(harness.player.isRunning)
        assertEquals(1, harness.createdPlayers[1].releaseCount)
        assertEquals(1, harness.session.deactivateCount)
    }

    @Test
    fun sleepTimerExpiryStopsAndReleasesWithoutResuming() = runTest {
        val harness = Harness(backgroundScope, now = { Instant.fromEpochMilliseconds(currentTime) })

        assertTrue(harness.player.play(SleepSound.BrownNoise, 1.seconds))
        assertTrue(harness.player.isRunning)

        advanceTimeBy(999)
        assertTrue(harness.player.isRunning)
        advanceTimeBy(2)

        assertFalse(harness.player.isRunning)
        assertEquals(1, harness.createdPlayers.single().releaseCount)
        assertEquals(1, harness.session.deactivateCount)
        assertNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
    }

    @Test
    fun queuedFailureFromAnOldBackendCannotStopANewSoundOrDeadline() = runTest {
        val harness = Harness(backgroundScope, now = { Instant.fromEpochMilliseconds(currentTime) })

        assertTrue(harness.player.play(SleepSound.WhiteNoise, 10.seconds))
        val oldDeadline = harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME)
        val oldContext = harness.playerContexts[0]
        val oldHandler = oldContext[CoroutineExceptionHandler]!!
        oldHandler.handleException(oldContext, IllegalStateException("old stream failed"))

        harness.player.stop()
        assertTrue(harness.player.play(SleepSound.PinkNoise, 20.seconds))
        val newDeadline = harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME)
        runCurrent()

        assertTrue(harness.player.isRunning)
        assertEquals(newDeadline, harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
        assertNotNull(newDeadline)
        assertEquals(0, harness.createdPlayers[1].releaseCount)
        assertFalse(harness.player.consumePlaybackFailure())
        assertTrue(newDeadline != oldDeadline)

        val newContext = harness.playerContexts[1]
        val newHandler = newContext[CoroutineExceptionHandler]!!
        newHandler.handleException(newContext, IllegalStateException("new stream failed"))
        runCurrent()

        assertFalse(harness.player.isRunning)
        assertNull(harness.cache.getInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME))
        assertTrue(harness.player.consumePlaybackFailure())
    }

}
