package com.kylecorry.trail_sense.tools.navigation

import android.os.Build
import androidx.test.uiautomator.By
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.click
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.clickOkIfShown
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasDataPoint
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasText
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.input
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.not
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.string
import com.kylecorry.trail_sense.test_utils.EmulatorHikeConditions
import com.kylecorry.trail_sense.test_utils.TestUtils
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import com.kylecorry.trail_sense.test_utils.views.id
import com.kylecorry.trail_sense.tools.beacons.domain.Beacon
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.IBeaconService
import com.kylecorry.trail_sense.tools.paths.domain.IPathService
import com.kylecorry.trail_sense.tools.paths.domain.PathPoint
import com.kylecorry.trail_sense.tools.paths.infrastructure.services.BacktrackService
import com.kylecorry.trail_sense.tools.paths.services.BacktrackToolService
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference
import java.util.regex.Pattern
import kotlin.time.Duration.Companion.seconds

class OfflineHikeTest : ToolTestBase(ToolIds.NAVIGATION) {
    private val trailhead = Coordinate(42.03, -71.97)
    private val overlook = Coordinate(42.04, -71.97)
    private val junction = Coordinate(42.035, -71.97)
    private val name = "Hike trailhead"
    private val paths by lazy { getAppService<IPathService>() }

    @Test
    fun recordsOfflineWithScreenOffAndRecoversGuidanceAfterLosingGps() = runBlocking {
        assumeTrue(!isStagingBuild && Build.VERSION.SDK_INT >= 31 && Build.HARDWARE in listOf("ranchu", "goldfish"))
        val conditions = EmulatorHikeConditions()
        val position = AtomicReference<Coordinate?>(trailhead)
        conditions.offline {
            conditions.withGps(position) {
                val prefs = UserPreferences(TestUtils.context).paths
                val frequency = prefs.backtrackRecordFrequency
                val minimum = prefs.backtrackMinimumDistance
                val cellHistory = prefs.backtrackSaveCellHistory
                try {
                    prefs.backtrackRecordFrequency = 3.seconds
                    prefs.backtrackMinimumDistance = Distance.meters(10f)
                    prefs.backtrackSaveCellHistory = false
                    // Reopen after enabling Android's GPS provider so startup selects the device source.
                    scenario.onActivity { appNavigator.navigate(Route.Paths) }
                    scenario.onActivity { appNavigator.navigate(Route.Navigation()) }
                    saveTrailhead()
                    click(string(R.string.navigation_record_walk), exact = true)
                    hasText(string(R.string.navigation_stop_recording), exact = true)
                    val pathId = withTimeout(45.seconds) {
                        var active = paths.getBacktrackPathId()
                        while (active == null) {
                            delay(250)
                            active = paths.getBacktrackPathId()
                        }
                        active
                    }
                    awaitLastPoint(pathId, trailhead)
                    conditions.withScreenOff {
                        position.set(overlook)
                        awaitLastPoint(pathId, overlook)
                        assertFalse("The screen woke while recording", TestUtils.device.isScreenOn)
                        assertTrue("Backtrack stopped in the background", BacktrackService.isRunning)
                    }

                    navigateBackToTrailhead()
                    remaining("0.69 mi")
                    position.set(null)
                    // CustomGPS accepts its last device fix for up to two minutes.
                    hasText(string(R.string.gps_unavailable), exact = true, waitForTime = 140_000)
                    not { hasText(string(R.string.navigation_remaining), exact = true) }
                    assertFalse(TestUtils.device.hasObject(By.desc(Pattern.compile("\\d+° [NSEW]+"))))
                    assertEquals(listOf(trailhead, overlook), coordinates(pathId))

                    position.set(junction)
                    remaining("0.35 mi")
                    awaitLastPoint(pathId, junction)
                    position.set(trailhead)
                    remaining("0 ft")
                    awaitLastPoint(pathId, trailhead)

                    click(string(R.string.navigation_stop_recording), exact = true)
                    hasText(string(R.string.navigation_record_walk), exact = true)
                    withTimeout(10.seconds) {
                        while (paths.getBacktrackPathId() != null) delay(100)
                    }
                    val saved = requireNotNull(paths.getPath(pathId))
                    assertFalse(saved.temporary)
                    assertEquals(listOf(trailhead, overlook, junction, trailhead), coordinates(pathId))
                    assertEquals(4, saved.metadata.waypoints)
                } finally {
                    try {
                        if (prefs.backtrackEnabled) BacktrackToolService(TestUtils.context).disable()
                    } finally {
                        prefs.backtrackRecordFrequency = frequency
                        prefs.backtrackMinimumDistance = minimum
                        prefs.backtrackSaveCellHistory = cellHistory
                    }
                }
            }
        }
    }

    private suspend fun saveTrailhead() {
        hasText("42.0300° N  71.9700° W", waitForTime = 30_000)
        click(string(R.string.navigation_save_spot), exact = true)
        input(id("beacon_name"), name)
        click(id("create_beacon_save_btn"))
        val beacons = getAppService<IBeaconService>()
        withTimeout(10.seconds) {
            while (beacons.search(name, null).filterIsInstance<Beacon>().none { it.name == name && it.coordinate == trailhead }) {
                delay(200)
            }
        }
    }

    private fun navigateBackToTrailhead() {
        click(string(R.string.navigation_places), exact = true)
        click(name, exact = true)
        click(string(R.string.navigate), exact = true)
        clickOkIfShown()
        hasText(name, exact = true)
    }

    private fun remaining(value: String) {
        hasDataPoint(value, string(R.string.navigation_remaining), waitForTime = 30_000)
    }

    private suspend fun awaitLastPoint(id: Long, coordinate: Coordinate) {
        withTimeout(40.seconds) {
            while (paths.getLastWaypoint(id)?.coordinate != coordinate) delay(250)
        }
    }

    private suspend fun coordinates(id: Long) = paths.getWaypoints(id).sortedBy(PathPoint::id).map(PathPoint::coordinate)
}
