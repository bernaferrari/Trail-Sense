@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.kylecorry.trail_sense.tools.astronomy.ui

import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.shared.text.systemString
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseHint
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.LocalAppStrings

import com.kylecorry.trail_sense.shared.views.compose.chartHeight

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kylecorry.andromeda.core.cache.DependencyRegistry
import com.kylecorry.andromeda.sense.location.GpsSensor
import com.kylecorry.luna.concurrency.onDefault
import com.kylecorry.luna.text.capitalizeWords
import com.kylecorry.sol.science.astronomy.SunTimesMode
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Reading
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.ErrorBannerReason
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.declination.DeclinationFactory
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.trail_sense.shared.dialogs.Pickers
import com.kylecorry.trail_sense.shared.icons.trail.*
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.quickactions.ComposeQuickActionButtonView
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.sensors.gps.MockedGPS
import com.kylecorry.trail_sense.shared.text.markdown.MarkdownService
import com.kylecorry.trail_sense.shared.time.atStartOfDay
import com.kylecorry.trail_sense.shared.time.minusDays
import com.kylecorry.trail_sense.shared.time.plusDays
import com.kylecorry.trail_sense.shared.time.systemTimeZone
import com.kylecorry.trail_sense.shared.time.toLocalTime
import com.kylecorry.trail_sense.shared.time.today
import com.kylecorry.trail_sense.shared.views.TrailSenseTheme
import com.kylecorry.trail_sense.shared.views.UserError
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenEffects
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseButton
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseCard
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupPosition
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSize
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.trailSenseGroupShape
import com.kylecorry.trail_sense.tools.astronomy.domain.AstroPositions
import com.kylecorry.trail_sense.tools.astronomy.domain.AstronomyEvent
import com.kylecorry.trail_sense.tools.astronomy.domain.AstronomyService
import com.kylecorry.trail_sense.tools.astronomy.domain.MoonTilt
import com.kylecorry.trail_sense.tools.astronomy.ui.commands.AstroChartData
import com.kylecorry.trail_sense.tools.astronomy.ui.commands.CenteredAstroChartDataProvider
import com.kylecorry.trail_sense.tools.astronomy.ui.commands.DailyAstroChartDataProvider
import com.kylecorry.trail_sense.tools.astronomy.ui.commands.IAstroChartDataProvider
import com.kylecorry.trail_sense.tools.astronomy.ui.items.AstronomyListItem
import com.kylecorry.trail_sense.tools.astronomy.ui.items.AstronomyListItemData
import com.kylecorry.trail_sense.tools.astronomy.ui.items.LunarEclipseListItemProducer
import com.kylecorry.trail_sense.tools.astronomy.ui.items.MeteorShowerListItemProducer
import com.kylecorry.trail_sense.tools.astronomy.ui.items.MoonListItemProducer
import com.kylecorry.trail_sense.tools.astronomy.ui.items.SolarEclipseListItemProducer
import com.kylecorry.trail_sense.tools.astronomy.ui.items.SunListItemProducer
import com.kylecorry.trail_sense.tools.augmented_reality.ui.ARMode
import com.kylecorry.trail_sense.tools.augmented_reality.ui.openAugmentedReality
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCatalog
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import androidx.lifecycle.LifecycleOwner
import com.kylecorry.trail_sense.shared.sensors.gps.CachedLocationGPS
import com.kylecorry.trail_sense.shared.views.LocalErrorBanner
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

@Composable
fun AstronomyToolScreen(
    bindQuickActions: (left: ComposeQuickActionButtonView, right: ComposeQuickActionButtonView, lifecycleOwner: LifecycleOwner) -> Unit,
    modifier: Modifier = Modifier
) {
    val host = AppHost.current()
    val strings = LocalAppStrings.current
    val navigator = LocalNavigator.current
    val effects = LocalScreenEffects.current
    val scope = rememberCoroutineScope()
    // The error banner lives in the platform shell; the screen only reports to it.
    val errorBanner = LocalErrorBanner.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel = viewModel {
        AstronomyViewModel(getAppService<SensorService>(), getAppService<UserPreferences>())
    }
    val prefs = remember { getAppService<UserPreferences>() }
    val formatService = remember { FormatService.getInstance() }
    val markdownService = remember { DependencyRegistry.get<MarkdownService>() }
    // The rows' text, icons and detail dialogs are presentation, so they are produced here from the ViewModel's
    // date, place and declination.
    val producers = remember {
        listOf(
            SunListItemProducer(),
            MoonListItemProducer(),
            MeteorShowerListItemProducer(),
            LunarEclipseListItemProducer(),
            SolarEclipseListItemProducer()
        )
    }

    // The two quick actions in the app bar; the platform shell binds them.
    val leftButton = remember { ComposeQuickActionButtonView() }
    val rightButton = remember { ComposeQuickActionButtonView() }
    DisposableEffect(lifecycleOwner) {
        bindQuickActions(leftButton, rightButton, lifecycleOwner)
        onDispose { }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { viewModel.onPause() }
    }

    LaunchedEffect(viewModel, errorBanner) {
        viewModel.events.collect { event ->
            when (event) {
                AstronomyScreenEvent.LocationNotSet -> errorBanner?.report(
                    UserError(
                        ErrorBannerReason.LocationNotSet,
                        getAppService<AppStrings>().get(Res.string.location_not_set),
                        TrailIcons.Satellite,
                        getAppService<AppStrings>().get(Res.string.set)
                    ) {
                        errorBanner.dismiss(ErrorBannerReason.LocationNotSet)
                        navigator.navigate(Route.CalibrateGps)
                    }
                )

                AstronomyScreenEvent.NoLocation -> errorBanner?.report(
                    UserError(
                        ErrorBannerReason.NoGPS,
                        getAppService<AppStrings>().get(Res.string.location_disabled),
                        TrailIcons.Satellite
                    )
                )
            }
        }
    }

    var astronomyItems by remember { mutableStateOf<List<AstronomyListItem>>(emptyList()) }
    val details = viewModel.details
    LaunchedEffect(details, producers) {
        if (details != null) {
            astronomyItems = onDefault {
                producers.map { it.getListItem(details.date, details.location, details.declination) }
            }.filterNotNull()
        }
    }

    val moonPhase = viewModel.moonPhase
    val moonSize = with(LocalDensity.current) { MoonSize.roundToPx() }
    val moonImage = remember(moonPhase, moonSize) {
        moonPhase?.let {
            MoonPhaseImageMapper()
                .getPhaseImage(it.phaseAngle, moonSize, moonSize, it.tilt, plain = true)
        }
    }

    val countdown = viewModel.countdown
    val title = when (countdown?.kind) {
        SunCountdownKind.UntilSunrise, SunCountdownKind.UntilSunset ->
            countdown.duration?.let { formatService.formatDuration(it) } ?: ""

        SunCountdownKind.UpNoSet -> appString(Res.string.sun_up_no_set)
        SunCountdownKind.DownNoRise -> appString(Res.string.sun_down_no_set)
        null -> ""
    }
    val subtitle = when (countdown?.kind) {
        SunCountdownKind.UntilSunrise -> appString(Res.string.until_sunrise)
        SunCountdownKind.UntilSunset -> appString(Res.string.until_sunset)
        SunCountdownKind.UpNoSet -> appString(Res.string.sun_does_not_set)
        SunCountdownKind.DownNoRise -> appString(Res.string.sun_does_not_rise)
        null -> ""
    }

    val seeker = if (viewModel.isSeeking) {
        val positions = viewModel.seekPositions
        val sunName = appString(Res.string.sun)
        val moonName = appString(Res.string.moon)
        AstronomySeeker(
            time = formatService.formatTime(viewModel.seekTime, includeSeconds = false),
            sunPosition = positions?.let {
                positionText(strings, markdownService, formatService, sunName, it.sunAltitude, it.sunAzimuth)
            } ?: "",
            moonPosition = positions?.let {
                positionText(strings, markdownService, formatService, moonName, it.moonAltitude, it.moonAzimuth)
            } ?: "",
            value = viewModel.seekProgress,
            maxValue = AstronomyViewModel.MAX_SEEK_PROGRESS.toFloat()
        )
    } else {
        null
    }

    val show3d = remember { getAppService<ToolCatalog>().isToolAvailable(ToolIds.AUGMENTED_REALITY) } && seeker == null

    val searchOptions = remember {
        listOf(
            AstronomyEvent.FullMoon,
            AstronomyEvent.NewMoon,
            AstronomyEvent.QuarterMoon,
            AstronomyEvent.MeteorShower,
            AstronomyEvent.LunarEclipse,
            AstronomyEvent.SolarEclipse,
            AstronomyEvent.Supermoon
        )
    }

    AstronomyScreen(
        title = title,
        subtitle = subtitle,
        sunset = countdown?.nextSunset?.let {
            appString(Res.string.next_sunset_time, formatService.formatRelativeDateTime(it, includeSeconds = false))
        },
        quickActions = listOf(leftButton, rightButton),
        astronomyItems = astronomyItems,
        date = formatService.formatRelativeDate(viewModel.displayDate),
        dateActions = AstronomyDateActions(
            onPrevious = { viewModel.changeDate(viewModel.displayDate.minusDays(1)) },
            onNext = { viewModel.changeDate(viewModel.displayDate.plusDays(1)) },
            onPickDate = {
                Pickers.date(host, viewModel.displayDate) {
                    if (it != null) {
                        viewModel.changeDate(it)
                    }
                }
            },
            onToday = { viewModel.changeDate(today()) },
            onSearch = {
                val optionNames = listOf(
                    Res.string.full_moon,
                    Res.string.new_moon,
                    Res.string.quarter_moon,
                    Res.string.meteor_shower,
                    Res.string.lunar_eclipse,
                    Res.string.solar_eclipse,
                    Res.string.supermoon
                ).map { strings.get(it).capitalizeWords() }
                Pickers.item(
                    host,
                    strings.get(Res.string.find_next_occurrence),
                    optionNames,
                    searchOptions.indexOf(viewModel.lastSearch)
                ) {
                    if (it != null) {
                        scope.launch {
                            Alerts.withLoading(host, strings.get(Res.string.loading)) {
                                val found = viewModel.findNextEvent(searchOptions[it])
                                if (!found) {
                                    effects.showMessage(
                                        strings.get(
                                            Res.string.unable_to_find_next_astronomy,
                                            optionNames[it].lowercase()
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ),
        chart = viewModel.chart,
        moonImage = moonImage,
        onChartClicked = viewModel::startSeeking,
        seeker = seeker,
        onSeek = viewModel::seekTo,
        onCloseSeeker = viewModel::stopSeeking,
        show3d = show3d,
        on3d = {
            openAugmentedReality(
                navigator,
                ARMode.Astronomy,
                enableCamera = prefs.astronomy.startCameraIn3DView,
                time = viewModel.arTime()
            )
        },
        modifier = modifier.fillMaxSize()
    )
}

private fun positionText(
    strings: AppStrings,
    markdownService: MarkdownService,
    formatService: FormatService,
    name: String,
    altitude: Float,
    azimuth: Float
): String {
    return markdownService.toMarkdown(
        strings.get(
            Res.string.sun_moon_position_template,
            name,
            formatService.formatDegrees(altitude),
            formatService.formatDegrees(azimuth)
        )
    ).toString()
}

/** The time seeker's text and slider value, shown in place of the bodies while a time is being inspected. */
private data class AstronomySeeker(
    val time: String,
    val sunPosition: String,
    val moonPosition: String,
    val value: Float,
    val maxValue: Float
)

/** What the charted day's header does. */
private class AstronomyDateActions(
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onPickDate: () -> Unit,
    val onToday: () -> Unit,
    val onSearch: () -> Unit
)

internal enum class SunCountdownKind { UntilSunrise, UntilSunset, UpNoSet, DownNoRise }

/** The page's answer: how long until the sun next rises or sets ([duration]), or that it won't today. */
internal data class SunCountdown(
    val kind: SunCountdownKind,
    val duration: Duration? = null,
    val nextSunset: Instant? = null
)

/** The moon's phase and tilt at the time shown, drawn as the chart's moon disc. */
internal data class MoonPhaseSnapshot(val phaseAngle: Float, val tilt: MoonTilt)

/** What the body rows are produced for; [version] changes on every refresh so the rows are produced again. */
internal data class AstronomyDetailsRequest(
    val date: LocalDate,
    val location: Coordinate,
    val declination: Float,
    val version: Int
)

internal sealed interface AstronomyScreenEvent {
    /** The location is mocked but was never set. */
    data object LocationNotSet : AstronomyScreenEvent

    /** Only a cached location is used, and there is none. */
    data object NoLocation : AstronomyScreenEvent
}

/**
 * The astronomy page's state: the charted day, the location, the chart's curves and markers, the sunrise or sunset
 * countdown, the moon's phase and the time seeker. The GPS runs while the page is resumed and the page refreshes
 * every minute.
 */
internal class AstronomyViewModel(
    sensorService: SensorService,
    private val prefs: UserPreferences,
    private val astronomyService: AstronomyService = AstronomyService()
) : ViewModel() {

    private val gps: GpsSensor = sensorService.getGPS()
    private val declination by lazy { DeclinationFactory().getDeclinationStrategy(prefs, gps) }
    private var sunTimesMode: SunTimesMode = prefs.astronomy.sunTimesMode
    private var chartDataProvider: IAstroChartDataProvider = createChartDataProvider()

    private val eventChannel = Channel<AstronomyScreenEvent>(Channel.BUFFERED)
    val events: Flow<AstronomyScreenEvent> = eventChannel.receiveAsFlow()

    var displayDate by mutableStateOf(today())
        private set
    var location by mutableStateOf(Coordinate.zero)
        private set
    var chart by mutableStateOf(AstroChartState())
        private set
    var moonPhase by mutableStateOf<MoonPhaseSnapshot?>(null)
        private set
    var countdown by mutableStateOf<SunCountdown?>(null)
        private set
    var details by mutableStateOf<AstronomyDetailsRequest?>(null)
        private set
    var isSeeking by mutableStateOf(false)
        private set
    var seekTime by mutableStateOf(Clock.System.now())
        private set
    val seekProgress: Float
        get() = chart.fractionAt(seekTime) * MAX_SEEK_PROGRESS
    var seekPositions by mutableStateOf<AstroPositions?>(null)
        private set

    /** The last event searched for, preselected the next time. */
    var lastSearch: AstronomyEvent? = null
        private set

    private var data = AstroChartData(emptyList(), emptyList())
    private var gpsErrorShown = false
    private var refreshJob: Job? = null
    private var tickerJob: Job? = null
    private var detailsVersion = 0

    init {
        refresh()
    }

    fun onResume() {
        // Settings may have changed while another page was open.
        sunTimesMode = prefs.astronomy.sunTimesMode
        chartDataProvider = createChartDataProvider()
        chart = chart.copy(showBands = prefs.astronomy.showAstronomyBands)
        changeDate(today())
        requestLocationUpdate()
        detectAndShowGPSError()
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(REFRESH_INTERVAL)
                refresh()
            }
        }
        refresh()
    }

    fun onPause() {
        gps.stop(this::onLocationUpdate)
        tickerJob?.cancel()
        tickerJob = null
        gpsErrorShown = false
    }

    override fun onCleared() {
        onPause()
    }

    fun changeDate(date: LocalDate) {
        if (date == displayDate) return
        displayDate = date
        refresh()
    }

    /** Finds the next [event] from the charted day and charts it; false when there is none. */
    suspend fun findNextEvent(event: AstronomyEvent): Boolean {
        lastSearch = event
        val currentDate = displayDate
        val nextEvent = onDefault { astronomyService.findNextEvent(event, location, currentDate) }
        changeDate(nextEvent ?: currentDate)
        refresh()
        return nextEvent != null
    }

    /** The time the 3D view opens at: the inspected time, now, or now's time of day on the charted day. */
    fun arTime(): Instant {
        return if (isSeeking) {
            seekTime
        } else if (displayDate == today()) {
            Clock.System.now()
        } else {
            displayDate.atTime(Clock.System.now().toLocalTime()).toInstant(systemTimeZone)
        }
    }

    /** Opens the time seeker at [time] (a tap on the chart), or now when the sun or moon was tapped. */
    fun startSeeking(time: Instant?) {
        if (isSeeking && time == null) {
            return
        }
        isSeeking = true
        seekTime = time ?: Clock.System.now()
        refreshSeekDetails()
    }

    fun seekTo(value: Float) {
        seekTime = chart.timeAt(value / MAX_SEEK_PROGRESS)
        refreshSeekDetails()
    }

    fun stopSeeking() {
        isSeeking = false
        chart = if (displayDate == today()) {
            chart.copy(sunPosition = closest(data.sun), moonPosition = closest(data.moon))
        } else {
            chart.copy(sunPosition = null, moonPosition = null)
        }
    }

    private fun getSunMoonPositions(time: Instant): AstroPositions {
        val moonAltitude = astronomyService.getMoonAltitude(location, time)
        val sunAltitude = astronomyService.getSunAltitude(location, time)

        val declination = if (!prefs.compass.useTrueNorth) declination.getDeclination() else 0f

        val sunAzimuth =
            astronomyService.getSunAzimuth(location, time).withDeclination(-declination).value
        val moonAzimuth =
            astronomyService.getMoonAzimuth(location, time).withDeclination(-declination).value

        return AstroPositions(
            moonAltitude,
            sunAltitude,
            moonAzimuth,
            sunAzimuth
        )
    }

    private fun requestLocationUpdate() {
        location = gps.location
        refresh()
        if (gps.hasValidReading) {
            onLocationUpdate()
        } else {
            gps.start(this::onLocationUpdate)
        }
    }

    private fun onLocationUpdate(): Boolean {
        location = gps.location
        refresh()
        return false
    }

    private fun createChartDataProvider(): IAstroChartDataProvider {
        return if (prefs.astronomy.centerSunAndMoon) {
            CenteredAstroChartDataProvider()
        } else {
            DailyAstroChartDataProvider()
        }
    }

    private suspend fun updateMoon() {
        val date = displayDate
        val time = if (isSeeking) {
            seekTime
        } else if (date == today()) {
            Clock.System.now()
        } else {
            date.atTime(12, 0).toInstant(systemTimeZone)
        }

        val phase = onDefault { astronomyService.getMoonPhase(time) }
        val tilt = onDefault { astronomyService.getMoonTilt(location, time) }
        moonPhase = MoonPhaseSnapshot(phase.phaseAngle, tilt)
    }

    private suspend fun updateChart() {
        val date = displayDate
        val place = location
        val provider = chartDataProvider
        data = onDefault {
            val time = if (date == today()) Clock.System.now() else date.atStartOfDay()
            provider.get(place, time)
        }

        val today = date == today()
        chart = chart.copy(
            startTime = data.sun.firstOrNull()?.time ?: Clock.System.now(),
            sun = data.sun,
            moon = data.moon,
            sunPosition = if (today) closest(data.sun) else null,
            moonPosition = if (today) closest(data.moon) else null
        )
    }

    private fun closest(altitudes: List<Reading<Float>>, time: Instant = Clock.System.now()): Reading<Float>? {
        return altitudes.minByOrNull { (it.time - time).absoluteValue }
    }

    private suspend fun updateDetails() {
        val date = displayDate
        val place = location
        val declination = onDefault {
            if (!prefs.compass.useTrueNorth) declination.getDeclination() else 0f
        }
        details = AstronomyDetailsRequest(date, place, declination, ++detailsVersion)
    }

    private suspend fun updateCountdown() {
        val currentTime = Clock.System.now()
        val place = location
        val mode = sunTimesMode
        val nextSunrise = onDefault { astronomyService.getNextSunrise(place, mode) }
        val nextSunset = onDefault { astronomyService.getNextSunset(place, mode) }

        countdown = if (nextSunrise != null && (nextSunset == null || nextSunrise < nextSunset)) {
            SunCountdown(SunCountdownKind.UntilSunrise, nextSunrise - currentTime, nextSunset)
        } else if (nextSunset != null) {
            SunCountdown(SunCountdownKind.UntilSunset, nextSunset - currentTime, nextSunset)
        } else if (astronomyService.isSunUp(place)) {
            SunCountdown(SunCountdownKind.UpNoSet)
        } else {
            SunCountdown(SunCountdownKind.DownNoRise)
        }
    }

    private fun detectAndShowGPSError() {
        if (gpsErrorShown) {
            return
        }

        if (gps is MockedGPS && prefs.gps.locationOverride == Coordinate.zero) {
            eventChannel.trySend(AstronomyScreenEvent.LocationNotSet)
            gpsErrorShown = true
        } else if (gps is CachedLocationGPS && location == Coordinate.zero) {
            eventChannel.trySend(AstronomyScreenEvent.NoLocation)
            gpsErrorShown = true
        }
    }

    private fun refreshSeekDetails() {
        if (!isSeeking) {
            return
        }
        seekPositions = getSunMoonPositions(seekTime)
        if (data.moon.isNotEmpty() && data.sun.isNotEmpty()) {
            val phase = astronomyService.getMoonPhase(seekTime)
            val tilt = astronomyService.getMoonTilt(location, seekTime)
            moonPhase = MoonPhaseSnapshot(phase.phaseAngle, tilt)
            chart = chart.copy(sunPosition = closest(data.sun, seekTime), moonPosition = closest(data.moon, seekTime))
        }
    }

    private fun refresh() {
        detectAndShowGPSError()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            updateDetails()
            updateChart()
            updateCountdown()
            updateMoon()
            refreshSeekDetails()
        }
    }

    companion object {
        /** The time seeker's steps: one a minute. */
        const val MAX_SEEK_PROGRESS = 60 * 24
        private const val REFRESH_INTERVAL = 60_000L
    }
}

/**
 * The answer on the plain page: the time until the next sunrise or sunset in emphasised type, what it is until
 * underneath, and the two quick actions at its side. No card, no arc: the chart below already shows the sun's place.
 */
@Composable
private fun AstronomyTitle(
    title: String,
    subtitle: String,
    sunset: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrailSenseSpacing.xs)
            .testTag("astronomy_title")
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            autoSize = TextAutoSize.StepBased(24.sp, MaterialTheme.typography.displayMedium.fontSize),
            maxLines = 1
        )
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = TrailSenseSpacing.xxs)
            )
        }
        if (sunset != null) {
            Text(
                text = sunset,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = TrailSenseSpacing.sm).testTag("astronomy_next_sunset")
            )
        }
    }
}

@Composable
private fun AstronomyDetailList(
    items: List<AstronomyListItem>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.testTag("astronomy_detail_list")) {
        Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)) {
            items.forEachIndexed { index, item ->
                AstronomyDetailRow(item, TrailSenseGroupPosition.at(index, items.size))
            }
        }
    }
}

/**
 * One body (the sun, the moon, a meteor shower…): its icon, name and state, then its times as an even strip across
 * the row, so a long phase name never squeezes the times and the times always line up from row to row.
 */
@Composable
private fun AstronomyDetailRow(item: AstronomyListItem, position: TrailSenseGroupPosition) {
    Surface(
        shape = trailSenseGroupShape(position),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(item.onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
                .padding(horizontal = TrailSenseSpacing.lg, vertical = TrailSenseSpacing.lg)
                .testTag("astronomy_detail_title"),
            verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                item.icon?.let { icon ->
                    AstronomyIconChip(
                        icon = rememberAstronomyIconPainter(icon),
                        tint = icon.tint?.let { Color(it) } ?: Color.Unspecified,
                        rotation = icon.rotation,
                        isPhase = icon.bitmap != null
                    )
                    Spacer(Modifier.size(TrailSenseSpacing.md))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    item.subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (item.data.isNotEmpty()) AstronomyDataRow(item.data)
        }
    }
}

@Composable
private fun rememberAstronomyIconPainter(icon: com.kylecorry.trail_sense.tools.astronomy.ui.items.AstronomyListIcon): Painter {
    val bitmap = icon.bitmap
    return if (bitmap != null) {
        remember(bitmap) { BitmapPainter(bitmap) }
    } else {
        rememberVectorPainter(requireNotNull(icon.vector))
    }
}

@Composable
private fun AstronomyIconChip(
    icon: Painter,
    tint: Color,
    rotation: Float,
    isPhase: Boolean = false
) {
    val shadow = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        shape = TrailSenseShape.iconShape,
        color = primary.copy(alpha = 0.12f),
        contentColor = primary,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isPhase) {
                // A drawn phase (the moon) keeps its shape: a clean disc, the lit part pale and the shadow a quiet
                // tone with a hairline rim, so tonight's phase reads even as a thin crescent.
                Box(
                    Modifier
                        .size(26.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.CircleShape)
                ) {
                    androidx.compose.foundation.Image(
                        painter = icon,
                        contentDescription = null,
                        colorFilter = remember(shadow) {
                            androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                                androidx.compose.ui.graphics.ColorMatrix(moonPhaseColorMatrix(shadow, MoonLit))
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(rotation)
                    )
                }
            } else {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = if (tint == Color.Unspecified) primary else tint,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(rotation)
                )
            }
        }
    }
}

@Composable
private fun AstronomyDataRow(data: List<AstronomyListItemData>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.md),
        verticalAlignment = Alignment.Top
    ) {
        data.forEach {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("astronomy_detail_data"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = it.value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                it.label?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun AstronomyScreen(
    title: String,
    subtitle: String,
    sunset: String?,
    quickActions: List<ComposeQuickActionButtonView>,
    astronomyItems: List<AstronomyListItem>,
    date: String,
    dateActions: AstronomyDateActions,
    chart: AstroChartState,
    moonImage: ImageBitmap?,
    onChartClicked: (Instant?) -> Unit,
    seeker: AstronomySeeker?,
    onSeek: (Float) -> Unit,
    onCloseSeeker: () -> Unit,
    show3d: Boolean,
    on3d: () -> Unit,
    modifier: Modifier = Modifier
) {
    // One question: how long until the light changes? The countdown to sunrise or sunset answers it; the day's chart
    // and the bodies' times sit under it as quiet evidence.
    TrailSensePage(
        title = appString(Res.string.astronomy),
        modifier = modifier,
        actions = {
            // The user's quick actions, quiet like any app-bar action.
            quickActions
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
        item(key = "title") {
            AstronomyTitle(title, subtitle, sunset)
        }

        // The sun's rise, noon and set sit right under the countdown, so the answer and its evidence share one
        // glance; the chart and the other bodies follow.
        val sun = astronomyItems.firstOrNull { it.id == SUN_ITEM_ID }
        val others = astronomyItems.filter { it.id != SUN_ITEM_ID }
        if (sun != null && seeker == null) {
            item(key = "sun") {
                Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)) {
                    AstronomyDetailRow(sun, TrailSenseGroupPosition.Single)
                    TrailSenseHint("cache_tap_sun_moon_shown", appString(Res.string.tap_sun_moon_hint))
                }
            }
        }

        // The day being charted heads the chart, straight on the page.
        item(key = "day") {
            Column {
                AstronomyDateHeader(
                    date = date,
                    searchEnabled = true,
                    onPrevious = dateActions.onPrevious,
                    onNext = dateActions.onNext,
                    onPickDate = dateActions.onPickDate,
                    onCalendarLongPress = dateActions.onToday,
                    onSearch = dateActions.onSearch
                )
                AstroChart(
                    state = chart,
                    moonImage = moonImage,
                    onChartClicked = onChartClicked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight())
                        .testTag("sunMoonChart")
                )
                if (seeker != null) {
                    Spacer(Modifier.height(TrailSenseSpacing.lg))
                    AstronomyTimeSeekerCard(seeker, onSeek, onCloseSeeker)
                }
            }
        }

        if (seeker == null) {
            item(key = "bodies") {
                AstronomyDetailList(
                    items = others,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (show3d) {
                item(key = "3d") {
                    // A way in, not the point of the page: tonal, with the AR icon. The page has no primary fill.
                    TrailSenseButton(
                        text = appString(Res.string.view_in_3d),
                        onClick = on3d,
                        icon = TrailIcons.Camera,
                        style = com.kylecorry.trail_sense.shared.views.compose.TrailSenseButtonStyle.Tonal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_3d")
                    )
                }
            }
        }
    }
}

/** The sun's row id (see SunListItemProducer); it leads the page under the countdown. */
private const val SUN_ITEM_ID = 1L

@Composable
private fun AstronomyTimeSeekerCard(
    seeker: AstronomySeeker,
    onSeek: (Float) -> Unit,
    onClose: () -> Unit
) {
    val requester = remember { BringIntoViewRequester() }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(placed) {
        if (placed) requester.bringIntoView()
    }

    TrailSenseCard(
        modifier = Modifier.bringIntoViewRequester(requester).onPlaced { placed = true },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(TrailSenseShape.groupOuter)
    ) {
        AstronomyTimeSeekerDetails(seeker, onClose)
        Slider(
            value = seeker.value,
            onValueChange = onSeek,
            valueRange = 0f..seeker.maxValue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = TrailSenseSpacing.md)
                .testTag("time_seeker")
        )
    }
}

@Composable
private fun AstronomyTimeSeekerDetails(seeker: AstronomySeeker, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = seeker.time,
                modifier = Modifier.align(Alignment.Center).testTag("seeker_time"),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(TrailSenseSize.minimumTouchTarget)
            ) {
                Icon(
                    imageVector = TrailIcons.Cancel,
                    contentDescription = systemString(SystemString.Cancel),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = TrailSenseSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.lg)
        ) {
            AstronomyPositionText(
                text = seeker.sunPosition,
                modifier = Modifier.weight(1f).testTag("seeker_sun_position")
            )
            AstronomyPositionText(
                text = seeker.moonPosition,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AstronomyHostPreview() {
    TrailSenseTheme {
        AstronomyScreen(
            title = "",
            subtitle = "",
            sunset = null,
            quickActions = emptyList(),
            astronomyItems = emptyList(),
            date = "",
            dateActions = AstronomyDateActions({}, {}, {}, {}, {}),
            chart = AstroChartState(),
            moonImage = null,
            onChartClicked = {},
            seeker = null,
            onSeek = {},
            onCloseSeeker = {},
            show3d = true,
            on3d = {}
        )
    }
}

@Composable
private fun AstronomyPositionText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontFeatureSettings = "tnum"
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * The charted day, like Tides and Climate: the date on the left (tap to pick one, long-press for today), then search
 * when it applies and the previous / next arrows on the right.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AstronomyDateHeader(
    date: String,
    searchEnabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPickDate: () -> Unit,
    onCalendarLongPress: () -> Unit,
    onSearch: () -> Unit
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = TrailSenseSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(TrailSenseShape.groupOuter))
                .combinedClickable(
                    onClickLabel = appString(Res.string.date),
                    onLongClickLabel = appString(Res.string.today),
                    onClick = onPickDate,
                    onLongClick = onCalendarLongPress
                )
                .padding(horizontal = TrailSenseSpacing.lg)
                .testTag("date_btn"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                date,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("date")
            )
            Icon(
                TrailIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = variant,
                modifier = Modifier
                    .padding(start = TrailSenseSpacing.xs)
                    .size(20.dp)
                    .rotate(90f)
            )
        }
        if (searchEnabled) {
            IconButton(
                onClick = onSearch,
                modifier = Modifier.testTag("search_btn")
            ) {
                Icon(TrailIcons.Search, contentDescription = appString(Res.string.search), tint = variant)
            }
        }
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.testTag("prev_date")
        ) {
            Icon(
                TrailIcons.KeyboardArrowRight,
                contentDescription = appString(Res.string.previous),
                tint = variant,
                modifier = Modifier.rotate(180f)
            )
        }
        IconButton(
            onClick = onNext,
            modifier = Modifier.testTag("next_date")
        ) {
            Icon(TrailIcons.KeyboardArrowRight, contentDescription = appString(Res.string.next), tint = variant)
        }
    }
}
