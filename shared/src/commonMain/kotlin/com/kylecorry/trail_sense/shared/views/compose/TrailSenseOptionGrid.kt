package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Keep short, finite sets visible together. Long labels wrap and the row grows to match. */
@Composable
internal fun <T> TrailSenseOptionGrid(
    options: List<TrailSenseChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    maxColumns: Int = 3
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minWidth = 108.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = ((maxWidth + TrailSenseSpacing.xxs) / (minWidth + TrailSenseSpacing.xxs))
            .toInt().coerceIn(1, maxColumns)
        val rows = options.chunked(columns)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)) {
            rows.forEachIndexed { rowIndex, row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)
                ) {
                    row.forEachIndexed { column, option ->
                        val active = option.value == selected
                        val shape = trailSenseGridCellShape(column, row.size, rowIndex, rows.size)
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight().clip(shape)
                                .selectable(active, role = Role.RadioButton) { if (!active) onSelect(option.value) },
                            color = if (active) colors.primary else colors.surfaceContainer,
                            contentColor = if (active) colors.onPrimary else colors.onSurface
                        ) {
                            Box(
                                Modifier.heightIn(min = TrailSenseSize.minimumTouchTarget).padding(TrailSenseSpacing.sm),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(option.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}
