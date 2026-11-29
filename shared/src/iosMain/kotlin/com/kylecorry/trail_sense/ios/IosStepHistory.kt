@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.kylecorry.trail_sense.ios

import com.kylecorry.trail_sense.tools.pedometer.domain.HourlyStepHistory
import com.kylecorry.trail_sense.tools.pedometer.domain.RecentStepHistory
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreMotion.CMAuthorizationStatusAuthorized
import platform.CoreMotion.CMPedometer
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import kotlin.coroutines.resume

internal fun createIosStepHistory(): HourlyStepHistory? {
    if (!CMPedometer.isStepCountingAvailable()) return null
    val pedometer = CMPedometer()
    return RecentStepHistory(::canReadIosSteps) { start, end ->
        suspendCancellableCoroutine { continuation ->
            pedometer.queryPedometerDataFromDate(
                NSDate.dateWithTimeIntervalSince1970(start.toEpochMilliseconds() / 1000.0),
                NSDate.dateWithTimeIntervalSince1970(end.toEpochMilliseconds() / 1000.0)
            ) { data, error ->
                if (continuation.isActive) continuation.resume(if (error == null) data?.numberOfSteps?.longLongValue else null)
            }
        }
    }
}

internal fun canReadIosSteps(): Boolean = CMPedometer.authorizationStatus() == CMAuthorizationStatusAuthorized
