@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.kylecorry.trail_sense.ios

import com.kylecorry.trail_sense.shared.subsystems.SleepAudioSession
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionMediaServicesWereResetNotification
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.darwin.NSObjectProtocol

/** AVAudioSession ownership scoped to deliberate Sleep Sounds playback. */
internal class IosSleepAudioSession : SleepAudioSession {
    private var generation = 0L
    private var active = false
    private var observers = emptyList<NSObjectProtocol>()
    private var previousCategory: String? = null
    private var previousMode: String? = null
    private var previousOptions: ULong? = null

    override fun activate(onInterrupted: () -> Unit): Boolean {
        if (active) return true
        val session = AVAudioSession.sharedInstance()
        previousCategory = session.category
        previousMode = session.mode
        previousOptions = session.categoryOptions
        var activated = false
        if (session.setCategory(AVAudioSessionCategoryPlayback, null)) {
            activated = session.setActive(true, withOptions = 0uL, error = null)
        }

        if (activated) {
            generation++
            val currentGeneration = generation
            active = true
            val interruptIfCurrent = {
                if (active && generation == currentGeneration) onInterrupted()
            }
            val center = NSNotificationCenter.defaultCenter
            observers = listOfNotNull(
                center.addObserverForName(
                    AVAudioSessionInterruptionNotification,
                    `object` = null,
                    queue = NSOperationQueue.mainQueue
                ) { notification ->
                    val type = (notification?.userInfo?.get(AVAudioSessionInterruptionTypeKey) as? NSNumber)?.unsignedIntegerValue
                    if (type == AVAudioSessionInterruptionTypeBegan) interruptIfCurrent()
                },
                center.addObserverForName(
                    AVAudioSessionMediaServicesWereResetNotification,
                    `object` = null,
                    queue = NSOperationQueue.mainQueue
                ) { interruptIfCurrent() },
                center.addObserverForName(
                    AVAudioSessionRouteChangeNotification,
                    `object` = null,
                    queue = NSOperationQueue.mainQueue
                ) { notification ->
                    val reason = (notification?.userInfo?.get(AVAudioSessionRouteChangeReasonKey) as? NSNumber)?.unsignedIntegerValue
                    if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) interruptIfCurrent()
                }
            )
        } else {
            restorePreviousSession(session)
        }
        return activated
    }

    override fun deactivate() {
        if (!active) return
        generation++
        active = false
        val center = NSNotificationCenter.defaultCenter
        observers.forEach(center::removeObserver)
        observers = emptyList()
        val session = AVAudioSession.sharedInstance()
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
        restorePreviousSession(session)
    }

    private fun restorePreviousSession(session: AVAudioSession) {
        val category = previousCategory
        val mode = previousMode
        val options = previousOptions
        if (session.category == AVAudioSessionCategoryPlayback) {
            if (category != null && mode != null && options != null) {
                session.setCategory(category, mode, options, null)
            } else if (category != null) {
                session.setCategory(category, null)
            }
        }
        previousCategory = null
        previousMode = null
        previousOptions = null
    }
}
