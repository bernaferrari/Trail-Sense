@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.kylecorry.andromeda.sound

import kotlin.js.JsBoolean
import kotlin.js.Promise
import kotlin.js.toBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.khronos.webgl.Float32Array
import org.khronos.webgl.set

private external interface BrowserAudioContext : JsAny {
    val state: String
    val currentTime: Double
    val destination: JsAny
    fun createBuffer(channels: Int, length: Int, sampleRate: Int): BrowserAudioBuffer
    fun createBufferSource(): BrowserAudioBufferSource
}

private external interface BrowserAudioBuffer : JsAny {
    fun getChannelData(channel: Int): Float32Array
}

private external interface BrowserAudioBufferSource : JsAny {
    var buffer: BrowserAudioBuffer
    fun connect(destination: JsAny)
    fun start(at: Double)
}

@JsFun("() => typeof globalThis.AudioContext === 'function' || typeof globalThis.webkitAudioContext === 'function'")
private external fun hasBrowserAudioContextConstructor(): Boolean

@JsFun("() => { try { const C = globalThis.AudioContext || globalThis.webkitAudioContext; return new C(); } catch (_) { return null; } }")
private external fun openContext(): BrowserAudioContext?

@JsFun("ctx => { try { return ctx.resume().then(() => ctx.state === 'running', () => false); } catch (_) { return Promise.resolve(false); } }")
private external fun resumeContext(ctx: BrowserAudioContext): Promise<JsBoolean>

@JsFun("ctx => { try { if (ctx.state !== 'closed') ctx.close().catch(() => {}); } catch (_) {} }")
private external fun closeContext(ctx: BrowserAudioContext)

/** Whether this browser exposes a Web Audio output context constructor. */
public fun browserPcmOutputSupported(): Boolean = hasBrowserAudioContextConstructor()

public actual class PcmSpeaker actual constructor(private val sampleRate: Int) : AutoCloseable {
    private val context: BrowserAudioContext
    private var initialResume: Promise<JsBoolean>?
    private val writeLock = Mutex()
    private var closed = false
    private var nextTime = 0.0

    init {
        require(sampleRate > 0) { "Sample rate must be positive" }
        context = openContext() ?: error("Browser audio output is unavailable")
        initialResume = if (context.state == "suspended") resumeContext(context) else null
    }

    public actual suspend fun write(samples: ShortArray) {
        checkOpen()
        if (samples.isEmpty()) return
        withOutput {
            val chunkSize = maxOf(1, sampleRate / 20)
            var offset = 0
            while (offset < samples.size) {
                val frames = minOf(chunkSize, samples.size - offset)
                val chunkSeconds = frames.toDouble() / sampleRate
                waitForLead(maxOf(0.0, MAX_SCHEDULED_LEAD_SECONDS - chunkSeconds))
                schedule(samples, offset, frames)
                offset += frames
            }
        }
    }

    public actual suspend fun drain() {
        checkOpen()
        withOutput { waitForLead(0.0) }
    }

    actual override fun close() {
        if (closed) return
        closed = true
        closeContext(context)
    }

    private suspend fun withOutput(block: suspend () -> Unit) {
        try {
            writeLock.withLock {
                checkOpen()
                ensureRunning()
                block()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            close()
            if (error is IllegalStateException) throw error
            throw IllegalStateException("Browser audio output failed", error)
        }
    }

    private fun checkOpen() {
        check(!closed) { "PCM output is closed" }
    }

    private suspend fun ensureRunning() {
        initialResume?.let { resume ->
            check(withTimeoutOrNull(RESUME_TIMEOUT_MILLIS) { resume.await().toBoolean() } == true) {
                "Browser audio output could not be started"
            }
            initialResume = null
        }
        check(!closed && context.state == "running") { "Browser audio output is not running" }
    }

    private suspend fun waitForLead(maximumLead: Double) {
        while (true) {
            checkOpen()
            check(context.state == "running") { "Browser audio output is not running" }
            val remaining = nextTime - context.currentTime - maximumLead
            if (remaining <= 0.0) return
            delay((remaining * 1000).toLong().coerceIn(1L, 50L))
        }
    }

    private fun schedule(samples: ShortArray, offset: Int, frames: Int) {
        val buffer = context.createBuffer(1, frames, sampleRate)
        val pcm = buffer.getChannelData(0)
        for (index in 0 until frames) {
            pcm[index] = samples[offset + index].toInt() / 32768f
        }
        val source = context.createBufferSource()
        source.buffer = buffer
        source.connect(context.destination)
        val start = maxOf(nextTime, context.currentTime)
        source.start(start)
        nextTime = start + frames.toDouble() / sampleRate
    }

    private companion object {
        const val RESUME_TIMEOUT_MILLIS = 2000L
        const val MAX_SCHEDULED_LEAD_SECONDS = 0.1
    }
}
