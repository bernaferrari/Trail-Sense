package com.kylecorry.trail_sense.tools.tools.infrastructure.diagnostics

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.kylecorry.andromeda.core.sensors.Quality
import com.kylecorry.andromeda.sense.location.GPS
import com.kylecorry.andromeda.sense.location.GpsSensor
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.sensors.CustomGPS
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.sensors.flow
import com.kylecorry.trail_sense.shared.sensors.gps.GPSLocationSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GPSDiagnosticScanner(private val gps: GpsSensor? = null) : ToolDiagnosticScanner {
    override fun quickScan(context: Context): List<ToolDiagnosticResult> {
        val issues = mutableListOf<ToolDiagnosticResult>()
        val prefs = UserPreferences(context)
        val sensorService = getAppService<SensorService>()

        // Permissions
        if (!sensorService.hasLocationPermission()) {
            issues.add(
                ToolDiagnosticResult(
                    "location-no-permission",
                    ToolDiagnosticSeverity.Error,
                    context.getString(R.string.gps),
                    context.getString(R.string.no_permission),
                    resolution = context.getString(
                        R.string.grant_permission,
                        context.getString(R.string.location)
                    ),
                    action = ToolDiagnosticAction.permissions(context)
                )
            )
        }

        // The location is overridden
        if (prefs.gps.locationSource == GPSLocationSource.Manual || !sensorService.hasLocationPermission()) {
            issues.add(
                ToolDiagnosticResult(
                    LOCATION_OVERRIDDEN,
                    ToolDiagnosticSeverity.Warning,
                    context.getString(R.string.gps),
                    context.getString(R.string.overridden),
                    resolution = context.getString(R.string.location_override_resolution),
                    action = ToolDiagnosticAction.navigate(
                        Route.CalibrateGps,
                        context.getString(R.string.settings)
                    )
                )
            )
            if (prefs.gps.locationOverride == Coordinate.zero) {
                issues.add(
                    ToolDiagnosticResult(
                        LOCATION_UNSET,
                        ToolDiagnosticSeverity.Error,
                        context.getString(R.string.gps),
                        context.getString(R.string.location_not_set),
                        resolution = context.getString(R.string.location_override_not_set_resolution),
                        action = ToolDiagnosticAction.navigate(
                            Route.CalibrateGps,
                            context.getString(R.string.settings)
                        )
                    )
                )
            }
        }

        // Location is disabled
        if (prefs.gps.locationSource == GPSLocationSource.GPS &&
            sensorService.hasLocationPermission() &&
            !GPS.isAvailable(context)
        ) {
            issues.add(
                ToolDiagnosticResult(
                    GPS_UNAVAILABLE,
                    ToolDiagnosticSeverity.Error,
                    context.getString(R.string.gps),
                    context.getString(R.string.unavailable),
                    resolution = context.getString(R.string.gps_unavailable_resolution),
                    action = ToolDiagnosticAction(context.getString(R.string.settings)) { actionContext, _ ->
                        val locationSettings = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        try {
                            actionContext.startActivity(locationSettings)
                        } catch (missing: ActivityNotFoundException) {
                            getAppService<Logger>().warn(
                                "GPSDiagnosticScanner",
                                "Location settings are unavailable; opening system settings",
                                missing
                            )
                            actionContext.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    }
                )
            )
        }
        return issues
    }

    override fun fullScan(context: Context): Flow<List<ToolDiagnosticResult>> {
        val gps = this.gps ?: getAppService<SensorService>().getGPS(tag = "GPSDiagnosticScanner")
        return gps.flow.map {
            val issues = mutableListOf<ToolDiagnosticResult>()

            issues.addAll(quickScan(context))

            if (gps.quality == Quality.Poor) {
                issues.add(
                    ToolDiagnosticResult(
                        GPS_POOR,
                        ToolDiagnosticSeverity.Warning,
                        context.getString(R.string.gps),
                        context.getString(R.string.quality_poor),
                        resolution = context.getString(R.string.get_gps_signal)
                    )
                )
            }

            if (gps is CustomGPS && gps.isTimedOut) {
                issues.add(
                    ToolDiagnosticResult(
                        GPS_TIMED_OUT,
                        ToolDiagnosticSeverity.Error,
                        context.getString(R.string.gps),
                        context.getString(R.string.gps_signal_lost),
                        resolution = context.getString(R.string.get_gps_signal)
                    )
                )
            }

            issues
        }
    }

    companion object {
        const val LOCATION_UNSET = SensorDiagnosticIds.LOCATION_UNSET
        const val LOCATION_OVERRIDDEN = SensorDiagnosticIds.LOCATION_OVERRIDDEN
        const val GPS_UNAVAILABLE = SensorDiagnosticIds.GPS_UNAVAILABLE
        const val GPS_POOR = SensorDiagnosticIds.GPS_POOR
        const val GPS_TIMED_OUT = SensorDiagnosticIds.GPS_TIMED_OUT
    }
}
