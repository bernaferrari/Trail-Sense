package com.kylecorry.trail_sense.settings.backup

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.documentfile.provider.DocumentFile
import androidx.work.WorkerParameters
import com.kylecorry.andromeda.background.DailyWorker
import com.kylecorry.andromeda.background.OneTimeTaskScheduler
import com.kylecorry.andromeda.background.OneTimeTaskSchedulerFactory
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalTime

class BackupDailyWorker(context: Context, params: WorkerParameters) : DailyWorker(
    context,
    params,
    wakelockDuration = 1.minutes,
    tolerance = 6.hours,
    getPreferences = { PreferencesSubsystem.getInstance(context).preferences },
) {

    override fun isEnabled(context: Context): Boolean {
        val prefs = UserPreferences(context)
        return prefs.backup.isAutoBackupEnabled
    }

    override fun getScheduledTime(context: Context): LocalTime {
        return LocalTime(22, 0)
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun execute(context: Context) {
        val prefs = UserPreferences(context)
        val logger = getAppService<Logger>()
        val uri = prefs.backup.autoBackupUri
        if (uri == null) {
            logger.warn(TAG, "Automatic backup is enabled but no directory is set")
            return
        }
        val directory = DocumentFile.fromTreeUri(context, uri)
        if (directory == null || !directory.canWrite()) {
            logger.warn(TAG, "Unable to write to the automatic backup directory, alerting user")
            BackupFailedAlerter(context).alert()
            return
        }

        val start = SystemClock.elapsedRealtime()
        val removed = try {
            createAutomaticBackup(
                directory,
                automaticBackupName(Clock.System.now().epochSeconds),
                prefs.backup.autoBackupCount,
                BackupService(context)::backup
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error(TAG, "Automatic backup failed", e)
            BackupFailedAlerter(context).alert()
            throw e
        }

        logger.info(
            TAG,
            "Automatic backup created in ${SystemClock.elapsedRealtime() - start}ms, deleted $removed old backups"
        )
    }

    override val uniqueId: Int = UNIQUE_ID

    companion object {

        const val UNIQUE_ID = 21739812
        private const val TAG = "BackupDailyWorker"

        private fun getScheduler(context: Context): OneTimeTaskScheduler {
            return OneTimeTaskSchedulerFactory(context).deferrable(
                BackupDailyWorker::class.java,
                UNIQUE_ID
            )
        }

        fun start(context: Context) {
            getScheduler(context).start()
        }

        fun stop(context: Context) {
            getScheduler(context).cancel()
        }
    }
}

private const val AUTOMATIC_PREFIX = "trail-sense-auto-"
private val automaticBackupPattern = Regex("""$AUTOMATIC_PREFIX(\d+)\.zip""")

internal fun automaticBackupName(epochSeconds: Long) = "$AUTOMATIC_PREFIX$epochSeconds.zip"

/** Only a completed write can age out a previous backup. */
internal suspend fun createAutomaticBackup(
    directory: DocumentFile,
    filename: String,
    keepCount: Int,
    write: suspend (Uri) -> Unit
): Int {
    val destination = directory.createFile("application/zip", filename)
        ?: throw IOException("Unable to create the automatic backup file")
    var completed = false
    try {
        write(destination.uri)
        completed = true
    } finally {
        if (!completed) destination.delete()
    }
    val oldBackups = directory.listFiles()
        // Legacy automatic and manual backups have identical names. Neither is safe to prune.
        .filter { it.uri != destination.uri && it.isFile }
        .mapNotNull { file ->
            val timestamp = automaticBackupPattern.matchEntire(file.name.orEmpty())
                ?.groupValues?.get(1)?.toLongOrNull() ?: return@mapNotNull null
            file to timestamp
        }
        .sortedByDescending { it.second }
        .drop((keepCount - 1).coerceAtLeast(0))
    return oldBackups.count { (file, _) -> file.delete() }
}
