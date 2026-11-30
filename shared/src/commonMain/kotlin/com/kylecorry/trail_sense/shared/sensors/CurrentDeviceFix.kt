package com.kylecorry.trail_sense.shared.sensors

import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.sol.units.Reading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** For actions that promise to mark the device's actual position, not an override or a cached default. */
internal suspend fun currentDeviceFix(
    readings: Flow<Reading<LocationReading>>,
    now: () -> Instant = Clock.System::now
): LocationReading? = try {
    withTimeoutOrNull(30.seconds) {
        readings.firstOrNull { (reading, time) ->
            val accuracy = reading.horizontalAccuracyMeters
            accuracy != null && accuracy.isFinite() && accuracy >= 0f &&
                (now() - time) in (-2).seconds..30.seconds
        }?.value
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: IllegalStateException) {
    // The sensor flow closes with this error if location becomes unavailable.
    null
}
