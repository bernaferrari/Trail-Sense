package com.kylecorry.trail_sense.tools.paths.infrastructure

import com.kylecorry.trail_sense.shared.sensors.gps.GPSSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BacktrackLocationIssueTest {
    @Test
    fun approximatePermissionCannotStartRecording() {
        for (source in GPSSource.entries) {
            assertEquals(BacktrackLocationIssue.PrecisePermission, BacktrackLocationIssue.from(false, source))
        }
    }

    @Test
    fun precisePermissionRequiresDeviceLocation() {
        assertEquals(BacktrackLocationIssue.ManualLocation, BacktrackLocationIssue.from(true, GPSSource.Override))
        assertEquals(BacktrackLocationIssue.DeviceUnavailable, BacktrackLocationIssue.from(true, GPSSource.Cache))
        assertEquals(BacktrackLocationIssue.DeviceUnavailable, BacktrackLocationIssue.from(true, GPSSource.Timezone))
        assertNull(BacktrackLocationIssue.from(true, GPSSource.Device))
    }
}
