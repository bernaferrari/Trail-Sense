package com.kylecorry.trail_sense.tools.paths.infrastructure

import android.content.Context
import androidx.annotation.StringRes
import com.kylecorry.andromeda.permissions.Permissions
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.shared.sensors.gps.GPSSource
import com.kylecorry.trail_sense.shared.sensors.gps.GPSSourceSelector

internal enum class BacktrackLocationIssue(@get:StringRes val message: Int) {
    PrecisePermission(R.string.backtrack_precise_location_required),
    ManualLocation(R.string.backtrack_auto_location_required),
    DeviceUnavailable(R.string.location_disabled);

    companion object {
        fun current(context: Context): BacktrackLocationIssue? =
            from(Permissions.canGetFineLocation(context), GPSSourceSelector(context).getSource(useCache = false))

        fun from(preciseLocationGranted: Boolean, source: GPSSource): BacktrackLocationIssue? {
            if (!preciseLocationGranted) return PrecisePermission
            return when (source) {
                GPSSource.Device -> null
                GPSSource.Override -> ManualLocation
                GPSSource.Cache, GPSSource.Timezone -> DeviceUnavailable
            }
        }
    }
}
