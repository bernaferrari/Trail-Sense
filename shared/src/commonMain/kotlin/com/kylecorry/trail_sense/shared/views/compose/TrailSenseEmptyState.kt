@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Center the action when it fits. A short window scrolls, and lists own their own scroll. */
@Composable
fun TrailSenseEmptyState(
    icon: ImageVector,
    title: String,
    description: String? = null,
    action: (@Composable ColumnScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null,
    actionModifier: Modifier = Modifier,
    tone: TrailSenseTone = TrailSenseTone.Primary,
    /** Ignored: the calm empty state has no satellites. Kept so callers compile; remove when passing it. */
    @Suppress("UNUSED_PARAMETER") accents: List<ImageVector> = emptyList(),
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    /**
     * The boiler principle for empty screens: a living object in place of the static icon (a page being written,
     * a map unfolding). Drawn in a 160 dp box; [icon] still names the screen for accessibility tooling.
     */
    illustration: (@Composable () -> Unit)? = null,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val colors = trailSenseToneColors(tone)
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scroll = if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(
            modifier = scroll.padding(
                horizontal = TrailSenseSpacing.lg,
                vertical = if (compact) TrailSenseSpacing.md else TrailSenseSpacing.xl
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (illustration != null) {
                Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) { illustration() }
            } else {
                Surface(
                    modifier = Modifier.size(if (compact) 60.dp else 96.dp),
                    shape = if (compact) MaterialTheme.shapes.large else MaterialTheme.shapes.extraLarge,
                    color = if (compact) scheme.surfaceContainer else colors.container,
                    contentColor = if (compact) scheme.onSurfaceVariant else colors.content
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 28.dp else 40.dp))
                    }
                }
            }
            Spacer(Modifier.height(if (compact) TrailSenseSpacing.md else TrailSenseSpacing.lg))
            Column(
                Modifier.widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (description != null) {
                    Text(
                        description,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(TrailSenseSpacing.xl))
                // A standard Material button: its own padding and type, 56 dp tall, so the label never clips.
                Button(
                    onClick = onAction,
                    shapes = ButtonDefaults.shapes(),
                    modifier = actionModifier.heightIn(min = 56.dp)
                ) {
                    if (actionIcon != null) {
                        Icon(actionIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(actionLabel, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(Modifier.height(TrailSenseSpacing.xs))
                TextButton(onClick = onSecondaryAction, shapes = ButtonDefaults.shapes()) {
                    Text(secondaryActionLabel, style = MaterialTheme.typography.titleSmall)
                }
            }
            if (action != null) {
                Spacer(Modifier.height(TrailSenseSpacing.xl))
                action()
            }
        }
    }
}
