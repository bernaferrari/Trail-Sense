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
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class PathMergeTest {
    @Test
    fun fixDuringMergeAppendsToReplacementPath() = runBlocking {
        val first = Path(1, "Recorded hike", PathStyle.default(), PathMetadata.empty)
        val second = first.copy(id = 2, name = "Approach")
        val replacement = first.copy(id = 3)
        val repo = mock<IPathRepo>()
        whenever(repo.get(first.id)).thenReturn(first)
        whenever(repo.get(second.id)).thenReturn(second)
        whenever(repo.get(replacement.id)).thenReturn(replacement)
        whenever(repo.add(any())).thenReturn(replacement.id)
        val snapshotTaken = CompletableDeferred<Unit>()
        val continueMerge = CompletableDeferred<Unit>()
        val stored = mock<IWaypointRepo>()
        val waypoints = object : IWaypointRepo by stored {
            override suspend fun addAll(value: List<PathPoint>) {
                snapshotTaken.complete(Unit)
                continueMerge.await()
            }
        }
        val preferences = mock<IPathPreferences>()
        whenever(preferences.defaultPathStyle).thenReturn(first.style)
        val cache = Preferences(MapSettings())
        cache.putLong("last_backtrack_path_id", first.id)
        val paths = PathService(repo, waypoints, preferences, cache)
        val incoming = PathPoint(0, 0, Coordinate(44.0, -71.0))
        val previousNavigator = runCatching { DependencyRegistry.get<INavigator>() }.getOrNull()
        DependencyRegistry.addSingleton<INavigator>(mock())

        try {
            withTimeout(5000) {
                val merge = async { paths.mergePaths(first.id, second.id) }
                snapshotTaken.await()
                val record = async(start = CoroutineStart.UNDISPATCHED) { paths.addBacktrackPoint(incoming) }
                continueMerge.complete(Unit)
                assertEquals(replacement.id, merge.await())
                record.await()
                verify(stored).add(incoming.copy(pathId = replacement.id))
                assertEquals(replacement.id, paths.getBacktrackPathId())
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
