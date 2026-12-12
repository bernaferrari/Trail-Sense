@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.tools.weather.ui

import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.text.appString

import com.kylecorry.trail_sense.shared.views.compose.inspectChart
import com.kylecorry.trail_sense.shared.views.compose.chartHeight

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import com.kylecorry.trail_sense.shared.dialogs.showComposeContentDialog
import com.kylecorry.trail_sense.shared.permissions.BatteryRestrictionPrompt
import com.kylecorry.trail_sense.shared.permissions.BatteryRestrictionsAlerter
import com.kylecorry.trail_sense.shared.text.LocalAppStrings
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kylecorry.luna.concurrency.onIO
import com.kylecorry.sol.science.meteorology.WeatherCondition
import com.kylecorry.sol.units.Pressure
import com.kylecorry.sol.units.PressureUnits
import com.kylecorry.sol.units.Reading
import com.kylecorry.sol.units.Temperature
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.FeatureState
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.Units
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.alerts.ILoadingIndicator
import com.kylecorry.trail_sense.shared.alerts.ResettableLoadingIndicator
import com.kylecorry.trail_sense.shared.debugging.isDebug
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.trail_sense.shared.icons.trail.*
import com.kylecorry.trail_sense.shared.quickactions.ComposeQuickActionButtonView
import com.kylecorry.trail_sense.shared.views.DurationPickerDialog
import com.kylecorry.trail_sense.shared.views.TrailSenseTheme
import com.kylecorry.trail_sense.shared.views.charts.TrailSenseLineChart
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenEffects
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseEmptyState
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupHeader
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupPosition
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseListItem
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.drawTrailSenseNowDot
import com.kylecorry.trail_sense.shared.views.compose.trailSenseSmoothPath
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolBroadcastEffect
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCatalog
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import com.kylecorry.trail_sense.tools.tools.infrastructure.getFeatureState
import com.kylecorry.trail_sense.tools.weather.WeatherBroadcasts
import com.kylecorry.trail_sense.tools.weather.domain.CurrentWeather
import com.kylecorry.trail_sense.tools.weather.domain.WeatherObservation
import com.kylecorry.trail_sense.tools.weather.infrastructure.WeatherLogger
import com.kylecorry.trail_sense.tools.weather.infrastructure.commands.ChangeWeatherFrequencyCommand
import com.kylecorry.trail_sense.tools.weather.infrastructure.subsystem.IWeatherSubsystem
import com.kylecorry.trail_sense.tools.weather.ui.dialogs.ShowHighLowTemperatureDialogCommand
import com.kylecorry.trail_sense.tools.weather.ui.fields.AlertWeatherField
import com.kylecorry.trail_sense.tools.clouds.ui.CloudDetailsModal
import com.kylecorry.trail_sense.tools.weather.ui.fields.CloudWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.FrontWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.HistoricTemperatureRangeWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.HumidityWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.LastUpdatedWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.PressureSystemWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.PressureTendencyWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.PressureWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.TemperatureWeatherField
import com.kylecorry.trail_sense.tools.weather.ui.fields.WeatherListItem
import kotlin.math.abs
import kotlin.math.max
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * The weather tool. [bindQuickActions] binds the forecast's two quick action buttons; the activity's quick actions
 * still need the destination host, so DestinationContent supplies it.
 */
@Composable
fun WeatherToolScreen(
    modifier: Modifier = Modifier,
    bindQuickActions: (left: ComposeQuickActionButtonView, right: ComposeQuickActionButtonView) -> Unit = { _, _ -> }
) {
    val host = AppHost.current()
    val strings = LocalAppStrings.current
    val effects = LocalScreenEffects.current
    val scope = rememberCoroutineScope()
    val prefs = remember { getAppService<UserPreferences>() }
    val viewModel = viewModel {
        WeatherViewModel(
            weatherSubsystem = getAppService<IWeatherSubsystem>(),
            prefs = prefs,
            monitorService = getAppService<ToolCatalog>().getService(WeatherBroadcasts.SERVICE_WEATHER_MONITOR)!!,
            createLogger = { indicator ->
                WeatherLogger(30.seconds, 500.milliseconds, indicator)
            }
        )
    }
    val formatService = remember { FormatService.getInstance() }
    val temperatureUnits = remember(prefs) { prefs.temperatureUnits }
    val views = remember { createWeatherViews() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showWeatherFrequencyPicker by remember { mutableStateOf(false) }
    var pressureMarker by remember { mutableStateOf<Pair<Duration, Float>?>(null) }

    LaunchedEffect(views) {
        bindQuickActions(views.weatherTitle.leftButton, views.weatherTitle.rightButton)
    }

    DisposableEffect(viewModel, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.start()
                Lifecycle.Event.ON_PAUSE -> viewModel.stop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ToolBroadcastEffect(WeatherBroadcasts.MONITOR_STATE_CHANGED) {
        viewModel.updateStatusBar()
    }
    ToolBroadcastEffect(WeatherBroadcasts.MONITOR_FREQUENCY_CHANGED) {
        viewModel.updateStatusBar()
    }

    val weather = viewModel.weather
    val history = viewModel.history

    fun showHumidityChart() {
        val readings =
            history.filter { it.humidity != null }.map { Reading(it.humidity!!, it.time) }
        if (readings.size < 2) {
            return
        }
        val readingDuration = (Clock.System.now() - (readings.first().time))
        showComposeContentDialog(
            host = host,
            title = strings.get(
                Res.string.humidity_history,
                formatService.formatDuration(readingDuration, true)
            )
        ) {
            TrailSenseLineChart(
                readings = readings,
                minimum = 0f,
                maximum = 100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight())
            )
        }
    }

    fun showTemperatureChart() {
        val readings = history.map {
            Reading(it.temperature.convertTo(temperatureUnits).value, it.time)
        }
        if (readings.size < 2) {
            return
        }
        val readingDuration = (Clock.System.now() - (readings.first().time))
        showComposeContentDialog(
            host = host,
            title = strings.get(
                Res.string.temperature_history,
                formatService.formatDuration(readingDuration, true)
            )
        ) {
            TrailSenseLineChart(
                readings = readings,
                freezingValue = Temperature.celsius(0f).convertTo(temperatureUnits).value,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight())
            )
        }
    }

    fun showTemperatureForecast() {
        scope.launch {
            ShowHighLowTemperatureDialogCommand().execute()
        }
    }

    val weatherItems = remember(weather, history) {
        if (weather == null) {
            return@remember emptyList()
        }
        val fields = listOf(
            // Alerts
            AlertWeatherField(weather.prediction.alerts),

            // Pressure
            PressureWeatherField(weather.observation?.pressure),
            PressureTendencyWeatherField(weather.pressureTendency),

            // Temperature
            TemperatureWeatherField(weather.observation?.temperature) { showTemperatureChart() },
            HistoricTemperatureRangeWeatherField(
                weather.prediction.temperature?.low,
                weather.prediction.temperature?.high
            ) { showTemperatureForecast() },

            // Humidity
            HumidityWeatherField(weather.observation?.humidity) { showHumidityChart() },
            CloudWeatherField(weather.clouds, strings) { CloudDetailsModal(host, strings).show(it) },

            // System
            PressureSystemWeatherField(weather.observation?.pressure),
            FrontWeatherField(weather.prediction.front),

            // Last updated
            LastUpdatedWeatherField(weather.observation?.time),
        )
        fields.mapNotNull { it.getListItem() }
    }
    val tendencyDirection = weather?.pressureTendency?.characteristic?.name?.let {
        when {
            it.startsWith("Rising") && it.endsWith("Fast") -> 2
            it.startsWith("Rising") -> 1
            it.startsWith("Falling") && it.endsWith("Fast") -> -2
            it.startsWith("Falling") -> -1
            else -> 0
        }
    } ?: 0

    LaunchedEffect(weather) {
        val prediction = weather?.prediction ?: return@LaunchedEffect
        views.weatherTitle.title = formatService.formatWeather(prediction.primaryHourly)
        views.weatherTitle.onTitleClick = {
            if (prediction.hourly.isNotEmpty()) {
                val conditions = prediction.hourly.joinToString("\n") {
                    formatService.formatWeather(it)
                }
                Alerts.dialog(
                    host,
                    strings.get(Res.string.weather),
                    conditions,
                    cancelText = null
                )
            }
        }
        views.weatherTitle.icon = formatService.getWeatherImage(prediction.primaryHourly)
        views.weatherTitle.condition = prediction.primaryHourly
        val arrival =
            formatService.formatWeatherArrival(prediction.hourlyArrival)
        val then = strings.get(
            Res.string.then_weather,
            formatService.formatWeather(prediction.primaryDaily).lowercase()
        )

        val hourlySameAsDaily = prediction.primaryDaily == prediction.primaryHourly

        views.weatherTitle.subtitle =
            if (arrival.isNotEmpty() && (prediction.primaryDaily == null || hourlySameAsDaily)) {
                arrival
            } else if (arrival.isNotEmpty()) {
                "$arrival, $then"
            } else if (!hourlySameAsDaily) {
                then
            } else {
                ""
            }
    }

    val pressureMarkerText = pressureMarker?.let { (timeAgo, pressure) ->
        val units = viewModel.pressureUnits
        val formatted = formatService.formatPressure(
            Pressure.from(pressure, units),
            Units.getDecimalPlaces(units)
        )
        appString(Res.string.pressure_reading_time_ago,
            formatted,
            formatService.formatDuration(timeAgo, false)
        )
    }

    val weatherFrequencyTitle = appString(Res.string.pref_weather_update_frequency_title)
    WeatherHost(
        views = views,
        weatherItems = weatherItems,
        pressureChartData = viewModel.pressureChartData,
        pressureMarkerText = pressureMarkerText,
        isWeatherUpdating = viewModel.isWeatherUpdating,
        monitorState = viewModel.monitorState,
        monitorSupported = viewModel.monitorSupported,
        monitorFrequency = viewModel.monitorFrequency,
        formatService = formatService,
        onChangeMonitorFrequency = {
            showWeatherFrequencyPicker = true
        },
        onPressureMarkerSelected = { timeAgo, pressure ->
            pressureMarker = if (timeAgo == null || pressure == null) null else timeAgo to pressure
        },
        onToggleMonitor = {
            scope.launch {
                when (viewModel.toggleMonitor()) {
                    FeatureState.Off -> getAppService<BatteryRestrictionPrompt>().request(
                        BatteryRestrictionsAlerter(effects, scope)
                    )

                    FeatureState.Unavailable -> effects.showMessage(
                        strings.get(Res.string.weather_monitoring_disabled)
                    )

                    FeatureState.On -> Unit
                }
            }
        },
        modifier = modifier,
        tendencyDirection = tendencyDirection,
        isEmpty = viewModel.hasLoaded && viewModel.pressureChartData.data.size < 2
    )

    if (showWeatherFrequencyPicker) {
        DurationPickerDialog(
            title = weatherFrequencyTitle,
            duration = prefs.weather.weatherUpdateFrequency,
            message = appString(Res.string.actual_frequency_disclaimer),
            hint = appString(Res.string.frequency),
            onDurationPicked = {
                if (it != null) {
                    ChangeWeatherFrequencyCommand(host) { viewModel.updateStatusBar() }.execute(it)
                }
                showWeatherFrequencyPicker = false
            },
            onDismiss = {
                showWeatherFrequencyPicker = false
            }
        )
    }
}

/**
 * The weather tool's state: plain Kotlin over the weather subsystem, preferences and the weather monitor. While the
 * screen is resumed it logs a reading and keeps the history, the pressure chart and the monitor's status current.
 */
internal class WeatherViewModel(
    private val weatherSubsystem: IWeatherSubsystem,
    private val prefs: UserPreferences,
    private val monitorService: ToolService,
    createLogger: (ILoadingIndicator) -> WeatherLogger
) : ViewModel() {

    var history by mutableStateOf<List<WeatherObservation>>(emptyList())
        private set
    var weather by mutableStateOf<CurrentWeather?>(null)
        private set
    var pressureChartData by mutableStateOf(WeatherPressureChartData())
        private set
    var pressureUnits by mutableStateOf(PressureUnits.Hpa)
        private set
    var isWeatherUpdating by mutableStateOf(false)
        private set
    val monitorSupported = monitorService.isSupported
    var monitorState by mutableStateOf(FeatureState.Off)
        private set
    var monitorFrequency by mutableStateOf<Duration?>(null)
        private set
    var hasLoaded by mutableStateOf(false)
        private set

    private val loadingIndicator = ResettableLoadingIndicator(
        StateLoadingIndicator { isWeatherUpdating = it }
    )
    private val logger = createLogger(loadingIndicator)
    private var updateJob: Job? = null

    init {
        viewModelScope.launch {
            weatherSubsystem.weatherChanged.flow.collect {
                updateWeather()
            }
        }
        updateStatusBar()
    }

    fun start() {
        loadingIndicator.reset()
        logger.start()
        pressureUnits = prefs.pressureUnits
        updateWeather()
    }

    fun stop() {
        logger.stop()
        loadingIndicator.hide()
    }

    override fun onCleared() {
        logger.stop()
    }

    fun updateStatusBar() {
        monitorState = monitorService.getFeatureState()
        monitorFrequency = monitorService.getFrequency()
    }

    /** Turns the weather monitor on or off and returns the state it was in. */
    suspend fun toggleMonitor(): FeatureState {
        val state = monitorService.getFeatureState()
        when (state) {
            FeatureState.On -> monitorService.disable()
            FeatureState.Off -> monitorService.enable()
            FeatureState.Unavailable -> Unit
        }
        return state
    }

    private fun updateWeather() {
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val nextHistory = onIO {
                weatherSubsystem.getHistory().filter {
                    (Clock.System.now() - it.time) <= prefs.weather.pressureHistory
                }
            }

            val nextRawHistory = loadRawWeatherReadings()
            val nextWeather = onIO { weatherSubsystem.getWeather() }

            val nextForecast = if (prefs.weather.showPressureForecast) {
                listOfNotNull(nextHistory.lastOrNull()?.pressureReading()) +
                        onIO { weatherSubsystem.getPressureForecast() }
            } else {
                emptyList()
            }

            history = nextHistory
            weather = nextWeather
            displayPressureChart(nextHistory, nextRawHistory, nextForecast)
            hasLoaded = true
        }
    }

    private suspend fun loadRawWeatherReadings(): List<Reading<Pressure>> {
        if (isDebug()) {
            if (prefs.weather.useSeaLevelPressure) {
                val raw = weatherSubsystem.getRawHistory(true).filter {
                    (Clock.System.now() - it.time) <= prefs.weather.pressureHistory
                }
                val useTemperature = prefs.weather.seaLevelFactorInTemp
                return raw.map {
                    Reading(it.value.seaLevel(useTemperature), it.time)
                }
            }
        }
        return emptyList()
    }

    private fun displayPressureChart(
        readings: List<WeatherObservation>,
        rawReadings: List<Reading<Pressure>>,
        forecast: List<Reading<Pressure>>
    ) {
        val units = pressureUnits
        val displayReadings =
            readings.map { it.pressureReading() }.map { it.copy(value = it.value.convertTo(units)) }
        val displayForecast = forecast.map { it.copy(value = it.value.convertTo(units)) }
        pressureChartData = WeatherPressureChartData(
            data = displayReadings,
            raw = rawReadings.map { it.copy(value = it.value.convertTo(units)) },
            forecast = displayForecast
        )
    }
}
data class WeatherViews(
    val weatherTitle: WeatherTitleState
)

class WeatherTitleState {
    val leftButton = ComposeQuickActionButtonView()
    val rightButton = ComposeQuickActionButtonView()
    var title by mutableStateOf("")
    var subtitle by mutableStateOf("")
    var icon by mutableStateOf<ImageVector?>(null)
    var condition by mutableStateOf<WeatherCondition?>(null)
    var onTitleClick by mutableStateOf<(() -> Unit)?>(null)
}

@Composable
private fun WeatherHost(
    views: WeatherViews,
    weatherItems: List<WeatherListItem>,
    pressureChartData: WeatherPressureChartData,
    pressureMarkerText: String?,
    isWeatherUpdating: Boolean,
    monitorState: FeatureState,
    monitorSupported: Boolean = true,
    monitorFrequency: Duration?,
    formatService: FormatService,
    onChangeMonitorFrequency: () -> Unit,
    onPressureMarkerSelected: (Duration?, Float?) -> Unit,
    onToggleMonitor: () -> Unit,
    modifier: Modifier = Modifier,
    tendencyDirection: Int = 0,
    isEmpty: Boolean = false
) {
    // One question: will the weather turn? The forecast answers it; it is the product's second hero moment and turns
    // errorContainer only for a storm. Pressure (the evidence) and the other readings sit calmly under it.
    val alert = weatherItems.firstOrNull { it.id == WEATHER_ALERT_ID }
    val pressure = weatherItems.firstOrNull { it.id == 1L }
    val tendency = weatherItems.firstOrNull { it.id == 2L }
    val rows = weatherItems.filter { it.id != WEATHER_ALERT_ID && it.id != 1L && it.id != 2L }

    val storm = isStorm(views.weatherTitle.condition)
    // A standard page: the large title, and the two quick actions (clouds, temperature) in the bar instead of
    // floating in the forecast's corners.
    TrailSensePage(
        title = appString(Res.string.weather),
        modifier = modifier.testTag("weather_list"),
        actions = {
            listOf(views.weatherTitle.leftButton, views.weatherTitle.rightButton)
                .filter { it.isVisible }
                .forEach {
                    it.Content(
                        modifier = Modifier.size(48.dp),
                        offContainerColor = Color.Transparent,
                        offContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
        }
    ) {
            // Before the monitor has two readings there is no forecast to give: the hero becomes the empty state,
            // whose one button starts the monitor. The pressure and readings the phone has now still sit below it.
            if (isEmpty) {
                item(key = "weather_empty") {
                    val isOn = monitorState == FeatureState.On
                    TrailSenseEmptyState(
                        icon = TrailIcons.Weather,
                        compact = true,
                        title = appString(Res.string.weather_empty_title),
                        description = appString(
                            when {
                                !monitorSupported -> Res.string.weather_monitor_unavailable
                                isOn -> Res.string.weather_empty_recording
                                else -> Res.string.weather_empty_description
                            }
                        ),
                        actionLabel = if (monitorSupported && !isOn) appString(Res.string.weather_empty_action) else null,
                        onAction = onToggleMonitor.takeIf { monitorSupported && !isOn },
                        actionModifier = Modifier.testTag("play_btn"),
                        modifier = Modifier.testTag("chart")
                    )
                }
            } else {
                item(key = "weather_hero") {
                    WeatherHeroCard(
                        state = views.weatherTitle,
                        isUpdating = isWeatherUpdating,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // An alert is one plain row under the forecast: the warning role, and the error role only in a storm.
            if (alert != null) {
                item(key = "weather_alert") {
                    TrailSenseListItem(
                        title = alert.title,
                        subtitle = alert.trailingText,
                        icon = rememberVectorPainter(TrailIcons.Alert),
                        iconTint = if (storm) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        position = TrailSenseGroupPosition.Single,
                        onClick = alert.onClick,
                        modifier = Modifier.testTag("weather_item_${alert.id}")
                    )
                }
            }

            item(key = "weather_chart") {
                WeatherPressureSection(
                    pressure = pressure,
                    tendency = tendency,
                    tendencyDirection = tendencyDirection,
                    data = pressureChartData,
                    markerText = pressureMarkerText,
                    formatService = formatService,
                    onMarkerSelected = onPressureMarkerSelected,
                    showChart = !isEmpty
                )
            }

            // The monitor is a setting, not weather: one row after the pressure it records, not above it.
            if (monitorSupported && (!isEmpty || monitorState == FeatureState.On)) {
                item(key = "weather_monitor") {
                    WeatherMonitorRow(
                        state = monitorState,
                        frequency = monitorFrequency,
                        formatService = formatService,
                        onSubtitleClick = onChangeMonitorFrequency,
                        onPlayClick = onToggleMonitor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // The other readings as one headerless group: the page title already says "Weather".
            if (rows.isNotEmpty()) {
                item(key = "weather_readouts") {
                    Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)) {
                        rows.forEachIndexed { index, item ->
                            WeatherListItemRow(item, TrailSenseGroupPosition.at(index, rows.size))
                        }
                    }
                }
            }
    }
}

private const val WEATHER_ALERT_ID = 6293L

/**
 * Pressure on the plain page: the reading in emphasised type, one verdict line with the tendency under it, and the
 * history in the chart frame. With fewer than two readings it says plainly that the chart fills in.
 */
@Composable
private fun WeatherPressureSection(
    pressure: WeatherListItem?,
    tendency: WeatherListItem?,
    tendencyDirection: Int,
    data: WeatherPressureChartData,
    markerText: String?,
    formatService: FormatService,
    onMarkerSelected: (Duration?, Float?) -> Unit,
    showChart: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (pressure != null) Modifier.testTag("weather_item_1") else Modifier)
    ) {
        TrailSenseGroupHeader(appString(Res.string.pressure))
        val reading = pressure?.trailingText
        val number = reading?.substringBeforeLast(' ')
        val unit = reading?.substringAfterLast(' ', "")?.takeIf { reading.contains(' ') }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(horizontal = TrailSenseSpacing.lg)
        ) {
            // A small barometer whose needle points at the reading (low left, high right), when there is one.
            val hpa = reading?.let(::pressureHpa)
            if (hpa != null) {
                PressureGaugeIcon(
                    hpa,
                    scheme.primary,
                    Modifier
                        .padding(end = TrailSenseSpacing.sm)
                        .size(32.dp)
                        .align(Alignment.CenterVertically)
                )
            }
            Text(
                number ?: appString(Res.string.sky_pressure_waiting),
                style = (if (number != null) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge)
                    .copy(fontFeatureSettings = "tnum"),
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.alignByBaseline()
            )
            if (unit != null) {
                Text(
                    unit,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = TrailSenseSpacing.xs)
                        .alignByBaseline()
                )
            }
        }
        val tendencyText = tendency?.trailingText
        if (number != null && tendencyText != null) {
            // One line: the change that matters, in emphasis, then what it means. (It used to say "rising" in
            // words, then the rate in the smallest type under it.)
            val rate = appString(
                when {
                    tendencyDirection > 0 -> Res.string.sky_pressure_rate_rising
                    tendencyDirection < 0 -> Res.string.sky_pressure_rate_falling
                    else -> Res.string.sky_pressure_rate_steady
                },
                tendencyText
            )
            val outlook = appString(
                when {
                    tendencyDirection > 0 -> Res.string.sky_pressure_outlook_rising
                    tendencyDirection < 0 -> Res.string.sky_pressure_outlook_falling
                    else -> Res.string.sky_pressure_outlook_steady
                }
            )
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                    ) { append(rate) }
                    append(" · ")
                    append(outlook)
                },
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = TrailSenseSpacing.lg, vertical = TrailSenseSpacing.xxs)
                    .testTag("weather_item_2")
            )
        }
        if (!showChart) return@Column
        Spacer(Modifier.height(TrailSenseSpacing.lg))
        if (data.data.size >= 2) {
            // A steady pressure has nothing to show in a tall box: the chart shrinks to a compact strip.
            val values = data.data.map { it.value.convertTo(PressureUnits.Hpa).value }
            val isFlat = (values.maxOrNull() ?: 0f) - (values.minOrNull() ?: 0f) < 1f
            WeatherPressureChart(
                data = data.data,
                raw = data.raw,
                forecast = data.forecast,
                selectedDescription = markerText,
                onMarkerSelected = onMarkerSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isFlat) 112.dp else 168.dp)
                    .testTag("chart")
            )
            WeatherChartAxis(data, formatService)
        } else {
            Text(
                appString(Res.string.weather_chart_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = TrailSenseSpacing.lg)
                    .testTag("chart")
            )
        }
        AnimatedVisibility(
            visible = markerText != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = markerText ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = TrailSenseSpacing.md)
                    .testTag("pressure_marker")
            )
        }
    }
}

/** The span of the chart under it: how long ago it starts, and now. */
@Composable
private fun WeatherChartAxis(data: WeatherPressureChartData, formatService: FormatService) {
    val start = (data.data.firstOrNull() ?: data.raw.firstOrNull())?.time ?: return
    val span = (Clock.System.now() - start)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = TrailSenseSpacing.sm, start = com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartGutter)
    ) {
        Text(
            appString(Res.string.time_ago, formatService.formatDuration(span, short = true)),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            appString(Res.string.now),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun WeatherPressureChart(
    data: List<Reading<Pressure>>,
    raw: List<Reading<Pressure>>,
    forecast: List<Reading<Pressure>>,
    selectedDescription: String?,
    onMarkerSelected: (Duration?, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val forecastColor = MaterialTheme.colorScheme.tertiary
    val rawColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val surface = MaterialTheme.colorScheme.background
    var selected by remember { mutableStateOf<WeatherPressureChartPoint?>(null) }
    var chartSize by remember { mutableStateOf(IntSize.Zero) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (data.isEmpty()) {
            Text(
                text = appString(Res.string.no_data),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            return@Box
        }

        val chartPoints = remember(data, raw, forecast) { weatherPressureChartPoints(data, raw, forecast) }
        fun select(point: WeatherPressureChartPoint?) {
            selected = point
            val timeAgo = point?.let { Clock.System.now() - (chartPoints.startTime + (it.x * 3600).toLong().seconds) }
            onMarkerSelected(timeAgo, point?.pressure)
        }
        // Word axes (High, Normal, Low for this window) live in the frame's gutter, so no line ever crosses them.
        com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartFrame(
            yLabels = listOf(
                appString(Res.string.sky_axis_high),
                appString(Res.string.sky_axis_normal),
                appString(Res.string.sky_axis_low)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartInset)
                    .onSizeChanged { chartSize = it }
                    .inspectChart(
                        label = appString(Res.string.pressure),
                        selected = selectedDescription,
                        previousLabel = appString(Res.string.previous),
                        nextLabel = appString(Res.string.next)
                    ) { direction ->
                        val points = chartPoints.data
                        if (points.isEmpty()) false else {
                            val index = points.indexOfFirst { it == selected }
                            val next = if (index < 0) points.lastIndex else index + direction
                            points.getOrNull(next)?.let { select(it) } != null
                        }
                    }
                    .pointerInput(chartPoints, chartSize) {
                        detectTapGestures { tap ->
                            val point = chartPoints.data.minByOrNull {
                                abs(chartPoints.x(it.x, chartSize.width.toFloat()) - tap.x)
                            }
                            select(point)
                        }
                    }
            ) {
                val pad = 12.dp.toPx()
                val h = size.height - 2 * pad
                // No numeric grid and no wash: the gutter's words carry the scale, the panel is the only frame.

                fun at(point: WeatherPressureChartPoint) = Offset(
                    chartPoints.x(point.x, size.width),
                    pad + chartPoints.y(point.pressure, h)
                )

                fun pathOf(points: List<WeatherPressureChartPoint>): Path = Path().apply {
                    points.forEachIndexed { index, point ->
                        val o = at(point)
                        if (index == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                    }
                }

                if (chartPoints.raw.size >= 2) {
                    drawPath(
                        pathOf(chartPoints.raw),
                        color = rawColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                // The forecast is the screen's one accent: a dotted tertiary line onward from now.
                if (chartPoints.forecast.size >= 2) {
                    drawPath(
                        pathOf(chartPoints.forecast),
                        color = forecastColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(2.dp.toPx(), 7.dp.toPx())
                            )
                        )
                    )
                }
                if (chartPoints.data.size >= 2) {
                    drawPath(
                        trailSenseSmoothPath(chartPoints.data.map(::at)),
                        color = primary,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                chartPoints.data.lastOrNull()?.let {
                    drawTrailSenseNowDot(at(it), primary, surface)
                }

                selected?.let {
                    val o = at(it)
                    drawLine(
                        primary.copy(alpha = 0.5f),
                        Offset(o.x, 0f),
                        Offset(o.x, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 4.dp.toPx())
                        )
                    )
                    drawCircle(primary, radius = 6.dp.toPx(), center = o)
                }
            }
        }
    }
}

/**
 * The monitor as one family row: its state and how often it reads (tap the row to change that), and a switch as the
 * one trailing element.
 */
@Composable
private fun WeatherMonitorRow(
    state: FeatureState,
    frequency: Duration?,
    formatService: FormatService,
    onSubtitleClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOn = state == FeatureState.On
    val subtitle = appString(if (isOn) Res.string.on else Res.string.off) + (frequency?.let {
        " · ${formatService.formatDuration(it, short = true, includeSeconds = true)}"
    } ?: "")
    val label = appString(if (isOn) Res.string.stop else Res.string.start)

    Box(modifier.testTag("weather_play_bar")) {
    TrailSenseListItem(
        title = appString(Res.string.weather_monitor),
        subtitle = subtitle,
        icon = rememberVectorPainter(TrailIcons.Update),
        position = TrailSenseGroupPosition.Single,
        onClick = onSubtitleClick,
        modifier = Modifier.testTag("play_bar_title"),
        trailing = {
            androidx.compose.material3.Switch(
                checked = isOn,
                onCheckedChange = { onPlayClick() },
                modifier = Modifier
                    .semantics { contentDescription = label }
                    .testTag("play_btn")
            )
        }
    )
    }
}

@Composable
private fun WeatherListItemRow(item: WeatherListItem, position: TrailSenseGroupPosition) {
    TrailSenseListItem(
        title = item.title,
        subtitle = item.subtitle,
        icon = item.icon?.let { rememberVectorPainter(it) },
        position = position,
        onClick = item.onClick,
        modifier = Modifier.testTag("weather_item_${item.id}"),
        trailing = item.trailingText?.let { value ->
            {
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 3,
                    modifier = Modifier.widthIn(max = 200.dp)
                )
            }
        }
    )
}

private fun isStorm(condition: WeatherCondition?): Boolean =
    condition == WeatherCondition.Storm || condition == WeatherCondition.Thunderstorm

/**
 * The forecast, straight on the page: its shape in primary, the condition in display type and one line under it.
 * Only for a storm does it gain a container: errorContainer, its shape bursting, the one moment this screen raises
 * its voice.
 */
@Composable
private fun WeatherHeroCard(
    state: WeatherTitleState,
    isUpdating: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val storm = isStorm(state.condition)
    val container by androidx.compose.animation.animateColorAsState(
        if (storm) scheme.errorContainer else Color.Transparent,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "weatherHero"
    )
    val content = if (storm) scheme.onErrorContainer else scheme.onSurface
    val secondaryContent = if (storm) scheme.onErrorContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(TrailSenseShape.hero),
        color = container,
        contentColor = content
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = state.onTitleClick != null) { state.onTitleClick?.invoke() }
                .padding(TrailSenseSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // While the forecast updates, the shape turns slowly (its glyph stays upright) instead of a status line.
            val spin = if (isUpdating) {
                val turn by androidx.compose.animation.core.rememberInfiniteTransition(label = "updating").animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(6000, easing = androidx.compose.animation.core.LinearEasing)
                    ),
                    label = "turn"
                )
                turn
            } else {
                0f
            }
            SkyFocalShape(
                modifier = Modifier
                    .graphicsLayer { rotationZ = spin }
                    .then(if (isUpdating) Modifier.testTag("weather_updating") else Modifier),
                iconRotation = -spin,
                // The clear-sky glyph is a bare disc; a sun with rays reads as the sun inside the shape.
                icon = if (state.condition == WeatherCondition.Clear) {
                    androidx.compose.material.icons.Icons.Rounded.WbSunny
                } else {
                    state.icon ?: TrailIcons.Weather
                },
                shape = if (storm) MaterialShapes.Burst.toShape() else MaterialShapes.Cookie12Sided.toShape(),
                size = 88.dp,
                containerColor = if (storm) scheme.error else scheme.primary,
                contentColor = if (storm) scheme.onError else scheme.onPrimary
            )
            Spacer(Modifier.height(TrailSenseSpacing.lg))
            Text(
                text = state.title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (state.subtitle.isNotEmpty()) {
                Text(
                    text = state.subtitle.replaceFirstChar { it.uppercase() },
                    modifier = Modifier.padding(top = TrailSenseSpacing.xs),
                    style = MaterialTheme.typography.bodyLarge,
                    color = secondaryContent,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun createWeatherViews(): WeatherViews {
    return WeatherViews(
        weatherTitle = WeatherTitleState()
    )
}

private fun weatherPressureChartPoints(
    data: List<Reading<Pressure>>,
    raw: List<Reading<Pressure>>,
    forecast: List<Reading<Pressure>>
): WeatherPressureChartPoints {
    val startTime = data.firstOrNull()?.time
        ?: raw.firstOrNull()?.time
        ?: forecast.firstOrNull()?.time
        ?: kotlin.time.Clock.System.now()
    fun toPoints(readings: List<Reading<Pressure>>): List<WeatherPressureChartPoint> {
        return readings.map {
            WeatherPressureChartPoint(
                (it.time - startTime).inWholeMilliseconds / 3_600_000f,
                it.value.value
            )
        }
    }

    val points = toPoints(data)
    val rawPoints = toPoints(raw)
    val forecastPoints = toPoints(forecast)
    val allPoints = points + rawPoints + forecastPoints
    val units = data.firstOrNull()?.value?.units ?: raw.firstOrNull()?.value?.units ?: PressureUnits.Hpa
    val margin = Pressure.hpa(1f).convertTo(units).value
    val minRange = Pressure.hpa(8f).convertTo(units).value
    val minX = allPoints.minOfOrNull { it.x } ?: 0f
    val maxX = allPoints.maxOfOrNull { it.x } ?: 1f
    val minYValue = allPoints.minOfOrNull { it.pressure } ?: 0f
    val maxYValue = allPoints.maxOfOrNull { it.pressure } ?: 1f
    // At least the minimum range, centered on the readings so a steady pressure sits mid-chart, not on the floor.
    val span = max(maxYValue - minYValue + 2 * margin, minRange)
    val mid = (minYValue + maxYValue) / 2
    val yMinimum = mid - span / 2
    val yMaximum = mid + span / 2
    return WeatherPressureChartPoints(
        startTime = startTime,
        data = points,
        raw = rawPoints,
        forecast = forecastPoints,
        minX = minX,
        xRange = (maxX - minX).takeIf { it > 0f } ?: 1f,
        yMinimum = yMinimum,
        yRange = (yMaximum - yMinimum).takeIf { it > 0f } ?: 1f
    )
}

@Preview(showBackground = true)
@Composable
private fun WeatherHostPreview() {
    TrailSenseTheme {
        WeatherHost(
            views = createWeatherViews(),
            weatherItems = emptyList(),
            pressureChartData = WeatherPressureChartData(),
            pressureMarkerText = null,
            isWeatherUpdating = false,
            monitorState = FeatureState.Off,
            monitorFrequency = 15.minutes,
            formatService = FormatService.getInstance(),
            onChangeMonitorFrequency = {},
            onPressureMarkerSelected = { _, _ -> },
            onToggleMonitor = {}
        )
    }
}

internal data class WeatherPressureChartData(
    val data: List<Reading<Pressure>> = emptyList(),
    val raw: List<Reading<Pressure>> = emptyList(),
    val forecast: List<Reading<Pressure>> = emptyList()
)

private data class WeatherPressureChartPoint(
    val x: Float,
    val pressure: Float
)

private data class WeatherPressureChartPoints(
    val startTime: Instant,
    val data: List<WeatherPressureChartPoint>,
    val raw: List<WeatherPressureChartPoint>,
    val forecast: List<WeatherPressureChartPoint>,
    val minX: Float,
    val xRange: Float,
    val yMinimum: Float,
    val yRange: Float
) {
    fun x(value: Float, width: Float): Float {
        return ((value - minX) / xRange).coerceIn(0f, 1f) * width
    }

    fun y(value: Float, height: Float): Float {
        return height - ((value - yMinimum) / yRange).coerceIn(0f, 1f) * height
    }
}

private class StateLoadingIndicator(
    private val setLoading: (Boolean) -> Unit
) : ILoadingIndicator {
    override fun show() {
        setLoading(true)
    }

    override fun hide() {
        setLoading(false)
    }
}

/** The reading in hPa from its formatted text ("1013.2 hPa", "29.92 in", "760 mm"...), or null when unknown. */
private fun pressureHpa(text: String): Float? {
    val number = text.substringBefore(' ').replace(",", ".").toFloatOrNull() ?: return null
    val unit = text.substringAfter(' ', "").lowercase()
    return when {
        unit.startsWith("in") -> number * 33.8639f
        unit.startsWith("mm") -> number * 1.33322f
        unit.startsWith("psi") -> number * 68.9476f
        else -> number
    }
}

/**
 * A tiny barometer whose needle points at the reading: low pressure (stormy, 970 hPa) to the left, high (fair,
 * 1050 hPa) to the right, with the arc filled up to the needle.
 */
@Composable
private fun PressureGaugeIcon(hpa: Float, color: Color, modifier: Modifier = Modifier) {
    val fraction = ((hpa - 970f) / (1050f - 970f)).coerceIn(0f, 1f)
    val animated by androidx.compose.animation.core.animateFloatAsState(
        fraction,
        MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "gauge"
    )
    Canvas(modifier) {
        val stroke = size.minDimension * 0.14f
        val inset = stroke / 2f + size.minDimension * 0.04f
        val arcSize = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset + size.height * 0.08f)
        val start = 150f
        val sweep = 240f
        val cap = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawArc(color.copy(alpha = 0.28f), start, sweep, false, topLeft, arcSize, style = cap)
        drawArc(color, start, sweep * animated, false, topLeft, arcSize, style = cap)
        val center = androidx.compose.ui.geometry.Offset(topLeft.x + arcSize.width / 2f, topLeft.y + arcSize.height / 2f)
        val angle = (start + sweep * animated).toDouble().toRadians()
        val length = arcSize.width / 2f * 0.62f
        drawLine(
            color,
            center,
            androidx.compose.ui.geometry.Offset(
                center.x + (kotlin.math.cos(angle) * length).toFloat(),
                center.y + (kotlin.math.sin(angle) * length).toFloat()
            ),
            strokeWidth = stroke * 0.9f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawCircle(color, radius = stroke * 0.9f, center = center)
    }
}
