package com.kylecorry.trail_sense.tools.pedometer.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RecentStepHistoryTest {
    private val start = Instant.parse("2026-03-29T00:00:00Z")
    private fun hour(offset: Int, steps: Long) =
        HourlyStepCount(start + offset.hours, start + (offset + 1).hours, steps)

    @Test
    fun replacesCoveredHoursWithoutAddingDuplicateSteps() = runTest {
        val reads = mutableListOf<Pair<Instant, Instant>>()
        val history = RecentStepHistory({ true }) { from, to ->
            reads += from to to
            when (from) {
                start -> 30L
                start + 1.hours -> 0L
                else -> null
            }
        }
        val now = start + 2.hours + 10.minutes
        val recorded = listOf(hour(-168, 11), hour(0, 10), hour(1, 5), hour(2, 2), hour(3, 0))

        assertEquals(listOf(11L, 30L, 0L, 2L, 0L), history.resolve(recorded, now, 30.days).map { it.steps })
        assertEquals(
            listOf(start to start + 1.hours, start + 1.hours to start + 2.hours, start + 2.hours to now),
            reads
        )
    }

    @Test
    fun honorsRetentionAndDiscardsCachedReadingsWhenAccessIsRevoked() = runTest {
        var authorized = true
        var next = 20L
        val history = RecentStepHistory({ authorized }) { _, _ -> next++ }
        val recorded = listOf(hour(-1, 4), hour(0, 6))
        val now = start + 1.hours

        assertEquals(listOf(4L, 20L), history.resolve(recorded, now, 1.hours).map { it.steps })
        assertEquals(listOf(4L, 20L), history.resolve(recorded, now, 1.hours).map { it.steps })
        authorized = false
        assertEquals(recorded, history.resolve(recorded, now, 1.hours))
        authorized = true
        assertEquals(listOf(4L, 21L), history.resolve(recorded, now, 1.hours).map { it.steps })
    }
}
