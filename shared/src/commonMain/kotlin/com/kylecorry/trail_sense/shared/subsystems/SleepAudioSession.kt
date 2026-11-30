package com.kylecorry.trail_sense.shared.subsystems

/** Deliberate background playback session for sleep sounds. */
internal interface SleepAudioSession {
    /** Activates playback output, invoking [onInterrupted] when the session must stop. */
    fun activate(onInterrupted: () -> Unit): Boolean
    fun deactivate()
}
