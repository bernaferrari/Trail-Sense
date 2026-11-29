package com.kylecorry.trail_sense.ios

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.views.TrailSenseTheme
import kotlinx.coroutines.CancellationException

@Composable
internal fun AppStringStartup(
    load: suspend () -> AppStrings,
    content: @Composable (AppStrings) -> Unit
) {
    var strings by remember { mutableStateOf<AppStrings?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        failed = false
        try {
            strings = load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            println("Trail Sense startup resources could not be loaded")
            failed = true
        }
    }

    val loaded = strings
    if (loaded != null) {
        content(loaded)
    } else {
        TrailSenseTheme {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (failed) {
                    Button(onClick = { attempt++ }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Retry loading Trail Sense")
                    }
                } else {
                    Text("Loading Trail Sense")
                }
            }
        }
    }
}
