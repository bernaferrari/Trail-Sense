package com.kylecorry.trail_sense.tools.waterpurification

import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.tools.infrastructure.sharedTools
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource

class WaterAlarmCapabilityTest {
    private val strings = object : AppStrings {
        override val language = "en"
        override fun get(resource: StringResource, vararg args: Any?) = "string"
        override fun plural(resource: PluralStringResource, quantity: Int, vararg args: Any?) = "plural"
        override fun array(resource: StringArrayResource) = emptyList<String>()
        override fun system(string: SystemString) = "system"
    }

    @Test
    fun waterSettingsRouteExistsWhenAlarmModeIsSupported() {
        val tool = sharedTools(strings, hasWaterAlarm = true).first { it.id == ToolIds.WATER_BOIL_TIMER }
        assertEquals(Route.WaterBoilSettings, tool.settingsRoute)
    }

    @Test
    fun waterSettingsRouteIsHiddenWhenAlarmModeIsUnsupported() {
        val tool = sharedTools(strings, hasWaterAlarm = false).first { it.id == ToolIds.WATER_BOIL_TIMER }
        assertNull(tool.settingsRoute)
    }
}
