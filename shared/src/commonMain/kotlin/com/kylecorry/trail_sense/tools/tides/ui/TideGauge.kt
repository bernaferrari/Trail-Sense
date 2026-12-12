package com.kylecorry.trail_sense.tools.tides.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.tides_falling
import com.kylecorry.trail_sense.shared.generated.resources.tides_rising
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.rememberSystemAnimationsEnabled
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun TideGauge(
    fraction: Float?,
    turnRemaining: Float?,
    isRising: Boolean?,
    waiting: Boolean,
    label: String?,
    value: String?
) {
    val scheme = MaterialTheme.colorScheme
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val diameter = (height * 0.29f).coerceIn(184.dp, 264.dp)
    val direction = isRising?.let { appString(if (it) Res.string.tides_rising else Res.string.tides_falling) }
    Box(
        modifier = Modifier.widthIn(max = diameter).fillMaxWidth().aspectRatio(1f)
            .testTag("tide_gauge")
            .semantics { if (direction != null) contentDescription = direction },
        contentAlignment = Alignment.Center
    ) {
        TideFace(fraction, turnRemaining, isRising, waiting)
        if (value != null) {
            Column(Modifier.fillMaxWidth(0.76f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (label != null) {
                    Text(
                        label, style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        maxLines = 2, autoSize = TextAutoSize.StepBased(12.sp, 14.sp)
                    )
                }
                val display = MaterialTheme.typography.displayMedium
                Text(
                    value, style = display.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold, color = scheme.onSurface,
                    maxLines = 1, textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(18.sp, display.fontSize)
                )
            }
        }
    }
}

@Composable
private fun tideDrift(waiting: Boolean, isRising: Boolean?, fraction: Float?): State<Float>? {
    val moving = waiting || (isRising != null && fraction != null && fraction > 0f && fraction < 1f)
    if (!moving || !rememberSystemAnimationsEnabled()) return null
    return rememberInfiniteTransition(label = "tide").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (waiting) 1500 else 8000, easing = LinearEasing)),
        label = "tideDrift"
    )
}

@Composable
private fun TideFace(fraction: Float?, turnRemaining: Float?, isRising: Boolean?, waiting: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val level by animateFloatAsState(fraction ?: 0f, tween(450), label = "tideLevel")
    val remaining by animateFloatAsState(turnRemaining ?: 0f, tween(350), label = "tideTurn")
    val drift = tideDrift(waiting, isRising, fraction)
    Canvas(Modifier.fillMaxSize().then(if (waiting) Modifier.testTag("loading") else Modifier)) {
        // Read animation state here so only the drawing invalidates on each frame.
        val phase = drift?.value ?: 0f
        drawTideGauge(
            level = if (waiting || fraction == null) null else level,
            remaining = if (waiting) 0.25f else if (turnRemaining == null) 0f else remaining,
            phase = if (isRising == true) -phase else phase,
            startAngle = if (waiting) 360f * phase - 90f else -90f,
            face = scheme.surfaceContainerLow,
            water = scheme.primaryContainer,
            track = scheme.outlineVariant,
            accent = scheme.primary
        )
    }
}

/** Height represents today's range. The independent outer arc shows time remaining until the next turn. */
internal fun DrawScope.drawTideGauge(
    level: Float?,
    remaining: Float,
    phase: Float,
    startAngle: Float,
    face: Color,
    water: Color,
    track: Color,
    accent: Color
) {
    val diameter = size.minDimension
    if (diameter <= 0f) return
    val stroke = minOf(6.dp.toPx(), diameter / 24f)
    // The water and the rim share a boundary, with the stroke covering the clip's antialiased edge.
    val bounds = Rect(center, (diameter - stroke) / 2f)
    drawCircle(face, bounds.width / 2f)
    if (level != null && level > 0f) {
        if (level >= 1f) {
            drawCircle(water, bounds.width / 2f)
        } else {
            clipPath(Path().apply { addOval(bounds) }) {
                val y = bounds.bottom - bounds.height * level
                val amplitude = minOf(4.dp.toPx(), y - bounds.top, bounds.bottom - y)
                fun wave(offset: Float, lift: Float) = Path().apply {
                    moveTo(bounds.left, bounds.bottom)
                    for (i in 0..64) {
                        val t = i / 64f
                        val dy = sin((t + offset) * 2 * PI).toFloat() * amplitude
                        lineTo(bounds.left + bounds.width * t, y + dy - lift)
                    }
                    lineTo(bounds.right, bounds.bottom)
                    close()
                }
                drawPath(wave(phase + 0.3f, amplitude), accent.copy(alpha = 0.14f))
                drawPath(wave(phase, 0f), water)
            }
        }
    }
    drawCircle(track, bounds.width / 2f, style = Stroke(stroke))
    if (remaining > 0f) {
        drawArc(
            accent, startAngle, 360f * remaining.coerceAtMost(1f), false,
            topLeft = bounds.topLeft, size = bounds.size,
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}
