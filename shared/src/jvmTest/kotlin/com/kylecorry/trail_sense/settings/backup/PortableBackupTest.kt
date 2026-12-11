package com.kylecorry.trail_sense.settings.backup

import com.kylecorry.andromeda.files.FileStorage
import com.kylecorry.trail_sense.main.persistence.jvmAppDatabase
import com.kylecorry.trail_sense.tools.notes.infrastructure.NoteEntity
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.copyTo
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class PortableBackupTest {
    @Test
    fun restoresNotesAndFilesAndKeepsExistingDataForInvalidArchives() = runTest {
        val originalFolder = Files.createTempDirectory("trail-sense-backup-source").toFile()
        val destinationFolder = Files.createTempDirectory("trail-sense-backup-destination").toFile()
        val originalFiles = FileStorage(originalFolder.path.toPath())
        val destinationFiles = FileStorage(destinationFolder.path.toPath())
        val original = jvmAppDatabase(originalFolder.resolve("app.sqlite").path)
        val destination = jvmAppDatabase(destinationFolder.resolve("app.sqlite").path)
        try {
            val id = original.noteDao().insert(NoteEntity("Trail", "Made it", 123))
            val map = "offline_maps/fixture.geojson"
            originalFiles.writeText(map, "test map content")
            val backup = FilePortableBackup(original, originalFiles)
            val archive = PlatformFile(originalFolder.resolve("backup.zip").path)
            backup.exportTo { it.copyTo(archive) }
            val restore = FilePortableBackup(destination, destinationFiles)
            val previousId = destination.noteDao().insert(NoteEntity("Old note", null, 456))

            val invalid = originalFolder.resolve("invalid.zip")
            invalid.writeBytes(byteArrayOf(1, 2, 3))
            assertFails { restore.restore(PlatformFile(invalid.path)) }
            assertEquals("Old note", destination.noteDao().get(previousId)?.title)
            assertFalse(destinationFiles.exists(map))

            restore.restore(archive)
            assertEquals("Trail", destination.noteDao().get(id)?.title)
            assertEquals("test map content", destinationFiles.readText(map))
            restore.restore(archive)
            assertTrue(destinationFiles.exists(map))

            // A valid ZIP with a small compressed size can still exceed restore's entry limit.
            repeat(5000) { originalFiles.writeText("field_guide/$it.webp", "fixture") }
            var shared = false
            val failure = assertFailsWith<IllegalArgumentException> { backup.exportTo { shared = true } }
            assertEquals("Too many entries in portable backup", failure.message)
            assertFalse(shared)
        } finally {
            original.close()
            destination.close()
            originalFolder.deleteRecursively()
            destinationFolder.deleteRecursively()
        }
    }
}
