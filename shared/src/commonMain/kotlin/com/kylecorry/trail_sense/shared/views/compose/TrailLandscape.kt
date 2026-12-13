package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * A landscape in the theme's colors: a low sun, three ridges fading into the distance and a trail winding up the
 * nearest one. Recolors with the palette, so it always belongs.
 */
@Composable
internal fun TrailLandscape(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val sky = scheme.primaryContainer
    val sun = scheme.tertiaryContainer
    val glow = scheme.surfaceBright
    val far = scheme.secondary.copy(alpha = 0.35f)
    val mid = scheme.secondary.copy(alpha = 0.6f)
    val near = scheme.primary
    val trail = scheme.onPrimary.copy(alpha = 0.85f)
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(32.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(sky, sky.copy(alpha = 0.55f))))
        drawCircle(glow.copy(alpha = 0.45f), radius = h * 0.2f, center = Offset(w * 0.74f, h * 0.34f))
        drawCircle(sun, radius = h * 0.13f, center = Offset(w * 0.74f, h * 0.34f))
        fun ridge(color: Color, points: List<Pair<Float, Float>>) {
            val path = Path().apply {
                moveTo(0f, h)
                points.forEach { (x, y) -> lineTo(w * x, h * y) }
                lineTo(w, h)
                close()
            }
            drawPath(path, color)
        }
        ridge(far, listOf(0f to 0.55f, 0.18f to 0.38f, 0.34f to 0.5f, 0.52f to 0.3f, 0.7f to 0.48f, 0.86f to 0.36f, 1f to 0.46f))
        ridge(mid, listOf(0f to 0.7f, 0.22f to 0.52f, 0.4f to 0.66f, 0.6f to 0.5f, 0.8f to 0.64f, 1f to 0.56f))
        ridge(near, listOf(0f to 0.86f, 0.3f to 0.68f, 0.55f to 0.8f, 0.78f to 0.7f, 1f to 0.82f))
        val path = Path().apply {
            moveTo(w * 0.18f, h)
            cubicTo(w * 0.32f, h * 0.94f, w * 0.2f, h * 0.86f, w * 0.34f, h * 0.8f)
            cubicTo(w * 0.42f, h * 0.76f, w * 0.38f, h * 0.72f, w * 0.3f, h * 0.69f)
        }
        drawPath(
            path,
            trail,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx())))
        )
    }
}
