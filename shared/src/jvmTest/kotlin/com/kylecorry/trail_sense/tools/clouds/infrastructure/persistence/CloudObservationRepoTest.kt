package com.kylecorry.trail_sense.tools.clouds.infrastructure.persistence

import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import com.kylecorry.trail_sense.main.persistence.jvmAppDatabase
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class CloudObservationRepoTest {
    @Test
    fun addObservationsStoresEverySelectedGenusAtTheSameTime() = runTest {
        val folder = Files.createTempDirectory("trail-sense-cloud-repo").toFile()
        val database = jvmAppDatabase(folder.resolve("app.sqlite").path)
        try {
            val repo = CloudRepo(database.cloudDao())
            val time = Instant.parse("2025-01-02T03:04:05Z")

            repo.addObservations(listOf(CloudGenus.Cumulus, null), time)

            val readings = repo.getAll()
            assertEquals(2, readings.size)
            assertEquals(setOf(CloudGenus.Cumulus, null), readings.map { it.value.genus }.toSet())
            assertEquals(List(2) { time }, readings.map { it.time })
        } finally {
            database.close()
            folder.deleteRecursively()
        }
    }
}
