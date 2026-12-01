package com.kylecorry.trail_sense.tools.paths.infrastructure.persistence

import com.kylecorry.andromeda.core.cache.DependencyRegistry
import com.kylecorry.andromeda.preferences.Preferences
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.tools.navigation.infrastructure.INavigator
import com.kylecorry.trail_sense.tools.paths.domain.Path
import com.kylecorry.trail_sense.tools.paths.domain.PathMetadata
import com.kylecorry.trail_sense.tools.paths.domain.PathPoint
import com.kylecorry.trail_sense.tools.paths.domain.PathStyle
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class PathMergeTest {
    @Test
    fun fixDuringMergeAppendsToReplacementPath() = runBlocking {
        val first = Path(1, "Recorded hike", PathStyle.default(), PathMetadata.empty)
        val second = first.copy(id = 2, name = "Approach")
        val repo = object : IPathRepo by mock<IPathRepo>() {
            private val rows = mutableMapOf(first.id to first, second.id to second)
            private var nextId = 3L

            override suspend fun get(id: Long): Path? = rows[id]

            override suspend fun add(value: Path): Long {
                val id = if (value.id == 0L) nextId++ else value.id
                rows[id] = value.copy(id = id)
                return id
            }

            override suspend fun delete(value: Path) {
                rows.remove(value.id)
            }
        }
        val startPoint = PathPoint(1, first.id, Coordinate(43.8, -71.0))
        val endPoint = PathPoint(2, second.id, Coordinate(43.9, -71.0))
        val incoming = PathPoint(0, 0, Coordinate(44.0, -71.0))
        val snapshotTaken = CompletableDeferred<Unit>()
        val continueMerge = CompletableDeferred<Unit>()
        val waypoints = object : IWaypointRepo by mock<IWaypointRepo>() {
            private val rows = mutableMapOf(startPoint.id to startPoint, endPoint.id to endPoint)
            private var nextId = 3L

            override suspend fun add(value: PathPoint): Long {
                val id = if (value.id == 0L) nextId++ else value.id
                rows[id] = value.copy(id = id)
                return id
            }

            override suspend fun addAll(value: List<PathPoint>) {
                snapshotTaken.complete(Unit)
                continueMerge.await()
                for (point in value) add(point)
            }

            override suspend fun getAllInPaths(pathIds: List<Long>): List<PathPoint> =
                rows.values.filter { it.pathId in pathIds }.sortedBy { it.id }

            override suspend fun getLastInPath(pathId: Long): PathPoint? =
                getAllInPaths(listOf(pathId)).lastOrNull()

            override suspend fun getFirstInPath(pathId: Long): PathPoint? =
                getAllInPaths(listOf(pathId)).firstOrNull()

            override suspend fun getCountInPath(pathId: Long): Int =
                rows.values.count { it.pathId == pathId }

            override suspend fun deleteInPath(pathId: Long) {
                rows.values.removeAll { it.pathId == pathId }
            }
        }
        val preferences = mock<IPathPreferences>()
        whenever(preferences.defaultPathStyle).thenReturn(first.style)
        val cache = Preferences(MapSettings())
        cache.putLong("last_backtrack_path_id", first.id)
        val paths = PathService(repo, waypoints, preferences, cache)
        val previousNavigator = runCatching { DependencyRegistry.get<INavigator>() }.getOrNull()
        DependencyRegistry.addSingleton<INavigator>(mock())

        try {
            withTimeout(5000) {
                val merge = async { paths.mergePaths(first.id, second.id) }
                snapshotTaken.await()
                val record = async(start = CoroutineStart.UNDISPATCHED) { paths.addBacktrackPoint(incoming) }
                continueMerge.complete(Unit)
                val replacementId = merge.await()
                record.await()
                assertEquals(replacementId, paths.getBacktrackPathId())
                assertEquals(
                    listOf(startPoint.coordinate, endPoint.coordinate, incoming.coordinate),
                    paths.getWaypoints(replacementId).map { it.coordinate }
                )
                assertEquals(3, paths.getPath(replacementId)?.metadata?.waypoints)
            }
        } finally {
            if (previousNavigator == null) {
                DependencyRegistry.remove<INavigator>()
            } else {
                DependencyRegistry.addSingleton(previousNavigator)
            }
        }
    }
}
