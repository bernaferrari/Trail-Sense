@file:Suppress("FunctionNaming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.tools.convert.ui

import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.text.appString

import com.kylecorry.trail_sense.shared.views.compose.TrailSenseOptionGrid
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseChoice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSize
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseInstrumentScaffold
import com.kylecorry.trail_sense.shared.views.compose.trailSenseImePadding

/** Distance, in [ConvertScreen]'s category order. */
private const val DEFAULT_CATEGORY = 1

@Composable
fun ConvertScreen(
    modifier: Modifier = Modifier
) {
    val pages = remember {
        listOf(
            CoordinateConverterPage(),
            DistanceConverterPage(),
            TemperatureConverterPage(),
            VolumeConverterPage(),
            WeightConverterPage(),
            TimeConverterPage()
        )
    }
    val names = listOf(
        appString(Res.string.coordinates_tab),
        appString(Res.string.distance),
        appString(Res.string.temperature),
        appString(Res.string.volume),
        appString(Res.string.weight),
        appString(Res.string.time)
    )
    ConverterTabs(
        pages = pages,
        names = names,
        modifier = modifier
    )
}

/** Keep all conversion categories in reach above the active inputs. */
@Composable
fun ConverterTabs(
    pages: List<ConverterPage>,
    names: List<String>,
    modifier: Modifier = Modifier
) {
    // One question: what is this amount in the other unit?
    // Opens on Distance, the everyday conversion.
    var selectedIndex by rememberSaveable { mutableIntStateOf(DEFAULT_CATEGORY) }
    val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    // Each converter keeps what you typed and the units you chose while you look at another one.
    val saved = rememberSaveableStateHolder()

    TrailSenseInstrumentScaffold(
        title = appString(Res.string.convert),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Only the part of an open keyboard that covers this page (the bar below already takes the
                // rest); nothing while it is closed. Scrolls, so the card is never cropped.
                .trailSenseImePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = TrailSenseSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.md)
        ) {
            TrailSenseOptionGrid(
                options = names.mapIndexed { index, name -> TrailSenseChoice(index, name) },
                modifier = Modifier.widthIn(max = TrailSenseSize.maximumContentWidth)
                    .padding(horizontal = TrailSenseSpacing.lg),
                selected = selectedIndex,
                onSelect = { selectedIndex = it }
            )
            AnimatedContent(
                targetState = selectedIndex,
                transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
                label = "converter",
                modifier = Modifier
                    .widthIn(max = TrailSenseSize.maximumContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = TrailSenseSpacing.lg)
            ) { index ->
                saved.SaveableStateProvider(index) {
                    pages[index].Content()
                }
            }
        }
    }
}
