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
    fun unavailableOutputFailsBackupAndLeavesPreviousCopiesAlone() {
        val context = mock<Context>()
        val files = mock<FileSubsystem>()
        val directory = mock<DocumentFile>()
        val destination = mock<DocumentFile>()
        val uri = mock<Uri>()
        whenever(destination.uri).thenReturn(uri)
        whenever(directory.createFile("application/zip", "trail-sense-2.zip")).thenReturn(destination)
        runBlocking { whenever(files.output(uri)).thenReturn(null) }

        assertThrows(IOException::class.java) {
            runBlocking {
                createAutomaticBackup(directory, "trail-sense-2.zip", 1, BackupService(context, files)::backup)
            }
        }

        verify(destination).delete()
        verify(directory, never()).listFiles()
    }
}
