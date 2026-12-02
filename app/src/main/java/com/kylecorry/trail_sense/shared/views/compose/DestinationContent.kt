package com.kylecorry.trail_sense.shared.views.compose

import com.kylecorry.trail_sense.tools.turn_back.infrastructure.rememberTurnBackAlarm
import com.kylecorry.trail_sense.settings.backup.FilePortableBackup
import com.kylecorry.trail_sense.settings.backup.PortableBackupScreen
import com.kylecorry.trail_sense.main.persistence.AndroidAppDatabase
import com.kylecorry.andromeda.files.appFiles
import com.kylecorry.trail_sense.tools.packs.ui.commands.rememberPackingListFiles
import com.kylecorry.trail_sense.tools.astronomy.quickactions.bindAstronomyQuickActions
import com.kylecorry.trail_sense.tools.beacons.infrastructure.share.rememberBeaconShare
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.kylecorry.andromeda.core.tryOrNothing
import com.kylecorry.trail_sense.main.errors.ErrorHandlerToolScreen
import com.kylecorry.trail_sense.plugins.PluginSubsystem
import com.kylecorry.trail_sense.settings.ui.AppearanceSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.AboutToolScreen
import com.kylecorry.trail_sense.settings.ui.AugmentedRealitySettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.BackupSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.BeaconSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.BubbleLevelSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.CalibrateAltimeterToolScreen
import com.kylecorry.trail_sense.settings.ui.CalibrateBarometerToolScreen
import com.kylecorry.trail_sense.settings.ui.CalibrateCompassToolScreen
import com.kylecorry.trail_sense.settings.ui.CalibrateGPSToolScreen
import com.kylecorry.trail_sense.settings.ui.CameraSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.CellSignalSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ClinometerSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ClockSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ErrorSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ExperimentalSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.FlashlightSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.LicensesToolScreen
import com.kylecorry.trail_sense.settings.ui.MapSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.PathsSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.PhotoMapSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.PluginDetailsScreen
import com.kylecorry.trail_sense.settings.ui.PluginsSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.PowerSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.PrivacySettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.RulerSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.SensorSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.SettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ThermometerSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.TideSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.ToolsSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.TurnBackSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.UnitSettingsToolScreen
import com.kylecorry.trail_sense.settings.ui.WaterBoilSettingsToolScreen
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.tools.WhistleScreen
import com.kylecorry.trail_sense.tools.astronomy.ui.AstronomySettingsToolScreen
import com.kylecorry.trail_sense.tools.astronomy.ui.AstronomyToolScreen
import com.kylecorry.trail_sense.tools.augmented_reality.ui.AugmentedRealityToolScreen
import com.kylecorry.trail_sense.tools.ballistics.ui.BallisticsScreen
import com.kylecorry.trail_sense.tools.battery.ui.BatteryToolScreen
import com.kylecorry.trail_sense.tools.beacons.ui.BeaconDetailsToolScreen
import com.kylecorry.trail_sense.tools.beacons.ui.PlaceBeaconToolScreen
import com.kylecorry.trail_sense.tools.beacons.ui.list.BeaconListToolScreen
import com.kylecorry.trail_sense.tools.cliffheight.ui.CliffHeightToolScreen
import com.kylecorry.trail_sense.tools.climate.ui.ClimateToolScreen
import com.kylecorry.trail_sense.tools.clinometer.ui.ClinometerToolScreen
import com.kylecorry.trail_sense.tools.clock.ui.ClockToolScreen
import com.kylecorry.trail_sense.tools.clouds.ui.CloudResultsToolScreen
import com.kylecorry.trail_sense.tools.clouds.ui.CloudToolScreen
import com.kylecorry.trail_sense.tools.comms.TrailSenseCommsToolScreen
import com.kylecorry.trail_sense.tools.convert.ui.ConvertScreen
import com.kylecorry.trail_sense.tools.declination.ui.DeclinationScreen
import com.kylecorry.trail_sense.tools.diagnostics.ui.DiagnosticsAndroidToolScreen
import com.kylecorry.trail_sense.tools.experimentation.ExperimentationContent
import com.kylecorry.trail_sense.tools.field_guide.ui.CreateFieldGuidePageToolScreen
import com.kylecorry.trail_sense.tools.field_guide.ui.CreateFieldGuideSightingToolScreen
import com.kylecorry.trail_sense.tools.field_guide.ui.FieldGuidePageToolScreen
import com.kylecorry.trail_sense.tools.field_guide.ui.FieldGuideSettingsToolScreen
import com.kylecorry.trail_sense.tools.field_guide.ui.FieldGuideToolScreen
import com.kylecorry.trail_sense.tools.field_guide.ui.SightingListToolScreen
import com.kylecorry.trail_sense.tools.flashlight.ui.FlashlightToolScreen
import com.kylecorry.trail_sense.tools.flashlight.ui.ScreenFlashlightAndroidToolScreen
import com.kylecorry.trail_sense.tools.guide.ui.GuideListToolScreen
import com.kylecorry.trail_sense.tools.guide.ui.GuideScreen
import com.kylecorry.trail_sense.tools.level.ui.LevelScreen
import com.kylecorry.trail_sense.tools.light.ui.LightMeterScreen
import com.kylecorry.trail_sense.tools.lightning.ui.LightningScreen
import com.kylecorry.trail_sense.tools.magnifier.ui.MagnifierToolScreen
import com.kylecorry.trail_sense.tools.map.ui.MapToolScreen
import com.kylecorry.trail_sense.shared.debugging.DebugPathElevationsCommand
import androidx.compose.ui.platform.LocalContext
import com.kylecorry.trail_sense.tools.metaldetector.ui.MetalDetectorToolScreen
import com.kylecorry.trail_sense.tools.mirror.ui.MirrorCameraToolScreen
import com.kylecorry.trail_sense.tools.navigation.ui.NavigationSettingsToolScreen
import com.kylecorry.trail_sense.tools.navigation.ui.NavigatorToolScreen
import com.kylecorry.trail_sense.tools.notes.ui.NoteEditorToolScreen
import com.kylecorry.trail_sense.tools.notes.ui.NotesToolScreen
import com.kylecorry.trail_sense.tools.offline_maps.ui.OfflineMapListToolScreen
import com.kylecorry.trail_sense.tools.offline_maps.ui.photo_maps.PhotoMapsAndroidToolScreen
import com.kylecorry.trail_sense.tools.offline_maps.ui.vector_maps.ViewVectorMapToolScreen
import com.kylecorry.trail_sense.tools.packs.ui.CreateItemToolScreen
import com.kylecorry.trail_sense.tools.packs.ui.PackItemListToolScreen
import com.kylecorry.trail_sense.tools.packs.ui.PackListToolScreen
import com.kylecorry.trail_sense.tools.paths.ui.PathOverviewToolScreen
import com.kylecorry.trail_sense.tools.paths.ui.PathsToolScreen
import com.kylecorry.trail_sense.tools.pedometer.ui.PedometerSettingsToolScreen
import com.kylecorry.trail_sense.tools.pedometer.ui.PedometerToolScreen
import com.kylecorry.trail_sense.tools.pedometer.ui.StrideLengthEstimationToolScreen
import com.kylecorry.trail_sense.tools.qr.ui.QRShareScreen
import com.kylecorry.trail_sense.tools.qr.ui.ScanQRToolScreen
import com.kylecorry.trail_sense.tools.ruler.ui.RulerScreen
import com.kylecorry.trail_sense.tools.sensors.ui.SensorDetailsToolScreen
import com.kylecorry.trail_sense.tools.signal_finder.ui.SignalFinderToolScreen
import com.kylecorry.trail_sense.tools.solarpanel.ui.SolarPanelScreen
import com.kylecorry.trail_sense.tools.survival_guide.ui.SurvivalGuideListToolScreen
import com.kylecorry.trail_sense.tools.survival_guide.ui.SurvivalGuideReaderToolScreen
import com.kylecorry.trail_sense.tools.temperature_estimation.ui.TemperatureEstimationToolScreen
import com.kylecorry.trail_sense.tools.tides.ui.CreateTideToolScreen
import com.kylecorry.trail_sense.tools.tides.ui.TideListToolScreen
import com.kylecorry.trail_sense.tools.tides.ui.TidesToolScreen
import com.kylecorry.trail_sense.tools.tools.ui.ToolsHomeScreen
import com.kylecorry.trail_sense.tools.triangulate.ui.TriangulateToolScreen
import com.kylecorry.trail_sense.tools.turn_back.ui.TurnBackToolScreen
import com.kylecorry.trail_sense.tools.waterpurification.ui.WaterPurificationToolScreen
import com.kylecorry.trail_sense.tools.weather.ui.WeatherSettingsToolScreen
import com.kylecorry.trail_sense.tools.weather.ui.WeatherToolScreen
import com.kylecorry.trail_sense.tools.whitenoise.ui.WhiteNoiseScreen

/**
 * Renders the screen for a [Route]. The `when` is exhaustive, so a new route without a screen doesn't compile.
 * Screens get the host as their [TrailSenseDestinationHost]; those the activity reaches while they are shown (volume
 * buttons, reselecting a tab, refreshing beacons) offer it a controller through [TrailSenseDestinationHost.screenController].
 */
@Composable
fun DestinationContent(
    route: Route,
    host: TrailSenseComposeDestinationHost,
    modifier: Modifier = Modifier
) {
    with(host) {
        when (route) {
            // --- Simple / no-arg screens (tools and misc) ---
            Route.Level -> LevelScreen()
            Route.Whistle -> WhistleScreen(
                onAudioUnavailable = { host.navigator.navigateUp() }
            )
            Route.LightMeter -> LightMeterScreen()
            Route.Convert -> ConvertScreen()
            Route.Ballistics -> BallisticsScreen()
            Route.SolarPanel -> SolarPanelScreen()
            Route.Lightning -> LightningScreen()
            Route.WhiteNoise -> WhiteNoiseScreen()
            Route.MetalDetector -> MetalDetectorToolScreen()
            Route.Declination -> DeclinationScreen()
            Route.Ruler -> RulerScreen()
            Route.TemperatureEstimation -> TemperatureEstimationToolScreen()

            // --- Guide / diagnostics / error ---
            is Route.Guide -> GuideScreen(
                name = route.name,
                resource = route.contents
            )
            Route.Experimentation -> ExperimentationContent()
            is Route.ErrorHandler -> ErrorHandlerToolScreen(this, route)
            Route.GuideList -> GuideListToolScreen()
            Route.Diagnostics -> DiagnosticsAndroidToolScreen()

            // --- Settings screens ---
            Route.CellSignalSettings -> CellSignalSettingsToolScreen()
            Route.ClockSettings -> ClockSettingsToolScreen()
            Route.TideSettings -> TideSettingsToolScreen()
            Route.TurnBackSettings -> TurnBackSettingsToolScreen()
            Route.WaterBoilSettings -> WaterBoilSettingsToolScreen()
            Route.Licenses -> LicensesToolScreen()
            Route.About -> AboutToolScreen()
            Route.BeaconSettings -> BeaconSettingsToolScreen()
            Route.BubbleLevelSettings -> BubbleLevelSettingsToolScreen(
                com.kylecorry.trail_sense.shared.UserPreferences(host.context).bubbleLevel,
                com.kylecorry.trail_sense.shared.FormatService.getInstance()
            )
            Route.CameraSettings -> CameraSettingsToolScreen()
            Route.ErrorSettings -> ErrorSettingsToolScreen()
            Route.ClinometerSettings -> ClinometerSettingsToolScreen()
            Route.PrivacySettings -> PrivacySettingsToolScreen()
            Route.SensorSettings -> SensorSettingsToolScreen()
            Route.RulerSettings -> RulerSettingsToolScreen()
            Route.FlashlightSettings -> FlashlightSettingsToolScreen()
            Route.PowerSettings -> PowerSettingsToolScreen()
            Route.ToolsSettings -> ToolsSettingsToolScreen()
            Route.PluginsSettings -> PluginsSettingsToolScreen()
            Route.MapSettings -> MapSettingsToolScreen()
            Route.PhotoMapSettings -> PhotoMapSettingsToolScreen()
            Route.BackupSettings -> BackupSettingsToolScreen()
            Route.PortableBackup -> {
                val database = remember(host.context) { AndroidAppDatabase.getInstance(host.context) }
                val backup = remember(database) { FilePortableBackup(database, appFiles()) }
                PortableBackupScreen(backup)
            }
            Route.ExperimentalSettings -> ExperimentalSettingsToolScreen()
            Route.AppearanceSettings -> AppearanceSettingsToolScreen()
            Route.UnitSettings -> UnitSettingsToolScreen()
            Route.AugmentedRealitySettings -> AugmentedRealitySettingsToolScreen()
            Route.ThermometerSettings -> ThermometerSettingsToolScreen()
            Route.WeatherSettings -> WeatherSettingsToolScreen()
            Route.PedometerSettings -> PedometerSettingsToolScreen()
            Route.NavigationSettings -> NavigationSettingsToolScreen()
            Route.PathsSettings -> PathsSettingsToolScreen()
            Route.AstronomySettings -> AstronomySettingsToolScreen()

            is Route.Map -> MapToolScreen(startPathCreation = route.startPathCreation, pathGroupId = route.pathGroupId)

            // --- Tools with a disclaimer, camera permission or plugin details ---
            Route.CliffHeight -> CliffHeightToolScreen()
            Route.Magnifier -> MagnifierToolScreen()
            Route.MirrorCamera -> MirrorCameraToolScreen()
            Route.WaterPurification -> WaterPurificationToolScreen()
            is Route.PluginDetails -> PluginDetailsScreen(
                packageId = route.packageId,
                pluginSubsystem = PluginSubsystem.getInstance(host.context),
                onNavigateUp = {
                    tryOrNothing {
                        host.navigator.navigateUp()
                    }
                }
            )

            // --- Tools with their own state holder ---
            Route.Tools -> ToolsHomeScreen(quickActionHost = this, onController = { screenController = it })
            Route.ScreenFlashlight -> ScreenFlashlightAndroidToolScreen(offerController = { ScreenControllerEffect(this, it) })
            Route.Notes -> NotesToolScreen(
                com.kylecorry.trail_sense.main.getAppService(),
                com.kylecorry.trail_sense.main.getAppService(),
                com.kylecorry.trail_sense.main.getAppService()
            )
            is Route.NoteEditor -> NoteEditorToolScreen(route, com.kylecorry.trail_sense.main.getAppService())
            is Route.SurvivalGuideReader -> SurvivalGuideReaderToolScreen(route)
            is Route.SurvivalGuideList -> SurvivalGuideListToolScreen(route)
            Route.Pedometer -> PedometerToolScreen()
            Route.Flashlight -> FlashlightToolScreen(offerController = { ScreenControllerEffect(this, it) })
            Route.Battery -> BatteryToolScreen()

            // --- Tool screens that receive the host for callbacks / services ---
            Route.Triangulate -> TriangulateToolScreen()
            Route.Clock -> ClockToolScreen()
            Route.SignalFinder -> SignalFinderToolScreen()
            Route.TurnBack -> TurnBackToolScreen(rememberTurnBackAlarm())
            Route.Settings -> SettingsToolScreen()
            Route.StrideLengthEstimation -> StrideLengthEstimationToolScreen()
            is Route.Clouds -> CloudToolScreen(route)
            is Route.CloudResults -> CloudResultsToolScreen(route)
            Route.Astronomy -> AstronomyToolScreen(bindQuickActions = { left, right, owner -> bindAstronomyQuickActions(left, right, owner) })
            is Route.AugmentedReality -> AugmentedRealityToolScreen(route)
            is Route.BeaconList -> BeaconListToolScreen(
                route = route,
                onController = { screenController = it }
            )
            is Route.BeaconDetails -> BeaconDetailsToolScreen(route, onShare = rememberBeaconShare())
            is Route.PlaceBeacon -> PlaceBeaconToolScreen(route)
            is Route.OfflineMapList -> OfflineMapListToolScreen(route)
            Route.ScanQr -> ScanQRToolScreen()
            is Route.ViewQr -> QRShareScreen(
                title = route.title,
                text = route.text
            )
            is Route.VectorMapView -> ViewVectorMapToolScreen(route)
            is Route.Navigation -> NavigatorToolScreen(route, quickActionHost = this)
            is Route.PathOverview -> {
                val context = LocalContext.current.applicationContext
                PathOverviewToolScreen(route, debugElevations = { raw, smoothed ->
                    DebugPathElevationsCommand(context, raw, smoothed).execute()
                })
            }
            Route.Paths -> PathsToolScreen()
            Route.CalibrateAltimeter -> CalibrateAltimeterToolScreen()
            Route.CalibrateBarometer -> CalibrateBarometerToolScreen()
            Route.CalibrateCompass -> CalibrateCompassToolScreen()
            Route.CalibrateGps -> CalibrateGPSToolScreen()
            Route.SensorDetails -> SensorDetailsToolScreen()
            Route.Tides -> TidesToolScreen()
            Route.TideList -> TideListToolScreen()
            is Route.CreateTide -> CreateTideToolScreen(route)
            Route.Climate -> ClimateToolScreen()
            Route.PackList -> PackListToolScreen(rememberPackingListFiles())
            is Route.PackItemList -> PackItemListToolScreen(route, rememberPackingListFiles())
            is Route.CreatePackItem -> CreateItemToolScreen(route)
            Route.FieldGuide -> FieldGuideToolScreen()
            is Route.FieldGuidePage -> FieldGuidePageToolScreen(route)
            Route.FieldGuideSettings -> FieldGuideSettingsToolScreen()
            is Route.SightingList -> SightingListToolScreen(route)
            is Route.CreateFieldGuidePage -> CreateFieldGuidePageToolScreen(route)
            is Route.CreateFieldGuideSighting -> CreateFieldGuideSightingToolScreen(route)
            is Route.PhotoMaps -> PhotoMapsAndroidToolScreen(route)
            Route.Clinometer -> ClinometerToolScreen(
                onController = { screenController = it }
            )
            Route.Weather -> WeatherToolScreen(
                bindQuickActions = { left, right ->
                    com.kylecorry.trail_sense.tools.weather.quickactions.WeatherQuickActionBinder(
                        this, left, right, com.kylecorry.trail_sense.shared.UserPreferences(host.context).weather
                    ).bind()
                }
            )
            Route.LocalMessaging -> TrailSenseCommsToolScreen("4c285dfe-1c8b-45eb-bb79-3f1d2eb6ae48")
            Route.LocalTalk -> TrailSenseCommsToolScreen("b76f32bf-6a72-4992-a741-0c9bf19ebd11")
        }
    }
}
