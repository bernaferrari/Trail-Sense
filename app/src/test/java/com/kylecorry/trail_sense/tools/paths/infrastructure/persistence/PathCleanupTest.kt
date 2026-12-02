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

class PathCleanupTest {
    @Test
    fun fixArrivingWhileAnEmptyTemporaryPathIsBeingRemovedIsRetained() = runBlocking {
        val old = Path(1, null, PathStyle.default(), PathMetadata.empty, temporary = true)
        val repo = object : IPathRepo by mock<IPathRepo>() {
            val rows = mutableMapOf(old.id to old)
            override suspend fun getAll() = rows.values.toList()
            override suspend fun get(id: Long) = rows[id]
            override suspend fun delete(value: Path) { rows.remove(value.id) }
            override suspend fun add(value: Path): Long {
                val id = if (value.id == 0L) 2L else value.id
                rows[id] = value.copy(id = id)
                return id
            }
        }
        val checking = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val waypoints = object : IWaypointRepo by mock<IWaypointRepo>() {
            val rows = mutableListOf<PathPoint>()
            override suspend fun getCountInPath(pathId: Long): Int {
                if (pathId == old.id && checking.complete(Unit)) resume.await()
                return rows.count { it.pathId == pathId }
            }
            override suspend fun deleteInPath(pathId: Long) { rows.removeAll { it.pathId == pathId } }
            override suspend fun add(value: PathPoint): Long {
                rows.add(value.copy(id = 1L))
                return 1L
            }
            override suspend fun getAllInPaths(pathIds: List<Long>) = rows.filter { it.pathId in pathIds }
        }
        val prefs = mock<IPathPreferences>()
        whenever(prefs.defaultPathStyle).thenReturn(old.style)
        val cache = Preferences(MapSettings())
        cache.putLong("last_backtrack_path_id", old.id)
        val paths = PathService(repo, waypoints, prefs, cache)
        val previous = runCatching { DependencyRegistry.get<INavigator>() }.getOrNull()
        DependencyRegistry.addSingleton<INavigator>(mock())
        try {
            withTimeout(5000) {
                val clean = async { paths.clean() }
                checking.await()
                val incoming = Coordinate(44.0, -71.0)
                val record = async(start = CoroutineStart.UNDISPATCHED) {
                    paths.addBacktrackPoint(PathPoint(0, 0, incoming))
                }
                resume.complete(Unit)
                clean.await()
                record.await()
                val activeId = requireNotNull(paths.getBacktrackPathId())
                assertEquals(listOf(incoming), paths.getWaypoints(activeId).map { it.coordinate })
                assertEquals(1, paths.getPath(activeId)?.metadata?.waypoints)
            }
        } finally {
            if (previous == null) DependencyRegistry.remove<INavigator>() else DependencyRegistry.addSingleton(previous)
        }
    }
}
