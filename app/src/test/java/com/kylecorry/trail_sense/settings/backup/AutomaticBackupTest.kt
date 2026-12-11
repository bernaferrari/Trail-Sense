package com.kylecorry.trail_sense.settings.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kylecorry.trail_sense.shared.io.FileSubsystem
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

class AutomaticBackupTest {
    @Test
    fun onlyPrunesOlderAutomaticFiles() = runBlocking {
        fun document(name: String, isFile: Boolean = true): DocumentFile {
            val file = mock<DocumentFile>()
            val uri = mock<Uri>()
            whenever(file.uri).thenReturn(uri)
            whenever(file.name).thenReturn(name)
            whenever(file.isFile).thenReturn(isFile)
            return file
        }
        val directory = mock<DocumentFile>()
        val manual = document("trail-sense-1.zip")
        val folder = document(automaticBackupName(2), false)
        val old = document(automaticBackupName(9))
        val recent = document(automaticBackupName(10))
        val destination = document(automaticBackupName(11))
        whenever(directory.createFile("application/zip", automaticBackupName(11))).thenReturn(destination)
        whenever(directory.listFiles()).thenReturn(arrayOf(manual, folder, old, recent, destination))

        createAutomaticBackup(directory, automaticBackupName(11), 2) {}

        verify(old).delete()
        listOf(manual, folder, recent, destination).forEach { verify(it, never()).delete() }
    }

    @Test
    fun unavailableOutputFailsBackupAndLeavesPreviousCopiesAlone() {
        val context = mock<Context>()
        val files = mock<FileSubsystem>()
        val directory = mock<DocumentFile>()
        val destination = mock<DocumentFile>()
        val uri = mock<Uri>()
        whenever(destination.uri).thenReturn(uri)
        whenever(directory.createFile("application/zip", "trail-sense-auto-2.zip")).thenReturn(destination)
        runBlocking { whenever(files.output(uri)).thenReturn(null) }

        assertThrows(IOException::class.java) {
            runBlocking {
                createAutomaticBackup(directory, "trail-sense-auto-2.zip", 1, BackupService(context, files)::backup)
            }
        }

        verify(destination).delete()
        verify(directory, never()).listFiles()
    }
}
