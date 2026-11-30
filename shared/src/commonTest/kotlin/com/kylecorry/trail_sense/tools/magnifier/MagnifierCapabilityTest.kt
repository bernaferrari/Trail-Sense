package com.kylecorry.trail_sense.tools.magnifier

import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.tools.magnifier.ui.validMagnifierZoomRange
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.tools.infrastructure.sharedTools
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource

class MagnifierCapabilityTest {
    private val strings = object : AppStrings {
        override val language = "en"
        override fun get(resource: StringResource, vararg args: Any?) = "string"
        override fun plural(resource: PluralStringResource, quantity: Int, vararg args: Any?) = "plural"
        override fun array(resource: StringArrayResource) = emptyList<String>()
        override fun system(string: SystemString) = "system"
    }

    @Test
    fun genericCameraWithoutARearCameraDoesNotShowMagnifier() {
        val tools = sharedTools(strings, hasCamera = true, hasRearCamera = false)

        assertFalse(tools.any { it.id == ToolIds.MAGNIFIER })
    }

    @Test
    fun rearCameraShowsMagnifierAtItsRoute() {
        val tool = sharedTools(strings, hasCamera = true, hasRearCamera = true)
            .first { it.id == ToolIds.MAGNIFIER }

        assertEquals(Route.Magnifier, tool.route)
    }

    @Test
    fun zoomRangeIsClampedAndDegenerateRangesAreHidden() {
        val clamped = validMagnifierZoomRange(1f..12f)
        assertEquals(1f, clamped?.start)
        assertEquals(8f, clamped?.endInclusive)
        val narrow = validMagnifierZoomRange(0.5f..2f)
        assertEquals(0.5f, narrow?.start)
        assertEquals(2f, narrow?.endInclusive)
        assertNull(validMagnifierZoomRange(2f..2f))
        assertNull(validMagnifierZoomRange(0f..4f))
        assertNull(validMagnifierZoomRange(1f..Float.POSITIVE_INFINITY))
    }
}
