package com.kylecorry.trail_sense.test_utils

import android.Manifest
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.kylecorry.sol.units.Coordinate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds

/** Device changes used only by the dedicated emulator hike. Each scope restores the state it owns. */
class EmulatorHikeConditions {
    private val device = TestUtils.device
    private val context = TestUtils.context
    private val provider = LocationManager.GPS_PROVIDER

    suspend fun offline(block: suspend () -> Unit) {
        val airplane = shell("cmd connectivity airplane-mode") == "enabled"
        val wifi = shell("cmd wifi status").lineSequence().first() == "Wifi is enabled"
        try {
            if (!airplane) shell("cmd connectivity airplane-mode enable")
            shell("svc wifi disable")
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.adoptShellPermissionIdentity(Manifest.permission.ACCESS_NETWORK_STATE)
            try {
                val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
                withTimeout(15.seconds) {
                    while (connectivity.activeNetwork != null) delay(200)
                }
            } finally {
                automation.dropShellPermissionIdentity()
            }
            block()
        } finally {
            try {
                if (!airplane) shell("cmd connectivity airplane-mode disable")
            } finally {
                shell("svc wifi ${if (wifi) "enable" else "disable"}")
            }
        }
    }

    @Suppress("DEPRECATION")
    suspend fun withGps(position: AtomicReference<Coordinate?>, block: suspend () -> Unit) {
        val manager = requireNotNull(context.getSystemService(LocationManager::class.java))
        val packageName = context.packageName
        val operation = shell("cmd appops get $packageName MOCK_LOCATION")
        val previousMode = Regex("(?im)^(?:MOCK_LOCATION|android:mock_location): (\\w+)").find(operation)
            ?.groupValues?.get(1) ?: "default"
        val locationEnabled = shell("cmd location is-location-enabled") == "true"
        try {
            shell("cmd appops set $packageName MOCK_LOCATION allow")
            if (!locationEnabled) shell("cmd location set-location-enabled true")
            manager.addTestProvider(provider, false, true, false, false, true, true, true, Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
            try {
                manager.setTestProviderEnabled(provider, true)
                coroutineScope {
                    val feed = launch(Dispatchers.IO) {
                        while (isActive) {
                            position.get()?.let {
                                manager.setTestProviderLocation(provider, Location(provider).apply {
                                    latitude = it.latitude
                                    longitude = it.longitude
                                    accuracy = 3f
                                    altitude = 420.0
                                    verticalAccuracyMeters = 4f
                                    time = System.currentTimeMillis()
                                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                                })
                            }
                            delay(1000)
                        }
                    }
                    try {
                        block()
                    } finally {
                        feed.cancelAndJoin()
                    }
                }
            } finally {
                manager.removeTestProvider(provider)
            }
        } finally {
            try {
                if (!locationEnabled) shell("cmd location set-location-enabled false")
            } finally {
                shell("cmd appops set $packageName MOCK_LOCATION $previousMode")
            }
        }
    }

    suspend fun withScreenOff(block: suspend () -> Unit) {
        check(device.isScreenOn) { "The hike must start with an unlocked emulator" }
        try {
            device.sleep()
            check(!device.isScreenOn) { "The emulator did not turn its screen off" }
            block()
        } finally {
            device.wakeUp()
            shell("wm dismiss-keyguard")
        }
    }

    private fun shell(command: String) = device.executeShellCommand(command).trim()
}
