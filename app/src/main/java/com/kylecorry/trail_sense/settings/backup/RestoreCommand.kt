package com.kylecorry.trail_sense.settings.backup

import android.content.Context
import android.net.Uri
import com.kylecorry.andromeda.core.system.CurrentApp
import com.kylecorry.luna.result.getOrNull
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.commands.CoroutineCommand
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.trail_sense.shared.dialogs.CoroutineAlerts
import com.kylecorry.trail_sense.shared.dialogs.dialog
import com.kylecorry.trail_sense.shared.dialogs.snackbar
import com.kylecorry.trail_sense.shared.dialogs.withProgress
import com.kylecorry.trail_sense.shared.io.UriPicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class RestoreCommand(private val context: Context, private val uriPicker: UriPicker) :
    CoroutineCommand {

    private val logger = getAppService<Logger>()
    private val backupService = BackupService(context)

    override suspend fun execute() {
        // Alert the user before continuing
        val isCancelled = CoroutineAlerts.dialog(
            context,
            context.getString(R.string.restore),
            context.getString(R.string.restore_disclaimer, context.getString(R.string.app_name)),
            okText = context.getString(R.string.restore)
        )

        if (isCancelled) return

        // Select the source file
        val source = uriPicker.open(listOf("application/zip")).getOrNull() ?: return

        // Commit and restart belong to the same operation even if this settings screen goes away.
        withContext(NonCancellable) { restoreAndRestart(source) }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun restoreAndRestart(source: Uri) {
        try {
            Alerts.withProgress(
                context,
                context.getString(R.string.restoring_loading_message)
            ) { setProgress ->
                backupService.restore(source, setProgress)
            }

            Alerts.snackbar(
                context,
                context.getString(R.string.restore_complete_message),
                short = false
            )
            // Restart the app
            CurrentApp.restart(context)
        } catch (e: AndroidBackupArchive.InvalidBackupException) {
            logger.warn("RestoreCommand", "Invalid backup archive", e)
            Alerts.snackbar(context, context.getString(R.string.invalid_backup_file))
        } catch (e: AndroidBackupArchive.NewerBackupException) {
            logger.warn("RestoreCommand", "Backup requires a newer app version", e)
            Alerts.snackbar(
                context,
                context.getString(
                    R.string.restore_failure_newer_version,
                    context.getString(R.string.app_name)
                )
            )
        } catch (e: BackupService.RestartAfterRollbackException) {
            logger.error("RestoreCommand", "Restore failed while installing backup data", e)
            // Repositories in the running process still hold the closed Room instance.
            CoroutineAlerts.dialog(
                context,
                context.getString(R.string.restore),
                context.getString(R.string.restore_failed_restart),
                okText = context.getString(R.string.restart_app),
                cancelText = null,
                cancelable = false
            )
            CurrentApp.restart(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("RestoreCommand", "Unable to restore backup", e)
            Alerts.snackbar(context, context.getString(R.string.restore_failed))
        }
    }
}
