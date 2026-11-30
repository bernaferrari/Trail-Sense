package com.kylecorry.trail_sense.ios

import androidx.compose.runtime.CompositionLocalProvider
import com.kylecorry.andromeda.device.DeviceSensors
import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.andromeda.device.SensorAccuracy
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.andromeda.files.appFiles
import androidx.compose.ui.window.ComposeUIViewController
import com.kylecorry.trail_sense.main.BindSharedAppActions
import com.kylecorry.trail_sense.main.SharedApp
import com.kylecorry.trail_sense.main.persistence.iosAppDatabase
import com.kylecorry.trail_sense.main.registerSharedApp
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.SharedMapFiles
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.diskOfflineMapStorage
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.openNativeMapPdf
import com.kylecorry.trail_sense.settings.backup.FilePortableBackup
import com.kylecorry.trail_sense.shared.images.IosAppImages
import com.kylecorry.trail_sense.shared.images.ComposeBundledImages
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.loadIosAppStrings
import com.kylecorry.trail_sense.shared.text.IosPlatformFormats
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.backtrack
import com.kylecorry.trail_sense.shared.generated.resources.sunrise
import com.kylecorry.trail_sense.shared.generated.resources.sunset
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.shared.DistanceUtils.toRelativeDistance
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.Units
import com.kylecorry.trail_sense.shared.sensors.currentDeviceFix
import com.kylecorry.trail_sense.shared.sensors.gps.GPSLocationSource
import com.kylecorry.trail_sense.tools.astronomy.ui.ScheduledSunAlerts
import com.kylecorry.trail_sense.tools.navigation.ui.LocalLinearCompassAvailable
import com.kylecorry.trail_sense.tools.paths.domain.BacktrackRecorder
import com.kylecorry.trail_sense.tools.paths.infrastructure.LocationBacktrackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.*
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

@OptIn(ExperimentalForeignApi::class)
private fun registerIosApp(
    databasePath: String,
    turnBackScheduler: IosTurnBackScheduler?,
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
        recentStepHistory = createIosStepHistory(),
        hasStepCounter = CMPedometer.isStepCountingAvailable(),
        canReadSteps = ::canReadIosSteps,
        mapFiles = SharedMapFiles(diskOfflineMapStorage(files), ::openNativeMapPdf),
        portableBackup = FilePortableBackup(database, files),
        createSunAlerts = { preferences, _ ->
            listOf(true, false).map { sunrise ->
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
                    replaceNotifications = ::replaceSunNotifications
                ).also { service -> scope.launch { service.restart() } }
            }
        },
        turnBackAlarm = turnBackScheduler?.let { IosTurnBackAlarm(it, Preferences(), strings) },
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

fun MainViewController(
    databasePath: String,
    turnBackScheduler: IosTurnBackScheduler?,
    backtrackActivity: IosBacktrackActivity
): UIViewController {
    return ComposeUIViewController {
        AppStringStartup(
            load = {
                withContext(Dispatchers.Default) { loadIosAppStrings() }.also {
                    registerIosApp(databasePath, turnBackScheduler, backtrackActivity, it)
                }
            }
        ) { strings ->
            CompositionLocalProvider(LocalLinearCompassAvailable provides false) {
                SharedApp(strings, bindNavigation = { BindSharedAppActions(it, iosAppActions, ::locateDevice) })
            }
        }
    }
}
