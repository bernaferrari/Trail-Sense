package com.kylecorry.trail_sense.ios

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.window.ComposeUIViewController
import com.kylecorry.andromeda.device.DeviceSensors
import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.andromeda.device.SensorAccuracy
import com.kylecorry.andromeda.files.appFiles
import com.kylecorry.andromeda.permissions.AppPermission
import com.kylecorry.andromeda.permissions.PermissionStatus
import com.kylecorry.andromeda.permissions.permissionAccess
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.main.BacktrackActions
import com.kylecorry.trail_sense.main.SharedApp
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.main.persistence.iosAppDatabase
import com.kylecorry.trail_sense.main.registerSharedApp
import com.kylecorry.trail_sense.settings.backup.FilePortableBackup
import com.kylecorry.trail_sense.shared.DistanceUtils.toRelativeDistance
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.Units
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.backtrack
import com.kylecorry.trail_sense.shared.generated.resources.my_location
import com.kylecorry.trail_sense.shared.generated.resources.sunrise
import com.kylecorry.trail_sense.shared.generated.resources.sunset
import com.kylecorry.trail_sense.shared.generated.resources.water_boil_timer_done_title
import com.kylecorry.trail_sense.shared.images.ComposeBundledImages
import com.kylecorry.trail_sense.shared.images.IosAppImages
import com.kylecorry.trail_sense.shared.sensors.currentDeviceFix
import com.kylecorry.trail_sense.shared.sensors.gps.GPSLocationSource
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.IosPlatformFormats
import com.kylecorry.trail_sense.shared.text.loadIosAppStrings
import com.kylecorry.trail_sense.tools.astronomy.AstronomyBroadcasts
import com.kylecorry.trail_sense.tools.astronomy.ui.ScheduledSunAlerts
import com.kylecorry.trail_sense.tools.turn_back.infrastructure.TurnBackPreferences
import com.kylecorry.trail_sense.tools.beacons.domain.Beacon
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.IBeaconService
import com.kylecorry.trail_sense.tools.navigation.ui.LocalLinearCompassAvailable
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.SharedMapFiles
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.diskOfflineMapStorage
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.openNativeMapPdf
import com.kylecorry.trail_sense.tools.paths.PathsToolServices
import com.kylecorry.trail_sense.tools.paths.domain.BacktrackRecorder
import com.kylecorry.trail_sense.tools.paths.infrastructure.LocationBacktrackService
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WaterBoilCountdown
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCatalog
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceDiscoverySession
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.CoreMotion.CMMotionManager
import platform.CoreMotion.CMPedometer
import platform.UIKit.UIViewController

interface IosBacktrackActivity {
    fun start()
    fun update(distance: String, elevation: String?)
    fun end()
}

private suspend fun locateDevice(): LocationReading? =
    currentDeviceFix(DeviceSensors().location(accuracy = SensorAccuracy.HighPrecision))

private suspend fun restartBacktrackAndEndOrphanedActivity(
    backtrack: LocationBacktrackService,
    backtrackActivity: IosBacktrackActivity
) {
    backtrack.restart()
    if (!backtrack.isRunning()) backtrackActivity.end()
}

class IosHikingHost(
    private val databasePath: String,
    private val reminderScheduler: IosReminderScheduler,
    private val backtrackActivity: IosBacktrackActivity
) {
    private val initialization = Mutex()
    private var strings: AppStrings? = null
    private var actions: BacktrackActions? = null
    private var backtrackService: ToolService? = null

    private suspend fun initialize(): AppStrings = withContext(Dispatchers.Main) {
        initialization.withLock {
            strings ?: withContext(Dispatchers.Default) { loadIosAppStrings() }.also {
                registerIosApp(databasePath, reminderScheduler, backtrackActivity, it)
                strings = it
            }
        }
    }

    private suspend fun requestLocationAccess(): Boolean {
        val access = permissionAccess()
        return when (access.status(AppPermission.Location)) {
            PermissionStatus.Granted -> true
            PermissionStatus.NotDetermined, PermissionStatus.NotGranted ->
                access.request(AppPermission.Location) == PermissionStatus.Granted
            PermissionStatus.Denied, PermissionStatus.DeniedAlways -> false
        }
    }

    private fun backtrackActions(strings: AppStrings): BacktrackActions {
        actions?.let { return it }
        val service = getAppService<ToolCatalog>().getService(PathsToolServices.BACKTRACK)
            ?: error("Backtrack is unavailable")
        val created = BacktrackActions(
            service = service,
            requestLocation = ::requestLocationAccess,
            locate = ::locateDevice,
            store = { fix ->
                getAppService<IBeaconService>().add(
                    Beacon(0, strings.get(Res.string.my_location), fix.coordinate)
                )
            }
        )
        backtrackService = service
        actions = created
        return created
    }

    @Throws(Exception::class)
    suspend fun requestLocationPermission(): Boolean = withContext(Dispatchers.Main) {
        requestLocationAccess()
    }

    @Throws(Exception::class)
    suspend fun startBacktrack(): Boolean = withContext(Dispatchers.Main) {
        val loaded = initialize()
        openBacktrack()
        backtrackActions(loaded).start()
    }

    @Throws(Exception::class)
    suspend fun stopBacktrack() = withContext(Dispatchers.Main) {
        val loaded = initialize()
        backtrackActions(loaded).stop()
        val service = backtrackService
        if (service != null && !service.isEnabled() && !service.isRunning()) {
            backtrackActivity.end()
        }
    }

    @Throws(Exception::class)
    suspend fun markSpot(): Boolean = withContext(Dispatchers.Main) {
        val loaded = initialize()
        val id = backtrackActions(loaded).mark() ?: return@withContext false
        openBeaconDetails(id)
        true
    }

    fun makeViewController(): UIViewController = ComposeUIViewController {
        AppStringStartup(load = ::initialize) { loaded ->
            CompositionLocalProvider(LocalLinearCompassAvailable provides false) {
                val foregroundScope = rememberCoroutineScope()
                LifecycleResumeEffect(Unit) {
                    val rearm = foregroundScope.launch {
                        val catalog = getAppService<ToolCatalog>()
                        listOf(
                            AstronomyBroadcasts.SERVICE_SUNRISE_ALERTS,
                            AstronomyBroadcasts.SERVICE_SUNSET_ALERTS
                        ).forEach { id ->
                            catalog.getService(id)?.takeIf { it.isEnabled() }?.restart()
                        }
                    }
                    onPauseOrDispose { rearm.cancel() }
                }
                SharedApp(loaded, bindNavigation = { navigator ->
                    LaunchedEffect(navigator) {
                        iosRoutes.collect(navigator::navigate)
                    }
                })
            }
        }
    }
}


private fun iosSunAlerts(
    preferences: UserPreferences,
    reminderScheduler: IosReminderScheduler,
    strings: AppStrings
): List<ScheduledSunAlerts> {
    return listOf(true, false).map { sunrise ->
        ScheduledSunAlerts(
            name = strings.get(if (sunrise) Res.string.sunrise else Res.string.sunset),
            isSunrise = sunrise,
            preferences = preferences.astronomy,
            location = {
                if (preferences.gps.locationSource == GPSLocationSource.Manual) {
                    preferences.gps.locationOverride
                } else {
                    locateDevice()?.coordinate
                }
            },
            replaceAlerts = { id, title, times, useAlarm ->
                reminderScheduler.replace(id, times.map { IosReminder(it, title) }, useAlarm)
            }
        )
    }
}

private fun iosWaterTimer(
    preferences: Preferences,
    userPreferences: UserPreferences,
    reminderScheduler: IosReminderScheduler,
    strings: AppStrings
): WaterBoilCountdown {
    return WaterBoilCountdown(
        preferences,
        supportsAlarmMode = true,
        schedule = { end, _ ->
            reminderScheduler.replace(
                "water-boil",
                listOf(IosReminder(end, strings.get(Res.string.water_boil_timer_done_title))),
                userPreferences.waterBoilTimer.useAlarm
            )
        },
        cancel = {
            reminderScheduler.replace("water-boil", emptyList(), useAlarm = false)
        }
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun registerIosApp(
    databasePath: String,
    reminderScheduler: IosReminderScheduler,
    backtrackActivity: IosBacktrackActivity,
    strings: AppStrings
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val database = iosAppDatabase(databasePath)
    val files = appFiles()
    registerSharedApp(
        database = database,
        deviceProfile = IosDeviceProfile(),
        strings = strings,
        bundledImages = ComposeBundledImages(),
        images = IosAppImages(),
        formats = IosPlatformFormats(),
        hasMotion = CMMotionManager().deviceMotionAvailable,
        hasCamera = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) != null,
        hasRearCamera = AVCaptureDeviceDiscoverySession.discoverySessionWithDeviceTypes(
            listOf(AVCaptureDeviceTypeBuiltInWideAngleCamera),
            AVMediaTypeVideo,
            AVCaptureDevicePositionBack
        ).devices.isNotEmpty(),
        recentStepHistory = createIosStepHistory(),
        hasStepCounter = CMPedometer.isStepCountingAvailable(),
        canReadSteps = ::canReadIosSteps,
        mapFiles = SharedMapFiles(diskOfflineMapStorage(files), ::openNativeMapPdf),
        portableBackup = FilePortableBackup(database, files),
        createSunAlerts = { preferences, _ -> iosSunAlerts(preferences, reminderScheduler, strings) },
        turnBackAlarm = IosTurnBackAlarm(
            reminderScheduler,
            strings,
            useAlarm = { TurnBackPreferences(Preferences()).useAlarm }
        ),
        createWaterTimer = { preferences, userPreferences ->
            iosWaterTimer(preferences, userPreferences, reminderScheduler, strings)
        },
        sleepAudioSession = IosSleepAudioSession(),
        hasAudioOutput = true,
        createBacktrack = { preferences, paths, logger ->
            LocationBacktrackService(
                strings.get(Res.string.backtrack), preferences.paths, BacktrackRecorder(paths), paths::endBacktrackPath,
                scope, logger, ::backtrackLocations, ::isBacktrackLocationBlocked,
                recordingChanged = { active -> if (active) backtrackActivity.start() else backtrackActivity.end() },
                onPointRecorded = { point ->
                    val path = paths.getBacktrackPathId()?.let { paths.getPath(it) }
                    if (path != null) {
                        val format = FormatService.getInstance()
                        val distance = path.metadata.distance.convertTo(preferences.baseDistanceUnits).toRelativeDistance()
                        backtrackActivity.update(
                            format.formatDistance(distance, Units.getDecimalPlaces(distance.units), false),
                            point.elevation?.let { format.formatElevation(Distance.meters(it)) }
                        )
                    }
                }
            ).also { backtrack ->
                scope.launch { restartBacktrackAndEndOrphanedActivity(backtrack, backtrackActivity) }
            }
        }
    )
}
