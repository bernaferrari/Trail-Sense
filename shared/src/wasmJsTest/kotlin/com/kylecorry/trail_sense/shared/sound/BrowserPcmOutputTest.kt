@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.kylecorry.trail_sense.shared.sound

import com.kylecorry.andromeda.sound.PcmSpeaker
import com.kylecorry.andromeda.sound.browserPcmOutputSupported
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.khronos.webgl.Float32Array
import org.khronos.webgl.get

class BrowserPcmOutputTest {

    @Test
    fun writesExactSamplesContinuouslyAndClosesOnce() = runTest {
        installPcmFixture()
        try {
            val speaker = PcmSpeaker(8000)
            speaker.write(shortArrayOf(-32768, 0, 16384, 32767))
            speaker.write(shortArrayOf(1, -1))
            val samples = renderPcmFixture().await()
            speaker.drain()

            assertEquals(-1f, samples[0])
            assertEquals(0f, samples[1])
            assertEquals(0.5f, samples[2])
            assertEquals(32767f / 32768f, samples[3])
            assertEquals(1f / 32768f, samples[4])
            assertEquals(-1f / 32768f, samples[5])
            assertEquals(0f, samples[6])
            speaker.close()
            speaker.close()
            assertEquals(1, pcmFixtureCloseCount())
            assertFailsWith<IllegalStateException> { speaker.write(ShortArray(0)) }
        } finally {
            restorePcmFixture()
        }
    }

    @Test
    fun writeWaitsForScheduledCapacity() = runTest {
        installPcmFixture()
        try {
            val speaker = PcmSpeaker(8000)
            speaker.write(ShortArray(800) { 1 })
            var completed = false
            val blocked = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
                speaker.write(ShortArray(8000))
                completed = true
            }
            assertFalse(completed)
            assertEquals(800, pcmFixtureFrameCount())
            blocked.cancelAndJoin()
            speaker.close()
            assertEquals(1, pcmFixtureCloseCount())
        } finally {
            restorePcmFixture()
        }
    }

    @Test
    fun drainWaitsForQueuedOutputAndCloseFailsWaiter() = runTest {
        installPcmFixture()
        try {
            val speaker = PcmSpeaker(8000)
            speaker.write(ShortArray(800) { 1 })
            var failure: Throwable? = null
            val draining = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    speaker.drain()
                } catch (error: Throwable) {
                    failure = error
                }
            }
            assertFalse(draining.isCompleted)
            speaker.close()
            draining.join()
            assertTrue(failure is IllegalStateException)
            assertFailsWith<IllegalStateException> { speaker.write(shortArrayOf(1)) }
        } finally {
            restorePcmFixture()
        }
    }

    @Test
    fun missingBrowserAudioConstructorIsReported() = runTest {
        maskPcmConstructors()
        try {
            assertFalse(browserPcmOutputSupported())
            assertFailsWith<IllegalStateException> { PcmSpeaker(8000) }
        } finally {
            restorePcmConstructors()
        }
    }

    @Test
    fun rejectedInitialResumeFailsPlaybackAndClosesOnce() = runTest {
        installPcmFixture("reject")
        try {
            val speaker = PcmSpeaker(8000)
            assertFailsWith<IllegalStateException> {
                withContext(Dispatchers.Default) { speaker.write(shortArrayOf(0)) }
            }
            speaker.close()
            speaker.close()
            assertEquals(1, pcmFixtureCloseCount())
        } finally {
            restorePcmFixture()
        }
    }

    @Test
    fun pendingInitialResumeTimesOutAndClosesOnce() = runTest {
        installPcmFixture("pending")
        try {
            val speaker = PcmSpeaker(8000)
            assertFailsWith<IllegalStateException> { speaker.write(shortArrayOf(0)) }
            speaker.close()
            speaker.close()
            assertEquals(1, pcmFixtureCloseCount())
        } finally {
            restorePcmFixture()
        }
    }

    @Test
    fun acceptedInitialResumeAllowsPlayback() = runTest {
        installPcmFixture("resolve")
        try {
            val speaker = PcmSpeaker(8000)
            withContext(Dispatchers.Default) { speaker.write(shortArrayOf(0)) }
            speaker.close()
            assertEquals(1, pcmFixtureCloseCount())
        } finally {
            restorePcmFixture()
        }
    }
}

@JsFun("""
(resumeMode) => {
    const previousAudio = globalThis.AudioContext;
    const previousWebkitAudio = globalThis.webkitAudioContext;
    const offline = new OfflineAudioContext(1, 32, 8000);
    globalThis.__pcmOffline = offline;
    globalThis.__pcmFrames = 0;
    class TestAudioContext {
        constructor() {
            this.destination = offline.destination;
            this.state = resumeMode === 'running' ? 'running' : 'suspended';
            this.resumeMode = resumeMode;
            this.closeCount = 0;
            globalThis.__pcmTestContext = this;
        }
        get currentTime() { return offline.currentTime; }
        createBuffer(channels, length, sampleRate) {
            globalThis.__pcmFrames += length;
            return offline.createBuffer(channels, length, sampleRate);
        }
        createBufferSource() { return offline.createBufferSource(); }
        resume() {
            if (this.resumeMode === 'resolve') {
                this.state = 'running';
                return Promise.resolve();
            }
            if (this.resumeMode === 'reject') return Promise.reject(new Error('Audio output refused'));
            if (this.resumeMode === 'pending') return new Promise(() => {});
            return Promise.resolve();
        }
        close() {
            this.closeCount++;
            this.state = 'closed';
            return Promise.resolve();
        }
    }
    globalThis.AudioContext = TestAudioContext;
    globalThis.webkitAudioContext = undefined;
    globalThis.__restorePcmFixture = () => {
        globalThis.AudioContext = previousAudio;
        globalThis.webkitAudioContext = previousWebkitAudio;
        delete globalThis.__pcmTestContext;
        delete globalThis.__pcmOffline;
        delete globalThis.__pcmFrames;
        delete globalThis.__restorePcmFixture;
    };
}
""")
private external fun installPcmFixtureMode(resumeMode: String)

private fun installPcmFixture(resumeMode: String = "running") = installPcmFixtureMode(resumeMode)

@JsFun("() => globalThis.__pcmOffline.startRendering().then(buffer => buffer.getChannelData(0))")
private external fun renderPcmFixture(): Promise<Float32Array>

@JsFun("() => globalThis.__pcmTestContext.closeCount")
private external fun pcmFixtureCloseCount(): Int

@JsFun("() => globalThis.__pcmFrames")
private external fun pcmFixtureFrameCount(): Int

@JsFun("() => globalThis.__restorePcmFixture()")
private external fun restorePcmFixture()

@JsFun("""
() => {
    globalThis.__pcmOriginalAudio = globalThis.AudioContext;
    globalThis.__pcmOriginalWebkitAudio = globalThis.webkitAudioContext;
    globalThis.AudioContext = undefined;
    globalThis.webkitAudioContext = undefined;
}
""")
private external fun maskPcmConstructors()

@JsFun("""
() => {
    globalThis.AudioContext = globalThis.__pcmOriginalAudio;
    globalThis.webkitAudioContext = globalThis.__pcmOriginalWebkitAudio;
    delete globalThis.__pcmOriginalAudio;
    delete globalThis.__pcmOriginalWebkitAudio;
}
""")
private external fun restorePcmConstructors()
