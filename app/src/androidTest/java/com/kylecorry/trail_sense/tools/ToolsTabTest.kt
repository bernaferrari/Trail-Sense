package com.kylecorry.trail_sense.tools

import androidx.test.uiautomator.By
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.click
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasText
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.input
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.isVisible
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.longClick
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.not
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.scrollToEnd
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.string
import com.kylecorry.trail_sense.test_utils.TestUtils.back
import com.kylecorry.trail_sense.test_utils.TestUtils.closeQuickActions
import com.kylecorry.trail_sense.test_utils.TestUtils.context
import com.kylecorry.trail_sense.test_utils.TestUtils.openQuickActions
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import com.kylecorry.trail_sense.test_utils.byResName
import com.kylecorry.trail_sense.test_utils.views.desc
import com.kylecorry.trail_sense.test_utils.views.quickAction
import com.kylecorry.trail_sense.test_utils.views.view
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCatalog
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tools
import org.junit.Test

class ToolsTabTest : ToolTestBase(0L) {

    private val searchBox = { view(By.clazz("android.widget.EditText")) }

    @Test
    fun verifyBasicFunctionality() {
        canPinTools()
        canBrowseCategories()
        canUseQuickActions()
        canUseBottomSheetQuickActions()
        canOpenToolUserGuide()
        canSearch()
        canOpenTool()
        canOpenSettings()
        canOpenToolSettings()
    }

    private fun canOpenSettings() {
        click(desc(string(R.string.settings)))
        hasText(string(R.string.units), exact = true)
        input(searchBox, "zzzzzz", closeKeyboardOnCompletion = true)
        hasText(string(R.string.no_results))
        input(searchBox, string(R.string.appearance).take(4), closeKeyboardOnCompletion = true)
        not { hasText(string(R.string.units), exact = true) }
        click(string(R.string.appearance), exact = true)
        hasText(string(R.string.theme_light), exact = true)
        back()
        click(desc(string(R.string.paths_clear_search)))
        hasText(string(R.string.units), exact = true)
        back()
    }

    private fun canBrowseCategories() {
        hasText(string(R.string.tool_category_signaling))
        hasText(string(R.string.flashlight_title))
    }

    private fun canPinTools() {
        hasText(string(R.string.pinned))

        // The defaults come from the preferences so the test follows the app's choice of starting pins.
        val pinned = UserPreferences(context).toolPinnedIds
            .filter { getAppService<ToolCatalog>().isToolAvailable(it) }
            .mapNotNull { Tools.getTool(context, it)?.name }
        pinned.forEach {
            longClick(it)
            click(string(R.string.unpin), exact = true)
        }

        not { hasText(string(R.string.pinned)) }

        // Pin Flashlight
        longClick(string(R.string.flashlight_title))
        click(string(R.string.pin), exact = true)

        hasText(string(R.string.pinned))
        val flashlight = string(R.string.flashlight_title)
        hasText(flashlight, exact = true)
        not { hasText(flashlight, exact = true, index = 1) }
        input(searchBox, flashlight.take(4))
        hasText(flashlight, exact = true)
        input(searchBox, "", closeKeyboardOnCompletion = true)

        // Unpin flashlight
        longClick(string(R.string.flashlight_title))
        click(string(R.string.unpin), exact = true)
    }

    private fun canUseQuickActions() {
        click(quickAction(ToolIds.QUICK_ACTION_WHISTLE))
    }

    private fun canUseBottomSheetQuickActions() {
        openQuickActions()
        click(quickAction(ToolIds.QUICK_ACTION_WHISTLE))
        closeQuickActions()
    }

    private fun canOpenToolUserGuide() {
        longClick(string(R.string.flashlight_title))
        click(string(R.string.tool_user_guide_title))
        click(desc(string(R.string.sky_in_this_guide)))
        click("SOS")
        hasText("SOS")
        back(false)
    }

    private fun canOpenToolSettings() {
        longClick(string(R.string.flashlight_title))
        click(string(R.string.settings))
        hasText(string(R.string.pref_flashlight_control_screen_with_volume_title))
        back()
        isVisible(desc(string(R.string.settings)))
    }

    private fun canSearch() {
        scrollToEnd()
        not { isVisible(searchBox) }
        click({ view(By.text(string(R.string.tools)).hasAncestor(byResName("bottom_navigation"))) })
        isVisible({ view(By.clazz("android.widget.EditText").focused(true)) })
        input(searchBox, "Sett")
        hasText(string(R.string.settings))
        input(searchBox, "", closeKeyboardOnCompletion = true)
        hasText(string(R.string.flashlight_title))
    }

    private fun canOpenTool() {
        val flashlight = string(R.string.flashlight_title)
        click(flashlight, exact = true)
        isVisible(desc(string(R.string.back)))
        hasText(flashlight, exact = true)
        click(desc(string(R.string.back)))
        isVisible(desc(string(R.string.settings)))
    }

}
