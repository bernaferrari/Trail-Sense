package com.kylecorry.trail_sense.tools.tides

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.click
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.clickOk
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasText
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.string
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import com.kylecorry.trail_sense.test_utils.views.id
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import org.junit.Assume.assumeFalse
import org.junit.Test

class ToolTideCoverageTest : ToolTestBase(ToolIds.TIDES, Coordinate(39.7392, -104.9903)) {

    @Test
    fun inlandLocationOffersAnotherTableInsteadOfATideReading() {
        assumeFalse(isStagingBuild)
        clickOk()
        hasText(string(R.string.tide_estimate_unavailable))
        click(string(R.string.choose_tide_table))
        hasText(id("tide_list_title"), string(R.string.tides))
    }
}
