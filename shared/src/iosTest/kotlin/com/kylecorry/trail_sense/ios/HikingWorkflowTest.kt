package com.kylecorry.trail_sense.ios

import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.main.persistence.iosAppDatabase
import com.kylecorry.trail_sense.settings.infrastructure.GPSPreferences
import com.kylecorry.trail_sense.shared.logging.ConsoleLogger
import com.kylecorry.trail_sense.tools.beacons.domain.Beacon
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.BeaconRepo
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.SharedBeaconService
import com.kylecorry.trail_sense.tools.paths.domain.BacktrackRecorder
import com.kylecorry.trail_sense.tools.paths.domain.PathPoint
import com.kylecorry.trail_sense.tools.paths.infrastructure.LocationBacktrackService
import com.kylecorry.trail_sense.tools.paths.infrastructure.PathsPreferences
import com.kylecorry.trail_sense.tools.paths.infrastructure.persistence.PathRepo
import com.kylecorry.trail_sense.tools.paths.infrastructure.persistence.PathService
import com.kylecorry.trail_sense.tools.paths.infrastructure.persistence.WaypointRepo
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

class HikingWorkflowTest {
    @Test
    fun recordsPathAndSpotThenIgnoresFixesAfterStopAcrossReopen() = runBlocking {
        val databasePath = NSTemporaryDirectory() + NSUUID().UUIDString + ".sqlite"
        val database = iosAppDatabase(databasePath)
        val preferences = Preferences(MapSettings()) { {} }
        val pathPreferences = PathsPreferences(preferences, GPSPreferences(preferences)).apply {
            backtrackRecordFrequency = 0.seconds
            backtrackMinimumDistance = Distance.meters(0f)
        }
        val paths = PathService(
            PathRepo(database.pathDao(), database.pathGroupDao()) {},
            WaypointRepo(database.waypointDao()),
            pathPreferences,
            preferences
        )
        val beacons = SharedBeaconService(BeaconRepo(database.beaconDao(), database.beaconGroupDao()) {})
        val locations = Channel<PathPoint>(Channel.UNLIMITED)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val service = LocationBacktrackService(
            "Backtrack",
            pathPreferences,
            BacktrackRecorder(paths),
            paths::endBacktrackPath,
            scope,
            ConsoleLogger(),
            locations::receiveAsFlow,
            { false }
        )

        val now = Clock.System.now()
        val first = PathPoint(0, 0, Coordinate(40.0, -73.0), time = now)
        val afterStop = PathPoint(0, 0, Coordinate(40.001, -73.001), time = now + 2.seconds)

        try {
            service.enable()
            locations.trySend(first)
            val pathId = waitForValue {
                paths.getBacktrackPathId()?.takeIf { id ->
                    paths.getWaypoints(id).size == 1
                }
            }

            val spotId = beacons.add(Beacon(0, "My location", first.coordinate))
            service.disable()
            locations.trySend(afterStop)
            delay(100)

            assertFalse(service.isRunning())
            assertEquals(1, paths.getWaypoints(pathId).size)

            database.close()
            val reopenedDatabase = iosAppDatabase(databasePath)
            try {
                val reopenedPreferences = Preferences(MapSettings()) { {} }
                val reopenedPaths = PathService(
                    PathRepo(reopenedDatabase.pathDao(), reopenedDatabase.pathGroupDao()) {},
                    WaypointRepo(reopenedDatabase.waypointDao()),
                    PathsPreferences(reopenedPreferences, GPSPreferences(reopenedPreferences)),
                    reopenedPreferences
                )
                val reopenedBeacons = SharedBeaconService(
                    BeaconRepo(reopenedDatabase.beaconDao(), reopenedDatabase.beaconGroupDao()) {}
                )

                val savedPath = assertNotNull(reopenedPaths.getPath(pathId))
                assertFalse(savedPath.temporary)
                assertEquals(1, reopenedPaths.getWaypoints(pathId).size)
                assertEquals(first.coordinate, reopenedPaths.getWaypoints(pathId).single().coordinate)
                val savedSpot = assertNotNull(reopenedBeacons.getBeacon(spotId))
                assertEquals(first.coordinate, savedSpot.coordinate)
            } finally {
                reopenedDatabase.close()
            }
        } finally {
            scope.cancel()
            runCatching { database.close() }
        }
    }

    private suspend fun <T> waitForValue(load: suspend () -> T?): T = withTimeout(5.seconds) {
        while (true) {
            load()?.let { return@withTimeout it }
            delay(10)
        }
        error("unreachable")
    }
}
