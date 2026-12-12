@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

@file:Suppress("FunctionNaming")

package com.kylecorry.trail_sense.tools.tides.ui

import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.shared.text.systemString
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.dialogs.Pickers
import com.kylecorry.trail_sense.shared.text.AppStrings

import com.kylecorry.trail_sense.tools.tides.domain.waterlevel.TideHarmonicsSource

import com.kylecorry.trail_sense.shared.views.compose.AppHost
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kylecorry.luna.concurrency.onDefault
import com.kylecorry.sol.science.oceanography.Tide
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.trail_sense.shared.dialogs.CoroutineAlerts
import com.kylecorry.trail_sense.shared.icons.trail.*
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.navigation.rememberSystemBack
import com.kylecorry.trail_sense.shared.sensors.ILocationSubsystem
import com.kylecorry.trail_sense.shared.time.minusDays
import com.kylecorry.trail_sense.shared.time.plusDays
import com.kylecorry.trail_sense.shared.time.toLocalDate
import com.kylecorry.trail_sense.shared.time.toLocalTime
import com.kylecorry.trail_sense.shared.time.today
import com.kylecorry.trail_sense.shared.views.TrailSenseTheme
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartFrame
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartGutter
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseChartInset
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseEmptyState
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupPosition
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseRowGroup
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSize
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.trailSenseAreaUnder
import com.kylecorry.trail_sense.shared.views.compose.trailSenseSmoothPath
import com.kylecorry.trail_sense.tools.tides.domain.TideService
import com.kylecorry.trail_sense.tools.tides.domain.TideTable
import com.kylecorry.trail_sense.tools.tides.domain.commands.CurrentTideCommand
import com.kylecorry.trail_sense.tools.tides.domain.commands.DailyTideCommand
import com.kylecorry.trail_sense.tools.tides.domain.commands.LoadTideTableCommand
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

@Composable
fun TidesToolScreen() {
    val navigator = LocalNavigator.current
    val viewModel = viewModel {
        TidesViewModel(
            tideService = TideService(getAppService<TideHarmonicsSource>()),
            loadTable = LoadTideTableCommand()::execute,
            locationSubsystem = getAppService<ILocationSubsystem>()
        )
    }
    val formatService = remember { FormatService.getInstance() }
    val units = remember { getAppService<UserPreferences>().baseDistanceUnits }
    val tideFormatter = remember { TideFormatter() }
    val dispatcher = rememberSystemBack()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(viewModel, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (viewModel.needsTable) {
                        viewModel.resetDisplayDate()
                        ShowTideDisclaimerCommand(AppHost.current(), navigator) {
                            viewModel.loadTideTable()
                        }.execute()
                    } else {
                        viewModel.startCurrentRefresh()
                    }
                }

                Lifecycle.Event.ON_PAUSE -> viewModel.stop()
                Lifecycle.Event.ON_DESTROY -> viewModel.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stop()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.noTides.collect {
            val cancelled = CoroutineAlerts.dialog(AppHost.current(),
                getAppService<AppStrings>().get(Res.string.no_tides),
                getAppService<AppStrings>().get(Res.string.calibrate_new_tide)
            )
            if (!cancelled) {
                navigator.navigate(Route.TideList)
            }
        }
    }

    val current = viewModel.current
    val nextTide = viewModel.nextTide
    val table = viewModel.table

    val title = if (current == null) {
        "--"
    } else {
        val name = tideFormatter.getTideTypeName(current.type)
        val currentWaterLevel = current.waterLevel
        val waterLevel = if (currentWaterLevel != null) {
            val height = Distance.meters(currentWaterLevel).convertTo(units)
            " (${formatService.formatDistance(height, 2, true)})"
        } else {
            ""
        }
        name + waterLevel
    }

    // Where the estimate comes from, said plainly: the built-in model for where you are ("Nearby" in the tide table
    // list), or the table you picked by name. Empty until the tide is known, so loading never shows a bare "Nearby".
    val subtitle = when {
        table == null || current == null -> ""
        table.isAutomaticNearbyTide -> appString(Res.string.tides_source_nearby)
        else -> appString(Res.string.tides_source_table,
            table.name
                ?: table.location?.let { formatService.formatLocation(it) }
                ?: systemString(SystemString.Untitled)
        )
    }

    // The verdict: which way the water is going and until when ("Falling until 12:45 PM"). The next turn is implied
    // by the direction, so a "Low" tide that is still falling never reads as "Next: Low".
    val nextTideText = nextTide?.let { tide ->
        val time = formatService.formatTime(tide.time.toLocalTime(), includeSeconds = false)
        when (current?.rising) {
            true -> appString(Res.string.tides_rising_until, time)
            false -> appString(Res.string.tides_falling_until, time)
            null -> appString(Res.string.tides_next_tide,
                appString(if (tide.isHigh) Res.string.high_tide else Res.string.low_tide),
                time
            )
        }
    }

    // The time until the water turns, like "2h 14m".
    val timeUntilNextTide = viewModel.timeUntilNextTide?.takeIf { !it.isNegative() }?.let {
        formatService.formatDuration(it)
    }

    TidesScreen(
        title = title,
        subtitle = subtitle,
        isRising = current?.rising,
        nextTide = nextTideText,
        timeUntilNextTide = timeUntilNextTide,
        nextTideIsHigh = nextTide?.isHigh,
        levelFraction = viewModel.levelFraction,
        turnRemaining = viewModel.turnRemaining,
        isLoading = viewModel.isLoading,
        estimateUnavailable = current == null && !viewModel.isLoading,
        displayDate = viewModel.displayDate,
        daily = viewModel.daily,
        tides = viewModel.getDisplayTides(),
        onDateChange = viewModel::onDisplayDateSelected,
        onOpenTideList = {
            viewModel.clearTable()
            navigator.navigate(Route.TideList)
        },
        onBack = { dispatcher?.invoke() }
    )
}

/**
 * The tide estimate's state: plain Kotlin over the tide service, the table loader and the location subsystem. It
 * loads the chosen table, keeps the current tide fresh each minute while shown, and reports [noTides] when there is
 * no table to estimate from.
 */
internal class TidesViewModel(
    private val tideService: TideService,
    private val loadTable: suspend () -> TideTable?,
    private val locationSubsystem: ILocationSubsystem
) : ViewModel() {

    private val currentTideCommand = CurrentTideCommand(tideService)
    private val dailyTideCommand = DailyTideCommand(tideService)

    var table by mutableStateOf<TideTable?>(null)
        private set
    var current by mutableStateOf<CurrentTideData?>(null)
        private set
    var daily by mutableStateOf<DailyTideData?>(null)
        private set
    var displayDate by mutableStateOf(today())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var nextTide by mutableStateOf<Tide?>(null)
        private set
    /** How far the water is between today's lowest (0) and highest (1) levels right now. */
    var levelFraction by mutableStateOf<Float?>(null)
        private set
    var timeUntilNextTide by mutableStateOf<Duration?>(null)
        private set
    /** How much of the way from the last turn to the next one is still to go (1 just after a turn, 0 at it). */
    var turnRemaining by mutableStateOf<Float?>(null)
        private set

    private val _noTides = Channel<Unit>(Channel.CONFLATED)
    /** One event each time a load finds no tide table. */
    val noTides: Flow<Unit> = _noTides.receiveAsFlow()

    private var currentTideJob: Job? = null
    private var dailyTideJob: Job? = null
    private var currentRefreshJob: Job? = null

    /** True until a table is loaded, and again after the person leaves to pick another. */
    val needsTable: Boolean
        get() = table == null

    fun resetDisplayDate() {
        displayDate = today()
    }

    fun stop() {
        currentTideJob?.cancel()
        dailyTideJob?.cancel()
        currentRefreshJob?.cancel()
    }

    fun clearTable() {
        table = null
    }

    fun onDisplayDateSelected(date: LocalDate) {
        displayDate = date
        daily = null
        if (current != null) updateDailyTide()
    }

    fun loadTideTable() {
        isLoading = true
        daily = null
        current = null
        nextTide = null
        levelFraction = null
        timeUntilNextTide = null
        turnRemaining = null

        viewModelScope.launch {
            val updatedTable = loadTable()
            table = updatedTable

            if (updatedTable == null) {
                isLoading = false
                _noTides.send(Unit)
                return@launch
            }

            startCurrentRefresh()

            // The nearby tide follows the user. A stale location is refreshed after the tide is shown from the last
            // known one, since a GPS fix can take up to its 30 second timeout and the page would wait on it.
            if (updatedTable.isAutomaticNearbyTide && locationSubsystem.locationAge > 30.minutes) {
                locationSubsystem.updateLocation()
                // The table can depend on where the user is, so it is loaded again for the new location
                val refreshed = loadTable()
                if (table === updatedTable && refreshed != null) {
                    table = refreshed
                    dailyTideJob?.cancel()
                    daily = null
                    updateCurrentTide()
                }
            }
        }
    }

    private fun updateDailyTide() {
        val currentTable = table ?: return
        val date = displayDate
        dailyTideJob?.cancel()
        dailyTideJob = viewModelScope.launch {
            daily = dailyTideCommand.execute(currentTable, date)
        }
    }

    private fun updateCurrentTide() {
        val currentTable = table ?: return
        currentTideJob?.cancel()
        currentTideJob = viewModelScope.launch {
            current = currentTideCommand.execute(currentTable)
            isLoading = false
            if (current == null) {
                dailyTideJob?.cancel()
                daily = null
                nextTide = null
                timeUntilNextTide = null
                turnRemaining = null
                levelFraction = null
                return@launch
            }
            if (daily == null) updateDailyTide()
            val next = getNextTide(currentTable)
            val previous = getPreviousTide(currentTable)
            val now = Clock.System.now()
            nextTide = next
            timeUntilNextTide = next?.let { (it.time - now) }
            turnRemaining = if (next != null && previous != null) {
                val total = (next.time - previous.time).inWholeMilliseconds.toFloat()
                val left = (next.time - now).inWholeMilliseconds.toFloat()
                if (total > 0f) (left / total).coerceIn(0f, 1f) else null
            } else {
                null
            }
            levelFraction = getLevelFraction(currentTable)
        }
    }

    fun startCurrentRefresh() {
        currentRefreshJob?.cancel()
        currentRefreshJob = viewModelScope.launch {
            while (isActive) {
                updateCurrentTide()
                delay(1.minutes.inWholeMilliseconds)
            }
        }
    }

    fun getDisplayTides(): List<Tide> {
        val currentDaily = daily ?: return emptyList()
        val currentTable = table
        return currentDaily.tides.map {
            val matchingTide = currentTable?.tides?.firstOrNull { tide ->
                (it.time - tide.time).absoluteValue < 2.minutes
            }

            it.copy(height = matchingTide?.height)
        }
    }

    /** The first high or low after now, looking into tomorrow when today's are past. */
    private suspend fun getNextTide(table: TideTable): Tide? = onDefault {
        val now = Clock.System.now()
        val today = now.toLocalDate()
        listOf(today, today.plusDays(1)).firstNotNullOfOrNull { date ->
            tideService.getTides(table, date).firstOrNull { it.time > now }
        }
    }

    /** The last high or low before now, looking into yesterday when none has passed today. */
    private suspend fun getPreviousTide(table: TideTable): Tide? = onDefault {
        val now = Clock.System.now()
        val today = now.toLocalDate()
        listOf(today, today.minusDays(1)).firstNotNullOfOrNull { date ->
            tideService.getTides(table, date).lastOrNull { it.time <= now }
        }
    }

    /** Where the water is now within today's range, from the day's estimated levels. */
    private suspend fun getLevelFraction(table: TideTable): Float? {
        val today = dailyTideCommand.execute(table, today())
        val now = Clock.System.now()
        val reading = today.waterLevels.minByOrNull { (it.time - now).absoluteValue } ?: return null
        val range = today.waterLevelRange.end - today.waterLevelRange.start
        if (range <= 0f) return null
        return ((reading.value - today.waterLevelRange.start) / range).coerceIn(0f, 1f)
    }
}

/**
 * Tides answers one question: what is the water doing now? Like the boil timer, the object is the thing itself: a
 * well of water at its level in today's range, the time until it turns inside it, and a ring that runs down to the
 * turn. Under it one verdict line ("Rising until 3:42 PM") and where the estimate comes from. Then the day: the date
 * with its arrows, the water level chart, and that day's highs and lows. Until the first estimate the well only waits.
 */
@Composable
private fun TidesScreen(
    title: String,
    subtitle: String,
    isRising: Boolean?,
    nextTide: String?,
    timeUntilNextTide: String?,
    nextTideIsHigh: Boolean?,
    levelFraction: Float?,
    turnRemaining: Float?,
    isLoading: Boolean,
    estimateUnavailable: Boolean = false,
    displayDate: LocalDate,
    daily: DailyTideData?,
    tides: List<Tide>,
    onDateChange: (LocalDate) -> Unit,
    onOpenTideList: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    TrailSensePage(
        title = appString(Res.string.tides),
        onBack = onBack,
        backLabel = appString(Res.string.back),
        modifier = modifier,
        actions = {
            IconButton(onClick = onOpenTideList, modifier = Modifier.testTag("tide_table_btn")) {
                Icon(
                    painter = rememberVectorPainter(TrailIcons.TideTable),
                    contentDescription = appString(Res.string.tide_table)
                )
            }
        }
    ) {
        if (estimateUnavailable) {
            item(key = "unavailable") {
                TrailSenseEmptyState(
                    icon = TrailIcons.TideTable,
                    title = appString(Res.string.tide_estimate_unavailable),
                    actionLabel = appString(Res.string.choose_tide_table),
                    onAction = onOpenTideList
                )
            }
            return@TrailSensePage
        }
        item(key = "hero") {
            TideHero(
                title = title,
                subtitle = subtitle,
                isRising = isRising,
                nextTide = nextTide,
                timeUntilNextTide = timeUntilNextTide,
                nextTideIsHigh = nextTideIsHigh,
                levelFraction = levelFraction,
                turnRemaining = turnRemaining,
                waiting = isLoading
            )
        }

        // Keep the date controls and chart bounds still as a different day loads.
        if (!isLoading) {
            item(key = "day") {
                Column {
                    TideDayHeader(
                        date = displayDate,
                        onDateChange = onDateChange,
                        modifier = Modifier.padding(bottom = TrailSenseSpacing.sm)
                    )
                    TideChartView(daily = daily, displayDate = displayDate)
                }
            }
        }
        if (daily != null) {
            item(key = "events") {
                Column {
                    TrailSenseRowGroup(modifier = Modifier.testTag("tide_list")) {
                        if (tides.isEmpty()) {
                            row { position ->
                                TidesGroupRow(position = position) {
                                    Text(
                                        text = appString(Res.string.no_tides),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        tides.forEach { tide ->
                            row { position -> TideRow(tide = tide, position = position) }
                        }
                    }
                    Text(
                        text = appString(Res.string.disclaimer_estimated_tide),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = TrailSenseSpacing.lg,
                                end = TrailSenseSpacing.lg,
                                top = TrailSenseSpacing.sm
                            )
                            .testTag("tide_disclaimer"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * The tide now: the well, then the verdict (which way the water goes, and until when) and the table it comes from.
 * While waiting: the well's ring spins, the line says it is reading the tides, and no table is named yet.
 */
@Composable
private fun TideHero(
    title: String,
    subtitle: String,
    isRising: Boolean?,
    nextTide: String?,
    timeUntilNextTide: String?,
    nextTideIsHigh: Boolean?,
    levelFraction: Float?,
    turnRemaining: Float?,
    waiting: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .testTag("tide_title"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TideGauge(
            fraction = levelFraction,
            turnRemaining = turnRemaining,
            isRising = isRising,
            waiting = waiting,
            label = if (!waiting && timeUntilNextTide != null) {
                appString(if (nextTideIsHigh == true) Res.string.tides_until_high else Res.string.tides_until_low)
            } else {
                null
            },
            // No turn within two days: the tide now is the answer.
            value = if (waiting) null else timeUntilNextTide ?: title
        )
        Text(
            text = if (waiting) appString(Res.string.sky_tides_loading) else nextTide ?: title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = scheme.onSurface,
            modifier = Modifier.padding(
                top = TrailSenseSpacing.lg,
                start = TrailSenseSpacing.lg,
                end = TrailSenseSpacing.lg
            )
        )
        if (!waiting && subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = TrailSenseSpacing.xs, start = TrailSenseSpacing.lg, end = TrailSenseSpacing.lg)
                    .testTag("tide_source")
            )
        }
    }
}

/** Tap the date to pick one, long-press it for today. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TideDayHeader(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val formatter = remember { FormatService.getInstance() }
    val dateLabel = appString(Res.string.date)
    val todayLabel = appString(Res.string.today)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = TrailSenseSize.minimumTouchTarget)
                .clip(RoundedCornerShape(TrailSenseShape.groupOuter))
                .combinedClickable(
                    onClickLabel = dateLabel,
                    onLongClickLabel = todayLabel,
                    role = Role.Button,
                    onClick = {
                        Pickers.date(AppHost.current(), date) {
                            if (it != null) {
                                onDateChange(it)
                            }
                        }
                    },
                    onLongClick = { onDateChange(today()) }
                )
                .padding(horizontal = TrailSenseSpacing.lg)
                .testTag("date_btn"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatter.formatRelativeDate(date),
                modifier = Modifier.testTag("tide_list_date"),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                painter = rememberVectorPainter(TrailIcons.KeyboardArrowRight),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = TrailSenseSpacing.xs)
                    .size(20.dp)
                    .rotate(90f)
            )
        }
        TideDayButton(previous = true) { onDateChange(date.minusDays(1)) }
        TideDayButton(previous = false) { onDateChange(date.plusDays(1)) }
    }
}

@Composable
private fun TideDayButton(previous: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(if (previous) "prev_date" else "next_date")
    ) {
        Icon(
            painter = rememberVectorPainter(TrailIcons.KeyboardArrowRight),
            contentDescription = appString(if (previous) Res.string.previous else Res.string.next),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (previous) 180f else 0f)
        )
    }
}

/** Hours marked on the chart's time axis. */
private val chartAxisHours = listOf(0, 6, 12, 18, 24)

/**
 * The day's water in the chart frame: High / Low in the gutter, the level as one smooth primary line, the day's
 * highs and lows as small hollow marks (their times are in the list below), and now as the "now" dot.
 */
@Composable
private fun TideChartView(
    daily: DailyTideData?,
    displayDate: LocalDate,
    modifier: Modifier = Modifier
) {
    val formatter = remember { FormatService.getInstance() }
    val dailyData = daily
    val levelColor = MaterialTheme.colorScheme.primary
    val nowColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val ringColor = MaterialTheme.colorScheme.background
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisLabels = remember(formatter) {
        chartAxisHours.map { hour ->
            formatter.formatTime(LocalTime(hour % 24, 0), includeSeconds = false, includeMinutes = false)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .testTag("chart"),
            contentAlignment = Alignment.Center
        ) {
            TrailSenseChartFrame(
                yLabels = listOf(appString(Res.string.high), appString(Res.string.low)),
                modifier = Modifier.fillMaxSize()
            ) {
                if (dailyData == null || dailyData.waterLevels.isEmpty()) {
                    if (dailyData == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp))
                    } else {
                        Text(
                            text = appString(Res.string.no_data),
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    return@TrailSenseChartFrame
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val startTime = dailyData.waterLevels.firstOrNull()?.time ?: kotlin.time.Clock.System.now()
                    val totalRange = dailyData.waterLevelRange.end - dailyData.waterLevelRange.start
                    val rangeDelta = (totalRange * 0.1f).coerceAtLeast(0.1f)
                    val minimum = dailyData.waterLevelRange.start - rangeDelta
                    val maximum = dailyData.waterLevelRange.end + rangeDelta
                    val valueRange = (maximum - minimum).takeIf { it > 0f } ?: 1f
                    val inset = TrailSenseChartInset.toPx()
                    val plotWidth = size.width - 2 * inset
                    val plotHeight = size.height - 2 * inset

                    fun x(time: kotlin.time.Instant): Float {
                        val hours = (time - startTime).inWholeMilliseconds / 3_600_000f
                        return inset + (hours / 24f).coerceIn(0f, 1f) * plotWidth
                    }

                    fun y(value: Float): Float {
                        val normalized = ((value - minimum) / valueRange).coerceIn(0f, 1f)
                        return inset + plotHeight - normalized * plotHeight
                    }

                    val points = dailyData.waterLevels.map { Offset(x(it.time), y(it.value)) }
                    val line = trailSenseSmoothPath(points)
                    drawPath(
                        trailSenseAreaUnder(line, points.first().x, points.last().x, size.height),
                        levelColor.copy(alpha = 0.1f)
                    )
                    drawPath(
                        line,
                        levelColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val currentLevel = dailyData.waterLevels.minByOrNull {
                        (it.time - (kotlin.time.Clock.System.now())).absoluteValue
                    }?.takeIf { displayDate == today() }
                    val nowCenter = currentLevel?.let { Offset(x(it.time), y(it.value)) }

                    // Now is a thin line across the plot (the family's inspect marker), not a haloed dot.
                    if (nowCenter != null) {
                        drawLine(
                            color = nowColor,
                            start = Offset(nowCenter.x, 0f),
                            end = Offset(nowCenter.x, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // A high or low right under now's small dot is left out, so now never looks like two dots.
                    val clearance = 8.dp.toPx()
                    dailyData.tides.forEach { tide ->
                        val reading = dailyData.waterLevels.minByOrNull {
                            (it.time - tide.time).absoluteValue
                        } ?: return@forEach
                        val center = Offset(x(reading.time), y(reading.value))
                        if (nowCenter != null && (center - nowCenter).getDistance() < clearance) return@forEach
                        drawCircle(color = ringColor, radius = 4.dp.toPx(), center = center)
                        drawCircle(
                            color = levelColor,
                            radius = 4.dp.toPx(),
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    if (nowCenter != null) {
                        drawCircle(color = ringColor, radius = 7.dp.toPx(), center = nowCenter)
                        drawCircle(color = levelColor, radius = 5.dp.toPx(), center = nowCenter)
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = TrailSenseChartGutter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            axisLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * One high or low: the family's 40 dp rounded well (12 % primary) with its arrow, the tide and its measured height,
 * and the time as the one trailing element. A tide that has already passed steps back in colour.
 */
@Composable
private fun TideRow(
    tide: Tide,
    position: TrailSenseGroupPosition
) {
    val formatter = remember { FormatService.getInstance() }
    val units = remember { getAppService<UserPreferences>().baseDistanceUnits }
    val height = tide.height
    val scheme = MaterialTheme.colorScheme
    val isPast = tide.time < Clock.System.now()
    val accent = if (isPast) scheme.onSurfaceVariant else scheme.primary

    TidesGroupRow(
        position = position,
        onClick = if (height == null) {
            {
                Alerts.dialog(AppHost.current(),
                    getAppService<AppStrings>().get(Res.string.disclaimer_estimated_tide_title),
                    getAppService<AppStrings>().get(Res.string.disclaimer_estimated_tide),
                    cancelText = null
                )
            }
        } else {
            null
        },
        leading = {
            Surface(
                shape = TrailSenseShape.iconShape,
                color = accent.copy(alpha = 0.12f),
                contentColor = accent,
                modifier = Modifier
                    .padding(start = TrailSenseSpacing.sm)
                    .size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = rememberVectorPainter(if (tide.isHigh) TrailIcons.ArrowUp else TrailIcons.ArrowDown),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        trailing = {
            Text(
                text = formatter.formatTime(tide.time.toLocalTime(), includeSeconds = false),
                modifier = Modifier.padding(end = TrailSenseSpacing.md),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (isPast) scheme.onSurfaceVariant else scheme.onSurface
            )
        }
    ) {
        Text(
            text = appString(if (tide.isHigh) Res.string.high_tide else Res.string.low_tide),
            modifier = Modifier.testTag("tide_event_title"),
            style = MaterialTheme.typography.titleMedium,
            color = if (isPast) scheme.onSurfaceVariant else scheme.onSurface
        )
        // A measured height when the table has one; estimated tides say so once, in the footer below.
        if (height != null) {
            Text(
                text = formatter.formatDistance(Distance.meters(height).convertTo(units), 2, true),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TidesScreenPreview() {
    TrailSenseTheme {
        TidesScreen(
            title = "High (1.20 ft)",
            subtitle = "Harbor",
            isRising = true,
            nextTide = "Rising until 3:42 PM",
            timeUntilNextTide = "2h 14m",
            nextTideIsHigh = true,
            levelFraction = 0.6f,
            turnRemaining = 0.4f,
            isLoading = false,
            displayDate = today(),
            daily = null,
            tides = emptyList(),
            onDateChange = {},
            onOpenTideList = {}
        )
    }
}
