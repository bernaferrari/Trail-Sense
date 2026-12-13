package com.kylecorry.trail_sense.tools.qr

import androidx.test.core.app.takeScreenshot
import com.kylecorry.andromeda.qr.CodeDecoder
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.isTrue
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import org.junit.Test

class QRShareTest : ToolTestBase(0L) {

    @Test
    fun displayedCodeCanBeReadBack() {
        for (message in listOf("Camp", "Trail junction 41.49, -71.48 ".repeat(10))) {
            scenario.onActivity { appNavigator.navigate(Route.ViewQr("Trail", message)) }
            isTrue(10000) {
                val screen = takeScreenshot()
                try {
                    val pixels = IntArray(screen.width * screen.height)
                    screen.getPixels(pixels, 0, screen.width, 0, 0, screen.width, screen.height)
                    CodeDecoder.qr(pixels, screen.width, screen.height, highAccuracy = true) == message
                } finally {
                    screen.recycle()
                }
            }
        }
    }
}
