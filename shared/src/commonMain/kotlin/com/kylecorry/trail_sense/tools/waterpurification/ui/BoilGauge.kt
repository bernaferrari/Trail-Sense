package com.kylecorry.trail_sense.tools.waterpurification.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import kotlin.math.min
import kotlin.math.sqrt

private fun DrawScope.drawBoilWater(fraction: Float, water: Color, bounds: Rect) {
    val diameter = bounds.width
    val left = bounds.left
    val right = bounds.right
    val top = bounds.top
    val bottom = bounds.bottom

    when (fraction) {
        1f -> drawCircle(water, diameter / 2f, bounds.center)
        0f -> Unit
        else -> {
            val waterline = top + diameter * (1f - fraction)
            val amplitude = minOf(4.dp.toPx(), waterline - top, bottom - waterline)
            val surface = Path().apply {
                moveTo(left, waterline)
                cubicTo(
                    left + diameter * 0.20f, waterline - amplitude,
                    left + diameter * 0.34f, waterline - amplitude,
                    left + diameter * 0.50f, waterline
                )
                cubicTo(
                    left + diameter * 0.67f, waterline + amplitude,
                    left + diameter * 0.82f, waterline + amplitude,
                    right, waterline
                )
                lineTo(right, bottom)
                lineTo(left, bottom)
                close()
            }
            drawPath(surface, water)
        }
    }
}

private fun DrawScope.drawBoilRim(fraction: Float?, accent: Color, track: Color, bounds: Rect) {
    val rimWidth = 2.5.dp.toPx()
    val rimRadius = bounds.width / 2f - rimWidth / 2f - 1.dp.toPx()
    val rimCenter = bounds.center
    val rimStyle = Stroke(width = rimWidth)
    drawCircle(track, rimRadius, rimCenter, style = rimStyle)
    if (fraction != null && fraction > 0f) {
        val arcBounds = Rect(rimCenter, rimRadius)
        if (fraction >= 1f) {
            drawCircle(accent, rimRadius, rimCenter, style = rimStyle)
        } else {
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(arcBounds.left, arcBounds.top),
                size = Size(arcBounds.width, arcBounds.height),
                style = rimStyle
            )
        }
    }
}

private fun DrawScope.drawBoilGraduations(accent: Color, bounds: Rect) {
    val radius = bounds.width / 2f
    val center = bounds.center
    val markLength = 9.dp.toPx()
    val markWidth = 1.5.dp.toPx()
    listOf(0.25f, 0.5f, 0.75f).forEach { level ->
        val y = bounds.top + bounds.width * level
        val dy = y - center.y
        if (dy < radius) {
            val chordX = center.x + sqrt(radius * radius - dy * dy)
            drawLine(
                color = accent,
                start = Offset(chordX - 3.dp.toPx(), y),
                end = Offset(chordX - 3.dp.toPx() - markLength, y),
                strokeWidth = markWidth
            )
        }
    }
}

/**
 * Draws one quiet circular boil gauge. The liquid fills to the dial edge, while the narrow arc is a separate
 * remaining-time rim just inside it. A null fraction is intentionally neutral for legacy timers.
 */
internal fun DrawScope.drawBoilGauge(
    fraction: Float?,
    face: Color,
    water: Color,
    accent: Color,
    track: Color
) {
    val diameter = min(size.width, size.height)
    val left = (size.width - diameter) / 2f
    val top = (size.height - diameter) / 2f
    val bounds = Rect(left, top, left + diameter, top + diameter)
    val clip = Path().apply { addOval(bounds) }

    drawCircle(face, diameter / 2f, bounds.center)
    clipPath(clip) {
        fraction?.coerceIn(0f, 1f)?.let { drawBoilWater(it, water, bounds) }
    }
    drawBoilRim(fraction?.coerceIn(0f, 1f), accent, track, bounds)
    if (diameter >= 120.dp.toPx()) {
        drawBoilGraduations(accent, bounds)
    }
}

@Composable
internal fun BoilGauge(
    timeText: String,
    fraction: Float?,
    label: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    BoxWithConstraints(
        modifier = modifier
            .padding(vertical = TrailSenseSpacing.sm)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val preferredDiameter = (windowHeight * 0.32f).coerceIn(176.dp, 288.dp)
        val diameter = if (maxWidth < preferredDiameter) maxWidth else preferredDiameter
        Box(
            modifier = Modifier
                .size(diameter)
                .aspectRatio(1f)
                .testTag("water_boil_dial"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawBoilGauge(
                    fraction = fraction,
                    face = scheme.surfaceContainerLow,
                    water = scheme.primaryContainer,
                    accent = scheme.primary,
                    track = scheme.outlineVariant
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(0.76f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                val display = MaterialTheme.typography.displayLarge
                Text(
                    text = timeText,
                    style = display.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = display.fontSize)
                )
            }
        }
    }
}
