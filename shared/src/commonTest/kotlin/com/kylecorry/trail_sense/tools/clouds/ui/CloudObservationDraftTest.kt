package com.kylecorry.trail_sense.tools.clouds.ui

import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

class CloudObservationDraftTest {
    @Test
    fun failedSaveKeepsDraftAndRetryPersistsOnce() = runTest {
        val time = Instant.parse("2025-03-01T12:00:00Z")
        var fail = true
        val writes = mutableListOf<Pair<List<CloudGenus?>, Instant>>()
        val draft = CloudObservationDraft { genera, at ->
            if (fail) error("disk full")
            writes += genera to at
        }

        draft.openManual()
        draft.setSelected(CloudGenus.Cirrus, true)
        draft.updateTime(time)

        assertFalse(draft.save())
        assertTrue(draft.isOpen)
        assertFalse(draft.isSaving)

        fail = false
        assertTrue(draft.save())
        assertFalse(draft.save())
        assertEquals(listOf<Pair<List<CloudGenus?>, Instant>>(listOf<CloudGenus?>(CloudGenus.Cirrus) to time), writes)
    }

    @Test
    fun completingStaleSaveDoesNotClearNewerDraftOrReportSuccess() = runTest {
        val time = Instant.parse("2025-03-01T12:00:00Z")
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val draft = CloudObservationDraft { _, _ ->
            started.complete(Unit)
            release.await()
        }

        draft.openManual()
        draft.setSelected(CloudGenus.Cirrus, true)
        draft.updateTime(time)
        val save = async { draft.save() }
        started.await()

        draft.close()
        draft.openManual()
        draft.setSelected(CloudGenus.Stratus, true)
        release.complete(Unit)

        assertFalse(save.await())
        assertTrue(draft.isOpen)
        assertFalse(draft.isSaving)
        assertEquals(
            listOf(CloudGenus.Stratus),
            draft.selection.filter { it.isSelected }.map { it.genus }
        )
    }

    @Test
    fun nullPhotoSwitchesToManualInput() = runTest {
        val draft = CloudObservationDraft { _, _ -> }

        assertFalse(draft.openPhoto { null })

        assertTrue(draft.isOpen)
        assertFalse(draft.isLoading)
        assertNull(draft.image)
        assertEquals(CloudGenus.entries.size + 1, draft.selection.size)
        assertTrue(draft.selection.none { it.isSelected })
        assertTrue(draft.selection.all { it.confidence == null })
    }
}
