package com.kylecorry.trail_sense.shared.subsystems

import com.kylecorry.andromeda.core.tryOrLog
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.andromeda.sound.SoundPlayer
import com.kylecorry.andromeda.sound.stream.AudioStream
import com.kylecorry.andromeda.sound.streamPlayer
import com.kylecorry.trail_sense.shared.events.ToolBroadcasts
import com.kylecorry.trail_sense.shared.withId
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.SleepSound
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.WhiteNoisePlayer
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.BrownNoiseAudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.CricketsAudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.FanNoiseAudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.OceanWavesAudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.PinkNoiseAudioStream
import com.kylecorry.trail_sense.tools.whitenoise.infrastructure.streams.WhiteNoiseAudioStream
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Main-owned sleep playback. [play], [stop], and [clearSleepTimer] are main-UI-thread confined;
 * timers, interruptions, and backend failures are marshalled back to that owner before touching state.
 */
class SharedWhiteNoisePlayer internal constructor(
    private val cache: Preferences,
    private val sleepAudioSession: SleepAudioSession? = null,
    private val controlScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val now: () -> Instant = { Clock.System.now() },
    private val playerFactory: (CoroutineScope, AudioStream) -> SoundPlayer = { playerScope, stream ->
        streamPlayer(playerScope, stream)
    }
) : WhiteNoisePlayer {
    private var player: SoundPlayer? = null
    private var playbackToken = 0L
    private var activeToken = 0L
    private var sessionToken = 0L
    private var sessionActive = false
    private var sleepTimer: Job? = null
    private val delayedFailure = atomic(false)

    private val backendJob = SupervisorJob(controlScope.coroutineContext[Job])
    private val backendScope = CoroutineScope(
        controlScope.coroutineContext + backendJob + Dispatchers.Default
    )

    init {
        // A persisted deadline cannot outlive the process-owned playback session.
        cache.remove(WhiteNoisePlayer.CACHE_KEY_OFF_TIME)
    }

    override val isRunning: Boolean
        get() = player?.isOn() == true

    override fun consumePlaybackFailure(): Boolean =
        delayedFailure.compareAndSet(expect = true, update = false)

    override fun play(sleepSound: SleepSound?, duration: Duration?): Boolean {
        val chosen = chooseSound(sleepSound)
        val token = ++playbackToken
        val activatedHere = activateSession(token)
        if (sleepAudioSession != null && !sessionActive && !activatedHere) return false

        val created = try {
            startPlayer(streamFor(chosen), token)
        } catch (error: kotlinx.coroutines.CancellationException) {
            if (activatedHere) deactivateSessionIfOwner(token)
            throw error
        }
        if (created == null) {
            if (activatedHere) deactivateSessionIfOwner(token)
            return false
        }
        if (token != playbackToken) {
            created.release()
            if (activatedHere) deactivateSessionIfOwner(token)
            return false
        }

        val replaced = player
        player = created
        activeToken = token
        cache.putLong(WhiteNoisePlayer.CACHE_KEY_SLEEP_SOUND_ID, chosen.id)
        if (duration != null) replaceSleepTimer(now() + duration)
        replaced?.release()
        ToolBroadcasts.broadcast(BROADCAST_PLAYBACK_STATE_CHANGED)
        return true
    }

    override fun stop() {
        playbackToken++
        val timer = sleepTimer
        sleepTimer = null
        timer?.cancel()
        cache.remove(WhiteNoisePlayer.CACHE_KEY_OFF_TIME)

        val replaced = player
        player = null
        activeToken = 0L
        val wasRunning = replaced?.isOn() == true
        val releaseSession = sessionActive
        sessionActive = false
        sessionToken = 0L

        replaced?.release()
        if (releaseSession) sleepAudioSession?.deactivate()
        if (wasRunning) {
            ToolBroadcasts.broadcast(BROADCAST_PLAYBACK_STATE_CHANGED)
            ToolBroadcasts.broadcast(BROADCAST_PLAYBACK_FINISHED)
        }
    }

    override fun clearSleepTimer() {
        val timer = sleepTimer
        sleepTimer = null
        timer?.cancel()
        cache.remove(WhiteNoisePlayer.CACHE_KEY_OFF_TIME)
    }

    private fun chooseSound(sleepSound: SleepSound?): SleepSound {
        if (sleepSound != null) return sleepSound
        val savedId = cache.getLong(WhiteNoisePlayer.CACHE_KEY_SLEEP_SOUND_ID) ?: SleepSound.PinkNoise.id
        return SleepSound.entries.withId(savedId) ?: SleepSound.PinkNoise
    }

    private fun streamFor(sound: SleepSound): AudioStream {
        return when (sound) {
            SleepSound.WhiteNoise -> WhiteNoiseAudioStream()
            SleepSound.PinkNoise -> PinkNoiseAudioStream()
            SleepSound.BrownNoise -> BrownNoiseAudioStream()
            SleepSound.Crickets -> CricketsAudioStream()
            SleepSound.CricketsNoChirp -> CricketsAudioStream(false)
            SleepSound.OceanWaves -> OceanWavesAudioStream()
            SleepSound.Fan -> FanNoiseAudioStream()
        }
    }

    private fun activateSession(token: Long): Boolean {
        val session = sleepAudioSession ?: return false
        if (sessionActive) return false
        val activated = try {
            session.activate {
                controlScope.launch { handleInterruption(token) }
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            session.deactivate()
            throw error
        } catch (_: Exception) {
            session.deactivate()
            false
        }
        if (activated) {
            sessionActive = true
            sessionToken = token
        }
        return activated
    }

    private fun deactivateSessionIfOwner(token: Long) {
        if (!sessionActive || sessionToken != token) return
        sessionActive = false
        sessionToken = 0L
        sleepAudioSession?.deactivate()
    }

    private fun startPlayer(stream: AudioStream, token: Long): SoundPlayer? {
        var candidate: SoundPlayer? = null
        val created = try {
            candidate = playerFactory(backendPlayerScope(token), stream)
            candidate.fadeOn()
            candidate
        } catch (error: kotlinx.coroutines.CancellationException) {
            tryOrLog { candidate?.release() }
            throw error
        } catch (_: Exception) {
            tryOrLog { candidate?.release() }
            null
        }
        val started = created?.isOn() == true
        if (!started) tryOrLog { created?.release() }
        return if (started) created else null
    }

    private fun backendPlayerScope(token: Long): CoroutineScope {
        val handler = CoroutineExceptionHandler { _, _ ->
            controlScope.launch {
                if (activeToken == token && player != null) stopWithFailure()
            }
        }
        return CoroutineScope(backendScope.coroutineContext + handler)
    }

    private fun replaceSleepTimer(endTime: Instant) {
        cache.putInstant(WhiteNoisePlayer.CACHE_KEY_OFF_TIME, endTime)
        val oldTimer = sleepTimer
        val timer = controlScope.launch(start = CoroutineStart.LAZY) {
            while (true) {
                val remaining = endTime - now()
                if (remaining <= Duration.ZERO) break
                delay(minOf(remaining, 1.minutes))
            }
            if (sleepTimer === currentCoroutineContext()[Job]) stop()
        }
        sleepTimer = timer
        oldTimer?.cancel()
        timer.start()
    }

    private fun handleInterruption(token: Long) {
        if (sessionActive && sessionToken == token) stop()
    }

    private fun stopWithFailure() {
        delayedFailure.value = true
        stop()
    }

    companion object {
        const val BROADCAST_PLAYBACK_STATE_CHANGED = "whitenoise-broadcast-playback-state-changed"
        const val BROADCAST_PLAYBACK_FINISHED = "whitenoise-broadcast-playback-finished"
    }
}
