@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.tools.navigation.ui

import com.kylecorry.trail_sense.shared.sensors.gps.currentLocationOrNull
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kylecorry.sol.units.CompassDirection
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.icons.trail.Location
import com.kylecorry.trail_sense.shared.icons.trail.TrailIcons
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.navigation.RouteLocation
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.text.LocalAppStrings
import com.kylecorry.trail_sense.shared.text.SystemString
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseListItem
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.BeaconRepo
import com.kylecorry.trail_sense.tools.navigation.domain.Destination
import com.kylecorry.trail_sense.tools.navigation.infrastructure.INavigator
import com.kylecorry.trail_sense.tools.paths.domain.IPathService
import com.kylecorry.trail_sense.tools.weather.infrastructure.persistence.IWeatherRepo

@Composable
internal fun SharedNavigationScreen(
    route: Route.Navigation,
    modifier: Modifier = Modifier
) {
    val userPrefs = remember { getAppService<UserPreferences>() }
    val formatter = remember { getAppService<FormatService>() }
    val sensorService = remember { getAppService<SensorService>() }
    val strings = LocalAppStrings.current
    val navigator = LocalNavigator.current
    val sharedNav = remember { getAppService<INavigator>() }
    val pathService = remember { getAppService<IPathService>() }
    val weatherRepo = remember { getAppService<IWeatherRepo>() }
    val beaconRepo = remember { getAppService<BeaconRepo>() }
    val viewModel = viewModel {
        val sensors = NavigatorSensors(sensorService, userPrefs)
        NavigatorViewModel(
            route = route,
            sensors = sensors,
            navigator = sharedNav,
            beaconUpdates = beaconRepo.getBeacons(),
            pathService = pathService,
            weatherRepo = weatherRepo,
            prefs = userPrefs.navigation,
            useTrueNorth = userPrefs.compass.useTrueNorth,
            diagnostics = emptyList(),
            debugElevations = { _, _ -> }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startSensors()
                Lifecycle.Event.ON_PAUSE -> viewModel.stopSensors()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sensors = viewModel.sensors
    var azimuth by remember(viewModel) {
        mutableStateOf(sensors.compass.bearing.value.takeIf { sensors.compass.hasValidReading })
    }
    var location by remember(viewModel) {
        mutableStateOf(sensors.gps.currentLocationOrNull())
    }
    var altitude by remember(viewModel) {
        mutableStateOf(sensors.altimeter.altitude.takeIf { sensors.altimeter.hasValidReading })
    }
    val destination by viewModel.destination.collectAsStateWithLifecycle(initialValue = null)

    DisposableEffect(viewModel) {
        val compassListener = {
            azimuth = sensors.compass.bearing.value.takeIf { sensors.compass.hasValidReading }
            true
        }
        val gpsListener = {
            location = sensors.gps.currentLocationOrNull()
            true
        }
        val altListener = {
            altitude = sensors.altimeter.altitude.takeIf { sensors.altimeter.hasValidReading }
            true
        }
        viewModel.sensors.compass.start(compassListener)
        viewModel.sensors.gps.start(gpsListener)
        viewModel.sensors.altimeter.start(altListener)
        onDispose {
            viewModel.sensors.compass.stop(compassListener)
            viewModel.sensors.gps.stop(gpsListener)
            viewModel.sensors.altimeter.stop(altListener)
        }
    }

    val cardinalLabels = CardinalLabels(
        north = formatter.formatDirection(CompassDirection.North),
        east = formatter.formatDirection(CompassDirection.East),
        south = formatter.formatDirection(CompassDirection.South),
        west = formatter.formatDirection(CompassDirection.West)
    )
    val position = location
    val heading = azimuth
    val markers = remember(viewModel.nearbyBeacons, position) {
        if (position == null) emptyList() else viewModel.nearbyBeacons.map {
            CompassMarker(
                bearing = position.bearingTo(it.coordinate).value,
                icon = TrailIcons.Location
            )
        }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val bearings = remember(destination, location, primaryColor) {
        when (val d = destination) {
            is Destination.Beacon -> position?.let {
                listOf(CompassBearingIndicator(it.bearingTo(d.beacon.coordinate).value, color = primaryColor))
            }.orEmpty()
            is Destination.Bearing -> listOf(
                CompassBearingIndicator(d.trueBearing.value, color = primaryColor)
            )
            else -> emptyList()
        }
    }

    val showLinearCompass = LocalLinearCompassAvailable.current
    val radarItems = remember(markers, bearings, showLinearCompass) {
        if (showLinearCompass) emptyList()
        else markers.map { RadarCompassItem.Mark(it) } + bearings.map { RadarCompassItem.Turn(it.bearing, false) }
    }

    TrailSensePage(
        title = appString(Res.string.navigation),
        onBack = if (route == Route.Navigation()) null else ({ navigator.navigateUp() }),
        modifier = modifier,
        actions = {
            FilledTonalButton(onClick = { navigator.navigate(Route.BeaconList()) }) {
                Text(appString(Res.string.beacons))
            }
        }
    ) {
        item("heading") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = heading?.let { formatter.formatDegrees(it) } ?: appString(Res.string.compass_unavailable),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = position?.let { formatter.formatLocation(it) } ?: appString(Res.string.gps_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = altitude?.let { formatter.formatDistance(Distance.meters(it)) } ?: appString(Res.string.unavailable),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (heading != null) item("compass") {
            if (showLinearCompass) {
                LinearCompass(
                    azimuth = heading,
                    labels = cardinalLabels,
                    markers = markers,
                    bearings = bearings,
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                )
                Spacer(Modifier.height(TrailSenseSpacing.md))
            }
            RadarCompass(
                azimuth = heading,
                labels = cardinalLabels,
                items = radarItems,
                modifier = Modifier.fillMaxWidth().height(280.dp)
            )
        }
        destination?.let { active ->
            item("destination") {
                val destTitle = when (active) {
                    is Destination.Beacon -> active.beacon.name
                    is Destination.Bearing -> formatter.formatDegrees(active.trueBearing.value)
                    is Destination.Path -> active.path.name ?: appString(Res.string.paths)
                }
                val destSubtitle = when (active) {
                    is Destination.Beacon -> position?.let {
                        formatter.formatDistance(Distance.meters(it.distanceTo(active.beacon.coordinate)))
                    } ?: appString(Res.string.gps_unavailable)
                    is Destination.Bearing -> formatter.formatDegrees(active.trueBearing.value)
                    is Destination.Path -> formatter.formatDistance(active.path.metadata.distance)
                }
                val cancelLabel = strings.system(SystemString.Cancel)
                TrailSenseListItem(
                    title = destTitle,
                    subtitle = destSubtitle,
                    trailing = {
                        OutlinedButton(onClick = { sharedNav.cancelBeaconNavigation() }) {
                            Text(cancelLabel)
                        }
                    }
                )
            }
        }
        item("actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.md)
            ) {
                Button(
                    onClick = {
                        val loc = position?.let { RouteLocation(it.latitude, it.longitude) }
                        navigator.navigate(Route.PlaceBeacon(initialLocation = loc))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appString(Res.string.beacons))
                }
                FilledTonalButton(
                    onClick = { navigator.navigate(Route.NavigationSettings) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appString(Res.string.settings))
                }
            }
        }
    }
}
