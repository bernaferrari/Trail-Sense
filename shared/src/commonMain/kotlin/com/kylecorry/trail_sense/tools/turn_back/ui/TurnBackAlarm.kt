package com.kylecorry.trail_sense.tools.turn_back.ui

import kotlin.time.Instant

/** The turn back alarm and the permissions it needs, supplied by the platform shell. */
interface TurnBackAlarm {
    /** Schedules the turn back and return alerts, asking for any permissions they need. */
    suspend fun start(turnBackTime: Instant, returnTime: Instant): Boolean

    /** Cancels the scheduled alerts; false means the platform could not acknowledge removal. */
    suspend fun stop(): Boolean
}
