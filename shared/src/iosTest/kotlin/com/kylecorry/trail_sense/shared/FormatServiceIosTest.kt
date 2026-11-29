package com.kylecorry.trail_sense.shared

import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.shared.device.DeviceProfile
import com.kylecorry.trail_sense.shared.text.IosPlatformFormats
import com.kylecorry.trail_sense.shared.text.loadIosAppStrings
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/** FormatService on iOS, reading the app's strings from Compose resources (the simulator runs in English). */
class FormatServiceIosTest {

    private val device = object : DeviceProfile {
        override val hasCompass = true
        override val hasGyroscope = true
        override val hasBarometer = true
        override val hasHygrometer = false
        override val hasDynamicColors = false
        override val isMetricPreferred = true
        override val uses24HourClock = true
    }

    private suspend fun format(): FormatService {
        return FormatService(
            loadIosAppStrings(),
            IosPlatformFormats(),
            UserPreferences(Preferences(MapSettings()) { {} }, device)
        )
    }

    @Test
    fun readsStringsAndFillsPlaceholders() = runTest {
        val formatter = format()
        assertEquals("5 m", formatter.formatDistance(Distance.meters(5f)))
        assertEquals("Clear", formatter.formatWeather(com.kylecorry.sol.science.meteorology.WeatherCondition.Clear))
    }

    @Test
    fun readsPlurals() = runTest {
        val formatter = format()
        assertEquals("1 day", formatter.formatDays(1))
        assertEquals("3 days", formatter.formatDays(3))
    }

    @Test
    fun formatsDatesAndSizesNatively() = runTest {
        val formatter = format()
        val date = formatter.formatDate(Clock.System.now())
        assertTrue(date.isNotBlank())
        assertTrue(formatter.formatFileSize(2_000_000).contains("MB"))
    }
}
