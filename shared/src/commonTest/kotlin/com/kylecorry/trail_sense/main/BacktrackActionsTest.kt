package com.kylecorry.trail_sense.main

import com.kylecorry.andromeda.device.LocationReading
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

private class FakeToolService : ToolService {
    override val id = "backtrack"
    override val name = "Backtrack"
    var running = false
    var enabled = false
    override fun getFrequency(): Duration = Duration.ZERO
    override fun isRunning(): Boolean = running
    override fun isEnabled(): Boolean = enabled
    override fun isBlocked(): Boolean = false
    override suspend fun enable() {
        enabled = true
        running = true
    }
    override suspend fun disable() {
        enabled = false
        running = false
    }
    override suspend fun restart() {
        if (enabled) running = true
    }
    override suspend fun stop() {
        running = false
    }
}

class BacktrackActionsTest {
    private val fix = LocationReading(Coordinate(40.0, -73.0), null, 3f)

    @Test
    fun stopDoesNotWaitForOrCancelAnActiveMarkAndDuplicateMarksAreRejected() = runTest {
        val service = FakeToolService()
        val locateStarted = CompletableDeferred<Unit>()
        val releaseFix = CompletableDeferred<LocationReading>()
        var locateCalls = 0
        val stored = mutableListOf<Long>()
        val actions = BacktrackActions(
            service,
            requestLocation = { true },
            locate = {
                locateCalls++
                locateStarted.complete(Unit)
                releaseFix.await()
            },
            store = {
                stored.add(42L)
                42L
            }
        )

        assertTrue(actions.start())
        val markJob = launch { actions.mark() }
        locateStarted.await()
        actions.stop()

        assertFalse(service.isRunning())
        assertFalse(markJob.isCompleted)
        assertNull(actions.mark())
        assertEquals(1, locateCalls)

        releaseFix.complete(fix)
        markJob.join()
        assertEquals(listOf(42L), stored)
    }

    @Test
    fun stopBeforePermissionResolutionPreventsAStaleStart() = runTest {
        val service = FakeToolService()
        val permissionStarted = CompletableDeferred<Unit>()
        val grantPermission = CompletableDeferred<Boolean>()
        val actions = BacktrackActions(
            service,
            requestLocation = {
                permissionStarted.complete(Unit)
                grantPermission.await()
            },
            locate = { null },
            store = { 0L }
        )

        val startJob = async { actions.start() }
        permissionStarted.await()
        actions.stop()
        grantPermission.complete(true)

        assertFalse(startJob.await())
        assertFalse(service.isEnabled())
        assertFalse(service.isRunning())
    }

    @Test
    fun nullFixStoresNothingAndCancellationReleasesTheMarkerSlot() = runTest {
        val stored = mutableListOf<LocationReading>()
        val actions = BacktrackActions(
            FakeToolService(),
            requestLocation = { true },
            locate = { null },
            store = {
                stored.add(it)
                7L
            }
        )

        assertNull(actions.mark())
        assertTrue(stored.isEmpty())

        val locateStarted = CompletableDeferred<Unit>()
        val holdFix = CompletableDeferred<Unit>()
        var waiting = true
        val cancellableActions = BacktrackActions(
            FakeToolService(),
            requestLocation = { true },
            locate = {
                if (waiting) {
                    locateStarted.complete(Unit)
                    holdFix.await()
                }
                fix
            },
            store = {
                stored.add(it)
                8L
            }
        )
        val cancelledMark = launch { cancellableActions.mark() }
        locateStarted.await()
        cancelledMark.cancelAndJoin()

        waiting = false
        holdFix.complete(Unit)
        assertEquals(8L, cancellableActions.mark())
        assertEquals(listOf(fix), stored)
    }
}
