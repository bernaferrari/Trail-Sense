package com.kylecorry.trail_sense.tools.waterpurification.infrastructure

/** Runs the water boil countdown outside the screen (a foreground service on Android). */
interface WaterPurificationTimer {
    val supportsAlarmMode: Boolean
    suspend fun start(seconds: Long): Boolean
    suspend fun stop(): Boolean
}
