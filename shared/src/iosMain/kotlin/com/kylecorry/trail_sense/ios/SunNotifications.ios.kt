package com.kylecorry.trail_sense.ios

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.time.Instant

class IosReminder(val atMillis: Long, val title: String) {
    constructor(at: Instant, title: String) : this(at.toEpochMilliseconds(), title)
}

fun interface IosAlarmCompletion {
    fun complete(scheduled: Boolean)
}

interface IosReminderScheduler {
    fun replace(group: String, reminders: List<IosReminder>, useAlarm: Boolean, completion: IosAlarmCompletion)
}

internal suspend fun IosReminderScheduler.replace(
    group: String,
    reminders: List<IosReminder>,
    useAlarm: Boolean
): Boolean = suspendCancellableCoroutine { continuation ->
    replace(group, reminders, useAlarm) { scheduled ->
        if (continuation.isActive) continuation.resume(scheduled)
    }
}
