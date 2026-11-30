@file:Suppress("FunctionName")

package com.kylecorry.trail_sense.tools.offline_maps.infrastructure.create

import com.kylecorry.trail_sense.tools.offline_maps.domain.CreateMapResult
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import com.kylecorry.trail_sense.shared.views.compose.from

import com.kylecorry.trail_sense.shared.sensors.SensorRefreshPolicy

import android.content.Context
import android.graphics.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.kylecorry.andromeda.core.math.DecimalFormatter
import com.kylecorry.luna.concurrency.onIO
import com.kylecorry.luna.concurrency.onMain
import com.kylecorry.luna.text.toDoubleCompat
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.CompassDirection
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.DistanceUtils
import com.kylecorry.trail_sense.shared.DistanceUtils.toRelativeDistance
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.Units
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.alerts.ILoadingIndicator
import com.kylecorry.trail_sense.shared.colors.ColorInts
import com.kylecorry.trail_sense.shared.dialogs.Pickers
import com.kylecorry.trail_sense.shared.dialogs.item
import com.kylecorry.trail_sense.shared.dialogs.showComposeDialog
import com.kylecorry.trail_sense.shared.getInstance
import com.kylecorry.trail_sense.shared.icons.trail.*
import com.kylecorry.trail_sense.shared.io.DeleteTempFilesCommand
import com.kylecorry.trail_sense.shared.io.FileSubsystem
import com.kylecorry.trail_sense.shared.sensors.ILocationSubsystem
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.sensors.SensorSubsystem
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseDialog
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseInputField
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.tools.beacons.infrastructure.BeaconPickers
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.IBeaconService
import com.kylecorry.trail_sense.tools.beacons.infrastructure.sort.ClosestBeaconSort
import com.kylecorry.trail_sense.tools.offline_maps.domain.photo_maps.MapCalibrationPoint
import com.kylecorry.trail_sense.tools.offline_maps.domain.photo_maps.PercentCoordinate
import com.kylecorry.trail_sense.tools.offline_maps.domain.photo_maps.PhotoMap
import com.kylecorry.trail_sense.tools.offline_maps.infrastructure.MapService
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class CreateBlankMapCommand(
    private val context: Context,
    private val loadingIndicator: ILoadingIndicator
) : ICreateMapCommand {

    private val files = FileSubsystem.getInstance(context)
    private val location = getAppService<ILocationSubsystem>()
    private val prefs = UserPreferences(context)
    private val formatter = FormatService.getInstance(context)
    private val service = getAppService<MapService>()

    override suspend fun execute(): CreateMapResult = onIO {
        val calibration = getCalibration() ?: return@onIO CreateMapResult.cancelled

        onMain {
            loadingIndicator.show()
        }

        val file = files.createTemp(".webp")
        val bitmap = createBitmap(100, 100)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ColorInts.White)
        files.save(files.getLocalPath(file), bitmap, 10, true)

        try {
            val result = CreateMapFromUriCommand(
                context,
                file.toUri(),
                loadingIndicator
            ).execute()
            DeleteTempFilesCommand(context).execute()

            val map = result.mapOrNull() as? PhotoMap ?: return@onIO result

            val calibrated = map.copy(
                georeference = map.georeference.copy(
                    isWarpingCompleted = true,
                    rotation = 0f,
                    calibrationPoints = calibration
                ),
                visible = false
            )

            service.add(calibrated)

            CreateMapResult.Created(calibrated)
        } finally {
            onMain {
                loadingIndicator.hide()
            }
        }
    }

    private suspend fun getCalibration(): List<MapCalibrationPoint>? {
        val allUnits = formatter.sortDistanceUnits(DistanceUtils.hikingDistanceUnits)

        val defaultDistance =
            Distance.kilometers(2f).convertTo(prefs.baseDistanceUnits).toRelativeDistance()
        var distance = defaultDistance
        var center = location.location

        val cancelled = onMain {
            showBlankMapCalibrationDialog(
                center = center,
                distance = distance,
                units = allUnits,
                onCenterChange = {
                    center = it ?: location.location
                },
                onDistanceChange = {
                    distance = it ?: defaultDistance
                }
            )
        }

        if (cancelled) {
            return null
        }

        val topLeft = center.plus(distance, Bearing.from(CompassDirection.NorthWest))
        return listOf(
            MapCalibrationPoint(center, PercentCoordinate(0.5f, 0.5f)),
            MapCalibrationPoint(topLeft, PercentCoordinate(0f, 0f)),
        )
    }

    /** Asks for the blank map's center and size; returns true if cancelled. */
    private suspend fun showBlankMapCalibrationDialog(
        center: Coordinate?,
        distance: Distance?,
        units: List<DistanceUnits>,
        onCenterChange: (Coordinate?) -> Unit,
        onDistanceChange: (Distance?) -> Unit
    ): Boolean = suspendCancellableCoroutine { continuation ->
        fun close(cancelled: Boolean) {
            if (continuation.isActive) continuation.resume(cancelled)
        }

        val dialog = showComposeDialog(context, onCancel = { close(true) }) { dismiss ->
            BlankMapDialogTitle(stringResource(R.string.create_blank_map))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = TrailSenseSpacing.xl)
            ) {
                BlankMapCalibrationContent(
                    center = center,
                    distance = distance,
                    units = units,
                    onCenterChange = onCenterChange,
                    onDistanceChange = onDistanceChange
                )
            }
            BlankMapDialogButtons(
                onOk = {
                    dismiss()
                    close(false)
                },
                onCancel = {
                    dismiss()
                    close(true)
                }
            )
        }
        continuation.invokeOnCancellation { dialog.dismiss() }
    }

}

@Composable
private fun BlankMapDialogTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TrailSenseSpacing.xl)
            .padding(bottom = TrailSenseSpacing.lg)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlankMapDialogButtons(onOk: () -> Unit, onCancel: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(TrailSenseSpacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm, Alignment.End)
    ) {
        TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(android.R.string.cancel))
        }
        Button(onClick = onOk, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(android.R.string.ok))
        }
    }
}

@Composable
private fun BlankMapCalibrationContent(
    center: Coordinate?,
    distance: Distance?,
    units: List<DistanceUnits>,
    onCenterChange: (Coordinate?) -> Unit,
    onDistanceChange: (Distance?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        BlankMapLabel(text = stringResource(R.string.center))
        Spacer(modifier = Modifier.height(4.dp))
        BlankMapCoordinateInput(
            coordinate = center,
            onCoordinateChange = onCenterChange
        )
        Spacer(modifier = Modifier.height(8.dp))
        BlankMapLabel(text = stringResource(R.string.size))
        Spacer(modifier = Modifier.height(4.dp))
        BlankMapDistanceInput(
            distance = distance,
            units = units,
            onDistanceChange = onDistanceChange
        )
    }
}

@Composable
private fun BlankMapLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
@Suppress("LongMethod")
private fun BlankMapCoordinateInput(
    coordinate: Coordinate?,
    onCoordinateChange: (Coordinate?) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val formatter = remember { FormatService.getInstance(context) }
    val sensors = remember { SensorSubsystem.getInstance(context) }
    val gps = remember { getAppService<SensorService>().getGPS() }
    val scope = rememberCoroutineScope()
    var coordinateText by remember(coordinate, formatter) {
        mutableStateOf(coordinate?.let { formatter.formatLocation(it) }.orEmpty())
    }
    val parsedCoordinate = remember(coordinateText) {
        Coordinate.parse(coordinateText)
    }
    var isLoadingLocation by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }

    fun autofillFromGps() {
        scope.launch {
            isLoadingLocation = true
            val updated = withContext(Dispatchers.IO) {
                sensors.getLocation(SensorRefreshPolicy.Refresh)
            }
            coordinateText = formatter.formatLocation(updated)
            onCoordinateChange(updated)
            isLoadingLocation = false
        }
    }

    LaunchedEffect(coordinate) {
        val formatted = coordinate?.let { formatter.formatLocation(it) }.orEmpty()
        if (coordinateText != formatted) {
            coordinateText = formatted
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        if (isLoadingLocation) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp))
        } else {
            IconButton(onClick = {
                Pickers.item(
                    context,
                    resources.getString(R.string.autofill_source),
                    listOf(
                        resources.getString(R.string.gps),
                        resources.getString(R.string.beacon)
                    ),
                    0
                ) { selection ->
                    when (selection) {
                        0 -> autofillFromGps()
                        1 -> scope.launch {
                            val beacon = BeaconPickers.pickBeacon(
                                AppHost.from(context),
                                sort = ClosestBeaconSort(getAppService<IBeaconService>(), gps::location)
                            ) ?: return@launch
                            coordinateText = formatter.formatLocation(beacon.coordinate)
                            onCoordinateChange(beacon.coordinate)
                        }
                    }
                }
            }) {
                Icon(
                    imageVector = TrailIcons.Location,
                    contentDescription = stringResource(R.string.gps)
                )
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        TrailSenseInputField(
            value = coordinateText,
            onValueChange = {
                coordinateText = it
                onCoordinateChange(Coordinate.parse(it))
            },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.location),
            keyboardType = KeyboardType.Text,
            isError = coordinateText.isNotBlank() && parsedCoordinate == null,
            errorText = stringResource(R.string.coordinate_input_invalid_location),
            enabled = !isLoadingLocation
        )
        Spacer(modifier = Modifier.size(8.dp))
        IconButton(onClick = { showHelp = true }) {
            Icon(
                imageVector = TrailIcons.Help,
                contentDescription = stringResource(R.string.location_input_help_title)
            )
        }
    }

    if (showHelp) {
        TrailSenseDialog(
            onDismissRequest = { showHelp = false },
            title = stringResource(R.string.location_input_help_title),
            confirmText = stringResource(android.R.string.ok)
        ) {
            Text(stringResource(R.string.location_input_help))
        }
    }
}

@Composable
@Suppress("LongMethod")
private fun BlankMapDistanceInput(
    distance: Distance?,
    units: List<DistanceUnits>,
    onDistanceChange: (Distance?) -> Unit
) {
    val context = LocalContext.current
    val formatter = remember { FormatService.getInstance(context) }
    var unit by remember(units) {
        mutableStateOf(distance?.units ?: units.firstOrNull() ?: DistanceUnits.Meters)
    }
    var distanceText by remember {
        mutableStateOf(formatDistanceAmount(distance, unit))
    }
    var isUnitOpen by remember { mutableStateOf(false) }

    fun publish(text: String = distanceText, newUnit: DistanceUnits = unit) {
        onDistanceChange(parseDistance(text, newUnit))
    }

    LaunchedEffect(distance) {
        val current = parseDistance(distanceText, unit)
        if (current != distance) {
            val newUnit = distance?.units ?: unit
            unit = newUnit
            distanceText = formatDistanceAmount(distance, newUnit)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        TrailSenseInputField(
            value = distanceText,
            onValueChange = {
                distanceText = it
                publish(text = it)
            },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.distance),
            keyboardType = KeyboardType.Decimal
        )
        Spacer(modifier = Modifier.size(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            com.kylecorry.trail_sense.shared.views.compose.TrailSenseButton(
                text = formatter.getDistanceUnitName(unit),
                onClick = { isUnitOpen = true },
                style = com.kylecorry.trail_sense.shared.views.compose.TrailSenseButtonStyle.Outlined,
                modifier = Modifier.fillMaxWidth()
            )
            DropdownMenu(
                expanded = isUnitOpen,
                onDismissRequest = { isUnitOpen = false }
            ) {
                units.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(formatter.getDistanceUnitName(option)) },
                        onClick = {
                            isUnitOpen = false
                            val converted = parseDistance(distanceText, unit)?.convertTo(option)
                            unit = option
                            distanceText = formatDistanceAmount(converted, option)
                            publish(text = distanceText, newUnit = option)
                        }
                    )
                }
            }
        }
    }
}

private fun parseDistance(text: String, unit: DistanceUnits): Distance? {
    return text.toDoubleCompat()?.let {
        Distance.from(it.toFloat(), unit)
    }
}

private fun formatDistanceAmount(distance: Distance?, unit: DistanceUnits): String {
    val converted = distance?.convertTo(unit) ?: return ""
    return DecimalFormatter.format(
        converted.value,
        Units.getDecimalPlaces(converted.units),
        strict = false
    )
}
