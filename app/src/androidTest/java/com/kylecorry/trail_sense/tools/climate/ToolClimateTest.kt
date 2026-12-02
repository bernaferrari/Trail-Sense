package com.kylecorry.trail_sense.tools.climate

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.test_utils.views.field
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.click
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasText
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.input
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.scrollUntil
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.string
import com.kylecorry.trail_sense.settings.PreferenceKeys
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.test_utils.TestUtils
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import com.kylecorry.trail_sense.test_utils.views.id
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import org.junit.Assume.assumeFalse
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class ToolClimateTest : ToolTestBase(ToolIds.CLIMATE, Coordinate(42.0, -72.0)) {

    @Test
    fun verifyBasicFunctionality() {
        // The location lives behind one tappable line
        click(id("climate_location"))
        // The inputs are in a sheet, so they are found by their labels
        input(field(string(R.string.location)), "42, -72")
        input(field(string(R.string.elevation)), "1000")
        click(string(R.string.done), exact = true)

        // Pick a month next to this one (the year card opens centred on it); the hero answers for it
        val current = java.time.LocalDate.now().month
        val neighbor = if (current == java.time.Month.DECEMBER) current.minus(1) else current.plus(1)
        click(id("climate_month_${neighbor.value}"))
        hasText(neighbor.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault()))

        // The climate zone names the page
        hasText(string(R.string.climate_zone_subtitle, string(R.string.climate_continental)))
    }

    @Test
    fun labelsMonthlyPrecipitationInTheSelectedUnit() {
        // The debug test harness pins the location and can relaunch with another unit preference.
        assumeFalse(isStagingBuild)
        val month = LocalDate.now().month
        // Red/green channel values independently sampled from the 12 bundled precipitation images.
        // Each pixel stores mean daily mm × 30. The chart shows a normal (non-leap) month's total.
        val massachusetts = listOf(98, 93, 114, 105, 87, 92, 74, 93, 100, 112, 100, 118)
        val cairo = listOf(5, 5, 5, 0, 0, 0, 0, 0, 0, 1, 2, 2)
        fun monthlyMm(samples: List<Int>) = samples[month.value - 1] * month.length(false) / 30.0

        val inches = string(R.string.precise_inches_format, String.format(Locale.getDefault(), "%.1f", monthlyMm(massachusetts) / 25.4))
        assertPrecipitationAmount(inches)
        assertPrecipitationLegend(R.string.precise_inches_format)

        relaunchTool {
            PreferencesSubsystem.getInstance(TestUtils.context).preferences.putString(PreferenceKeys.distanceUnits, "meters")
        }
        fun millimeters(samples: List<Int>) =
            string(R.string.millimeters_format, String.format(Locale.getDefault(), "%.0f", monthlyMm(samples)))
        assertPrecipitationAmount(millimeters(massachusetts))

        click(id("climate_location"))
        input(field(string(R.string.location)), "30, 31")
        click(string(R.string.done), exact = true)
        assertPrecipitationAmount(millimeters(cairo))
        assertPrecipitationLegend(R.string.millimeters_format)
    }

    private fun assertPrecipitationAmount(amount: String) {
        val expected = listOf(R.string.climate_rain_amount, R.string.climate_rain_snow_amount, R.string.climate_snow_amount)
            .map { string(R.string.climate_amount_per_month, string(it, amount)) }
        hasText(id("climate_monthly_precipitation"), message = "Expected monthly total of $amount") { it in expected }
    }

    private fun assertPrecipitationLegend(format: Int) {
        val suffix = string(format, "").trim()
        // The next scrollable node can be the horizontally scrolling month chart.
        // Swipe the whole page to reach the legend below it.
        scrollUntil(viewLookup = id("climate_scroll"), amountPerScroll = 0.75f) {
            hasText(string(R.string.climate_chart_precipitation, suffix), exact = true)
        }
    }
}
