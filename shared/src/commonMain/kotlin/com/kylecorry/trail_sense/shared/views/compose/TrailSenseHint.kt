package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.trail_sense.main.getAppService

/** Show the hint beside its control during the first visit, without covering the next destination. */
@Composable
internal fun TrailSenseHint(key: String, text: String) {
    val preferences = remember { getAppService<Preferences>() }
    val show = remember(key) { preferences.getBoolean(key) != true }
    if (!show) return

    LaunchedEffect(key) { preferences.putBoolean(key, true) }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = TrailSenseSpacing.md)
    )
}
