package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A grouped row with an optional icon, a label and supporting text. One-line rows are at
 * least 56 dp tall. Rows with a summary start at 72 dp and grow with [subtitleMaxLines].
 * Pass a [trailing] control or a [trailingText] value. Values wrap below the label when needed.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TrailSenseListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: Painter? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconRotation: Float = 0f,
    trailing: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    position: TrailSenseGroupPosition? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    // Off by default: in a LazyColumn this would re-fire every time a row scrolls
    // back into view, which reads as jank. Opt in for short, static lists only.
    animateEntrance: Boolean = false,
    subtitleMaxLines: Int = 2
) {
    var visible by remember { mutableStateOf(!animateEntrance) }

    LaunchedEffect(Unit) {
        if (animateEntrance) {
            delay(40)
            visible = true
        }
    }

    val entranceAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = TrailSenseAnimation.fastFade,
        label = "listItemEntrance"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1f,
        animationSpec = TrailSenseAnimation.quickSpring,
        label = "listItemPress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entranceAlpha
                scaleX = scale
                scaleY = scale
            },
        color = if (position != null) containerColor else Color.Transparent,
        shape = position?.let(::trailSenseGroupShape) ?: MaterialTheme.shapes.extraSmall
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (subtitle != null) 72.dp else 56.dp)
                .then(
                    if (onClick != null) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onClick,
                            onLongClick = onLongClick
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(
                    horizontal = TrailSenseSpacing.lg,
                    vertical = if (subtitle == null) TrailSenseSpacing.sm else TrailSenseSpacing.md
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                TrailSenseRowWell(tint = iconTint) {
                    Icon(icon, null, Modifier.size(22.dp).rotate(iconRotation))
                }
                Spacer(Modifier.width(TrailSenseSpacing.md))
            }

            ListItemText(
                title, subtitle, subtitleMaxLines, trailingText,
                interactive = onClick != null,
                modifier = Modifier.weight(1f)
            )
            if (trailingText == null && trailing != null) {
                Spacer(Modifier.width(TrailSenseSpacing.md))
                trailing()
            }
        }
    }
}

@Composable
private fun ListItemText(
    title: String,
    subtitle: String?,
    subtitleMaxLines: Int,
    trailingText: String?,
    interactive: Boolean,
    modifier: Modifier
) {
    // A long value belongs on its own line before it crowds out the row title.
    if (trailingText != null && subtitle == null) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)
        ) {
            Text(
                title,
                modifier = Modifier.padding(end = TrailSenseSpacing.md),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                trailingText,
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                color = if (interactive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingText != null) {
                Text(
                    trailingText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
