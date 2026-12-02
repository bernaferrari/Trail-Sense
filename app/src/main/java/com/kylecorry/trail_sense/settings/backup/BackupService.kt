package com.kylecorry.trail_sense.settings.backup

import android.content.Context
import android.net.Uri
import com.kylecorry.andromeda.core.system.AppData
import com.kylecorry.andromeda.core.system.Package
import com.kylecorry.andromeda.files.CacheFileSystem
import com.kylecorry.andromeda.files.ZipUtils
import com.kylecorry.luna.concurrency.onIO
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.main.persistence.AndroidAppDatabase
import com.kylecorry.trail_sense.receivers.TrailSenseServiceUtils
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.io.FileSubsystem
import com.kylecorry.trail_sense.shared.map_layers.tiles.infrastructure.persistance.CachedTileRepo
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BackupService(
    private val context: Context,
    private val fileSubsystem: FileSubsystem = FileSubsystem.getInstance(context)
) {
    suspend fun backup(destination: Uri): Unit = onIO {
        operation.withLock {
            val output = fileSubsystem.output(destination) ?: throw IOException("Unable to open backup destination")
            output.use { writeBackup(it) }
        }
    }

    private suspend fun writeBackup(output: OutputStream) {
        val preferences = getAppService<UserPreferences>()
        val files = AppData.getFilesDirectory(context)
        val databases = AppData.getDatabaseDirectory(context, "trail_sense")
        val settings = AppData.getSharedPrefsDirectory(context)
        // Keep the marker outside the backed-up files so it occurs exactly once.
        val version = File(context.cacheDir, "app-version-${Package.getVersionCode(context)}.txt")
        version.createNewFile()
        try {
            AndroidAppDatabase.createCheckpoint(context)
            val excluded = listOfNotNull(
                fileSubsystem.getDirectory("dem"),
                AppData.getSharedPrefsFile(context, "${context.packageName}_widget_preferences"),
                fileSubsystem.getDirectory("offline_maps").takeUnless { preferences.backup.includeMapsforgeMaps }
            )
            ZipUtils.zip(output, version, files, databases, settings, excludedFiles = excluded)
        } finally {
            version.delete()
        }
    }

    suspend fun restore(source: Uri, onProgress: ((Float) -> Unit)? = null): Unit = onIO {
        operation.withLock {
            val workspace = workspace(context)
            workspace.prepare()
            try {
                val input = fileSubsystem.stream(source) ?: throw IOException("Unable to open backup source")
                input.use { stream -> workspace.archive.outputStream().use { stream.copyTo(it) } }
                workspace.extract(Package.getVersionCode(context), context.packageName, onProgress)
                var databaseClosed = false
                try {
                    TrailSenseServiceUtils.stopServices(context)
                    AndroidAppDatabase.close()
                    databaseClosed = true
                    workspace.install()
                } catch (e: IOException) {
                    if (databaseClosed) throw RestartAfterRollbackException(e)
                    throw e
                } finally {
                    if (!databaseClosed) TrailSenseServiceUtils.restartServices(context)
                }
                CacheFileSystem(context).delete(CachedTileRepo.TILES_FOLDER, true)
            } finally {
                workspace.recover()
            }
        }
    }

    class RestartAfterRollbackException(cause: IOException) : IOException(cause)

    companion object {
        private val operation = Mutex()

        private fun workspace(context: Context): AndroidBackupArchive {
            val root = AppData.getDataDirectory(context)
            return AndroidBackupArchive(root, File(context.noBackupFilesDir, "restore-workspace"))
        }

        fun recoverInterruptedRestore(context: Context) {
            workspace(context).recover()
        }
    }
}
