package com.kylecorry.trail_sense.tools.waterpurification.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kylecorry.trail_sense.shared.canvas.prepareTestGraphics
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoilGaugeTest {
    private val face = Color(0xFFFF0000)
    private val water = Color.Blue.copy(alpha = 0.18f)
    private val filled = water.compositeOver(face)
    private val accent = Color(0xFF00FF00)
    private val track = Color(0xFFFFFF00)

    @BeforeTest
    fun setUpGraphics() {
        prepareTestGraphics()
    }

    @Test
    fun fullGaugeFillsWaterToTheRim() {
        val image = render(1f)

        assertColor(filled, image.at(10, 80))
        assertColor(filled, image.at(80, 10))
        assertColor(accent, image.at(0, 80))
        assertColor(accent, image.at(159, 80))
        assertEquals(0f, image.at(2, 2).alpha)
    }

    @Test
    fun halfGaugeHasFaceAboveAndWaterBelowTheMiddle() {
        val image = render(0.5f)

        assertColor(face, image.at(20, 60))
        assertColor(filled, image.at(20, 100))
    }

    @Test
    fun partialGaugeKeepsSubmergedRimsOpaque() {
        val image = render(0.6f)

        assertColor(track, image.at(0, 80))
        assertColor(accent, image.at(159, 80))
        assertColor(filled, image.at(4, 80))
    }

    @Test
    fun lowGaugeOnlyHasWaterAtTheBottom() {
        val image = render(0.1f)

        assertColor(filled, image.at(80, 145))
        assertColor(face, image.at(80, 130))
    }

    @Test
    fun emptyGaugeLeavesTheFaceVisible() {
        val image = render(0f)

        assertColor(face, image.at(80, 150))
    }

    private fun render(fraction: Float?): ImageBitmap {
        val image = ImageBitmap(160, 160)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            Canvas(image),
            Size(160f, 160f)
        ) {
            drawBoilGauge(fraction, face, water, accent, track)
        }
        return image
    }

    private fun ImageBitmap.at(x: Int, y: Int): Color = toPixelMap()[x, y]

    private fun assertColor(expected: Color, actual: Color) {
        assertTrue(
            abs(expected.red - actual.red) < 0.03f &&
                abs(expected.green - actual.green) < 0.03f &&
                abs(expected.blue - actual.blue) < 0.03f &&
                abs(expected.alpha - actual.alpha) < 0.03f,
            "expected $expected but was $actual"
        )
    }
}
