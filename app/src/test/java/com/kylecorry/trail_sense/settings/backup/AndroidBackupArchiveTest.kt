package com.kylecorry.trail_sense.settings.backup

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AndroidBackupArchiveTest {
    @TempDir
    lateinit var root: File

    private val workspace get() = root.resolve("no_backup/restore-workspace")
    private val backup get() = AndroidBackupArchive(root, workspace)

    @Test
    fun restoresEveryEntryWithVersionMarkerLastAndPreservesExcludedFiles() {
        write("files/offline_maps/keep.map", "kept")
        write("databases/trail_sense-wal", "stale journal")
        write("shared_prefs/widget_preferences.xml", "current widget")
        val archive = backup
        archive.prepare()
        ZipOutputStream(archive.archive.outputStream()).use { zip ->
            repeat(1010) { zip.add("files/photos/$it", it.toString()) }
            zip.add("databases/trail_sense", "restored data")
            zip.add("shared_prefs/com.kylecorry.trail_sense_debug_preferences.xml", "settings")
            zip.add("app-version-10.txt", "")
        }

        archive.extract(10, "com.kylecorry.trail_sense", null)
        archive.install()
        archive.recover()

        repeat(1010) { assertEquals(it.toString(), root.resolve("files/photos/$it").readText()) }
        assertEquals("kept", root.resolve("files/offline_maps/keep.map").readText())
        assertEquals("restored data", root.resolve("databases/trail_sense").readText())
        assertFalse(root.resolve("databases/trail_sense-wal").exists())
        assertEquals("settings", root.resolve("shared_prefs/com.kylecorry.trail_sense_preferences.xml").readText())
        assertEquals("current widget", root.resolve("shared_prefs/widget_preferences.xml").readText())
        assertFalse(workspace.exists())
    }

    @Test
    fun rejectsAnIncompleteBackupBeforeChangingLiveData() {
        write("shared_prefs/original.xml", "my settings")
        val archive = backup
        archive.prepare()
        ZipOutputStream(archive.archive.outputStream()).use { zip ->
            zip.add("files/photo", "new")
            zip.add("app-version-10.txt", "")
        }
        assertThrows(AndroidBackupArchive.InvalidBackupException::class.java) {
            archive.extract(10, "com.kylecorry.trail_sense", null)
        }
        archive.recover()
        assertEquals("my settings", root.resolve("shared_prefs/original.xml").readText())
        assertFalse(root.resolve("files/photo").exists())
    }

    @Test
    fun damagedArchiveLeavesDatabaseAndSettingsIntact() {
        write("databases/trail_sense", "my database")
        write("shared_prefs/original.xml", "my settings")
        val archive = backup
        archive.prepare()
        ZipOutputStream(archive.archive.outputStream()).use { zip ->
            zip.add("app-version-10.txt", "")
            zip.add("databases/trail_sense", "replacement")
        }
        val bytes = archive.archive.readBytes()
        archive.archive.writeBytes(bytes.copyOf(bytes.size - 12))

        assertThrows(IOException::class.java) {
            archive.extract(10, "com.kylecorry.trail_sense", null)
        }
        archive.recover()
        assertEquals("my database", root.resolve("databases/trail_sense").readText())
        assertEquals("my settings", root.resolve("shared_prefs/original.xml").readText())
    }

    @Test
    fun rollsBackInterruptedInstallationBeforeReopeningData() {
        val old = "no_backup/restore-workspace/previous/0"
        val staged = "no_backup/restore-workspace/staged/databases/trail_sense"
        val live = "databases/trail_sense"
        write(old, "previous data")
        write(live, "new data")
        workspace.resolve("staged/databases").mkdirs()

        DataOutputStream(workspace.resolve("pending").outputStream()).use {
            it.writeInt(2)
            it.writeUTF(live)
            it.writeUTF(old)
            it.writeUTF(staged)
            it.writeUTF(live)
        }

        backup.recover()
        backup.recover()
        assertEquals("previous data", root.resolve(live).readText())
        assertFalse(workspace.exists())
    }

    private fun write(path: String, text: String) {
        val target = root.resolve(path)
        target.parentFile!!.mkdirs()
        target.writeText(text)
    }

    private fun ZipOutputStream.add(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray())
        closeEntry()
    }
}
