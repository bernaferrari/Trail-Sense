package com.kylecorry.trail_sense.main

import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class BacktrackActions(
    private val service: ToolService,
    private val requestLocation: suspend () -> Boolean,
    private val locate: suspend () -> LocationReading?,
    private val store: suspend (LocationReading) -> Long
) {
    private var generation = 0L
    private val controls = Mutex()
    private val marking = Mutex()

    suspend fun start(): Boolean {
        val ticket = ++generation
        if (!service.isSupported || !requestLocation()) return false
        return controls.withLock {
            if (ticket != generation) return@withLock false
            if (!service.isRunning()) service.enable()
            service.isRunning()
        }
    }

    suspend fun stop() {
        ++generation
        controls.withLock {
            if (service.isEnabled() || service.isRunning()) service.disable()
        }
    }

    suspend fun mark(): Long? {
        if (!marking.tryLock()) return null
        try {
            return locate()?.let { store(it) }
        } finally {
            marking.unlock()
        }
    }
}
