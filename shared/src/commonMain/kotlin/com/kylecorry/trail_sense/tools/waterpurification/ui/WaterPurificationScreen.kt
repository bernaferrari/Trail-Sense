@file:Suppress("FunctionNaming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.tools.waterpurification.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kylecorry.andromeda.core.sensors.Altimeter
import com.kylecorry.andromeda.core.sensors.read
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.luna.concurrency.onDefault
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.auto
import com.kylecorry.trail_sense.shared.generated.resources.back
import com.kylecorry.trail_sense.shared.generated.resources.done
import com.kylecorry.trail_sense.shared.generated.resources.duration
import com.kylecorry.trail_sense.shared.generated.resources.loading
import com.kylecorry.trail_sense.shared.generated.resources.one
import com.kylecorry.trail_sense.shared.generated.resources.start
import com.kylecorry.trail_sense.shared.generated.resources.steps
import com.kylecorry.trail_sense.shared.generated.resources.three
import com.kylecorry.trail_sense.shared.generated.resources.two
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_for
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_left
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_timer
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_timer_done_title
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_timer_start_failed
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_timer_stop_failed
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_verdict_idle
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_verdict_running
import com.kylecorry.trail_sense.shared.generated.resources.water_purification_step_1
import com.kylecorry.trail_sense.shared.generated.resources.water_purification_step_2
import com.kylecorry.trail_sense.shared.generated.resources.water_purification_step_3
import com.kylecorry.trail_sense.shared.icons.trail.BaselinePlayArrow24
import com.kylecorry.trail_sense.shared.icons.trail.BaselineStop24
import com.kylecorry.trail_sense.shared.icons.trail.Check
import com.kylecorry.trail_sense.shared.icons.trail.TrailIcons
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.text.systemString
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenEffects
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseButton
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseButtonStyle
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseChoice
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseConnectedChoice
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupCard
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupPosition
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShapeBadge
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.rememberTrailSenseBack
import com.kylecorry.trail_sense.shared.views.compose.trailSenseSection
import com.kylecorry.trail_sense.tools.waterpurification.domain.WaterService
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WaterPurificationTimer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource

private data class BoilDialPresentation(
    val fraction: Float?,
    val seconds: Long?,
    val label: StringResource,
    val verdict: StringResource
)

private fun boilDialPresentation(state: BoilDialState, duration: Duration?): BoilDialPresentation {
    return when (state) {
        is BoilDialState.Running -> BoilDialPresentation(
            fraction = state.fraction,
            seconds = state.secondsLeft,
            label = Res.string.water_boil_left,
            verdict = Res.string.water_boil_verdict_running
        )

        BoilDialState.Finished -> BoilDialPresentation(
            fraction = 0f,
            seconds = 0,
            label = Res.string.done,
            verdict = Res.string.water_boil_timer_done_title
        )

        BoilDialState.Ready -> BoilDialPresentation(
            fraction = duration?.let { 1f },
            seconds = duration?.inWholeSeconds,
            label = Res.string.water_boil_for,
            verdict = Res.string.water_boil_verdict_idle
        )
    }
}

/** Starts or stops the countdown; null means the host threw rather than returning a rejection. */
private suspend fun submitWaterBoilTimer(
    timer: WaterPurificationTimer,
    isRunning: Boolean,
    duration: Duration
): Boolean? {
    return try {
        if (isRunning) timer.stop() else timer.start(duration.inWholeSeconds)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** The boil timer: one quiet water gauge answers how much longer the water needs to boil. */
@Composable
internal fun WaterPurificationScreen(
    cache: Preferences,
    formatService: FormatService,
    getSelectedDuration: suspend (TimeSelection) -> Duration
) {
    var selectedTime by remember { mutableStateOf(TimeSelection.Auto) }
    var duration by remember(selectedTime) { mutableStateOf<Duration?>(null) }
    var dialState by remember(cache) { mutableStateOf(readDial(cache, BoilDialState.Ready)) }
    var submitting by remember { mutableStateOf(false) }
    val timer = remember { getAppService<WaterPurificationTimer>() }
    val submitBoil = rememberBoilAction(
        cache = cache,
        timer = timer,
        dialState = { dialState },
        duration = { duration },
        submitting = { submitting },
        onSubmittingChange = { submitting = it },
        onDialStateChange = { dialState = it }
    )

    LaunchedEffect(selectedTime) {
        duration = getSelectedDuration(selectedTime)
    }

    LaunchedEffect(cache) {
        while (true) {
            dialState = readDial(cache, dialState)
            delay(250)
        }
    }

    val presentation = boilDialPresentation(dialState, duration)
    val timeText = presentation.seconds
        ?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
        ?: appString(Res.string.loading)

    TrailSensePage(
        title = appString(Res.string.water_boil_timer),
        onBack = rememberTrailSenseBack(),
        backLabel = appString(Res.string.back)
    ) {
        item("dial") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BoilGauge(
                    timeText = timeText,
                    fraction = presentation.fraction,
                    label = appString(presentation.label)
                )
                Text(
                    text = appString(presentation.verdict),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = TrailSenseSpacing.lg)
                )
            }
        }

        item("controls") {
            WaterBoilControls(
                formatService = formatService,
                selectedTime = selectedTime,
                duration = duration,
                isRunning = dialState is BoilDialState.Running,
                submitting = submitting,
                onSelectedTimeChange = {
                    selectedTime = it
                    if (dialState == BoilDialState.Finished) {
                        dialState = BoilDialState.Ready
                    }
                },
                onSubmit = submitBoil
            )
        }

        trailSenseSection(key = "steps", title = getAppService<AppStrings>().get(Res.string.steps)) {
            val strings = getAppService<AppStrings>()
            val steps = listOf(
                strings.get(Res.string.one) to strings.get(Res.string.water_purification_step_1),
                strings.get(Res.string.two) to strings.get(Res.string.water_purification_step_2),
                strings.get(Res.string.three) to strings.get(Res.string.water_purification_step_3)
            )
            steps.forEachIndexed { index, (number, text) ->
                row { position ->
                    WaterStep(
                        position = position,
                        number = number,
                        text = text,
                        state = waterStepState(dialState !is BoilDialState.Ready, index, steps.lastIndex)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberBoilAction(
    cache: Preferences,
    timer: WaterPurificationTimer,
    dialState: () -> BoilDialState,
    duration: () -> Duration?,
    submitting: () -> Boolean,
    onSubmittingChange: (Boolean) -> Unit,
    onDialStateChange: (BoilDialState) -> Unit
): () -> Unit {
    val effects = LocalScreenEffects.current
    val scope = rememberCoroutineScope()
    val startFailure = appString(Res.string.water_boil_timer_start_failed)
    val stopFailure = appString(Res.string.water_boil_timer_stop_failed)

    return {
        if (!submitting()) {
            val state = dialState()
            val stop = state is BoilDialState.Running
            val seconds = duration()
            if (stop || seconds != null) {
                onSubmittingChange(true)
                scope.launch {
                    try {
                        val accepted = submitWaterBoilTimer(timer, stop, seconds ?: Duration.ZERO)
                        if (accepted == true) {
                            onDialStateChange(if (stop) BoilDialState.Ready else readDial(cache, state))
                        } else {
                            effects.showMessage(if (stop) stopFailure else startFailure)
                        }
                    } finally {
                        onSubmittingChange(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun WaterBoilControls(
    formatService: FormatService,
    selectedTime: TimeSelection,
    duration: Duration?,
    isRunning: Boolean,
    submitting: Boolean,
    onSelectedTimeChange: (TimeSelection) -> Unit,
    onSubmit: () -> Unit
) {
    val durationOptions = listOf(
        TrailSenseChoice(TimeSelection.Auto, appString(Res.string.auto)),
        TrailSenseChoice(TimeSelection.LowAltitude, formatService.formatDuration(1.minutes, short = true)),
        TrailSenseChoice(TimeSelection.HighAltitude, formatService.formatDuration(3.minutes, short = true))
    )

    Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.md)) {
        AnimatedVisibility(
            visible = !isRunning,
            enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec())
        ) {
            TrailSenseConnectedChoice(
                options = durationOptions,
                selected = selectedTime,
                onSelect = onSelectedTimeChange,
                label = appString(Res.string.duration)
            )
        }

        TrailSenseButton(
            text = if (isRunning) systemString(SystemString.Cancel) else appString(Res.string.start),
            enabled = (isRunning || duration != null) && !submitting,
            icon = if (isRunning) TrailIcons.BaselineStop24 else TrailIcons.BaselinePlayArrow24,
            style = if (isRunning) TrailSenseButtonStyle.Tonal else TrailSenseButtonStyle.Filled,
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private enum class StepState { Todo, Next, Done }

private fun waterStepState(stepsComplete: Boolean, index: Int, lastIndex: Int): StepState {
    return when {
        stepsComplete -> StepState.Done
        index == lastIndex -> StepState.Next
        else -> StepState.Todo
    }
}

@Composable
private fun StepRail(position: TrailSenseGroupPosition) {
    val rail = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(width = 44.dp, height = 72.dp)) {
        val x = size.width / 2f
        val badgeHalf = 22.dp.toPx()
        if (!position.isFirst) {
            drawLine(
                rail,
                Offset(x, 0f),
                Offset(x, size.height / 2f - badgeHalf),
                3.dp.toPx(),
                StrokeCap.Round
            )
        }
        if (!position.isLast) {
            drawLine(
                rail,
                Offset(x, size.height / 2f + badgeHalf),
                Offset(x, size.height),
                3.dp.toPx(),
                StrokeCap.Round
            )
        }
    }
}

@Composable
private fun StepBadge(number: String, state: StepState) {
    val scheme = MaterialTheme.colorScheme
    when (state) {
        StepState.Done -> TrailSenseShapeBadge(
            icon = TrailIcons.Check,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            size = 44.dp,
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer
        )

        StepState.Next -> TrailSenseShapeBadge(
            text = number,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            size = 44.dp,
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        )

        StepState.Todo -> TrailSenseShapeBadge(
            text = number,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            size = 44.dp,
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer
        )
    }
}

@Composable
private fun WaterStep(
    position: TrailSenseGroupPosition,
    number: String,
    text: String,
    state: StepState
) {
    TrailSenseGroupCard(
        position = position,
        contentPadding = PaddingValues(horizontal = TrailSenseSpacing.lg, vertical = 0.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                StepRail(position)
                StepBadge(number, state)
            }
            Spacer(modifier = Modifier.width(TrailSenseSpacing.lg))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (state == StepState.Next) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

internal enum class TimeSelection {
    Auto,
    LowAltitude,
    HighAltitude
}

/** The water boil timer: auto picks the time from the altitude, falling back to three minutes. */
@Composable
fun WaterPurificationToolScreen() {
    val altimeter = remember { getAppService<SensorService>().getAltimeter() }
    val formatService = remember { FormatService.getInstance() }
    val cache = remember { getAppService<Preferences>() }
    val boilTime = remember(altimeter) { BoilTime(altimeter) }
    WaterPurificationScreen(
        cache = cache,
        formatService = formatService,
        getSelectedDuration = boilTime::getDuration
    )
}

/** How long to boil for a selection: auto reads the altitude (up to 10 s), otherwise three minutes. */
private class BoilTime(private val altimeter: Altimeter) {
    private val waterService = WaterService()

    suspend fun getDuration(selection: TimeSelection): Duration = onDefault {
        if (selection == TimeSelection.Auto) {
            if (!altimeter.hasValidReading) {
                withTimeoutOrNull(10.seconds.inWholeMilliseconds) {
                    altimeter.read()
                }
            }

            if (altimeter.hasValidReading) {
                return@onDefault waterService.getPurificationTime(
                    Distance.from(altimeter.altitude, DistanceUnits.Meters)
                )
            }
        } else if (selection == TimeSelection.LowAltitude) {
            return@onDefault 1.minutes
        }

        3.minutes
    }
}
