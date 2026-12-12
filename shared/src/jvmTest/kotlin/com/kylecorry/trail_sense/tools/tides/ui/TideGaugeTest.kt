package com.kylecorry.trail_sense.tools.tides.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kylecorry.trail_sense.shared.canvas.prepareTestGraphics
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TideGaugeTest {
    @BeforeTest
    fun setUpGraphics() = prepareTestGraphics()

    @Test
    fun waterMeetsBothSidesOfTheRimAtEveryWavePhase() {
        for (phase in listOf(-0.75f, 0f, 0.25f, 0.5f)) {
            val pixels = render(0.75f, phase)
            assertEquals(Color.Gray, pixels[2, 80])
            assertEquals(Color.Green, pixels[157, 80])
            for (x in 7..152) assertEquals(Color.Blue, pixels[x, 80])
            assertEquals(Color.White, pixels[80, 20])
            assertEquals(0f, pixels[8, 8].alpha)
        }
    }

    @Test
    fun fullAndEmptyLevelsReachTheExtremes() {
        assertEquals(Color.Blue, render(1f)[80, 7])
        assertEquals(Color.White, render(0f)[80, 152])
        assertEquals(Color.White, render(null)[80, 152])
    }

    @Test
    fun progressAndLevelAreIndependent() {
        val pixels = render(0.5f)
        assertEquals(Color.White, pixels[80, 55])
        assertEquals(Color.Blue, pixels[80, 105])
        assertEquals(Color.Green, pixels[157, 80])
        assertEquals(Color.Gray, pixels[2, 80])
    }

    private fun render(level: Float?, phase: Float = 0f) = ImageBitmap(160, 160).apply {
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(this), Size(160f, 160f)) {
            drawTideGauge(level, 0.5f, phase, -90f, Color.White, Color.Blue, Color.Gray, Color.Green)
        }
    }.toPixelMap()
}
