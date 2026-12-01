package com.kylecorry.trail_sense.tools.paths.services

import android.content.Context
import android.widget.Toast
import com.kylecorry.luna.concurrency.onMain
import com.kylecorry.andromeda.permissions.Permissions
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.receivers.ServiceRestartAlerter
import com.kylecorry.trail_sense.settings.PreferenceKeys
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.events.EventData
import com.kylecorry.trail_sense.shared.events.ToolBroadcasts
import com.kylecorry.trail_sense.shared.extensions.tryStartForegroundOrNotify
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.permissions.canStartLocationForegroundService
import com.kylecorry.trail_sense.shared.permissions.isAppForeground
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.shared.preferences.onEachChange
import com.kylecorry.trail_sense.tools.paths.PathsToolRegistration
import com.kylecorry.trail_sense.tools.paths.domain.IPathService
import com.kylecorry.trail_sense.tools.paths.infrastructure.BacktrackLocationIssue
import com.kylecorry.trail_sense.tools.paths.infrastructure.BacktrackScheduler
import com.kylecorry.trail_sense.tools.paths.infrastructure.services.BacktrackService
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolService
import kotlin.time.Duration

class BacktrackToolService(private val context: Context) : ToolService {

    private val prefs = UserPreferences(context)
    private val sharedPreferences = PreferencesSubsystem.getInstance(context).preferences
    private val stateChangePrefKeys = listOf(
        PreferenceKeys.backtrackEnabled,
        PreferenceKeys.lowPowerMode,
        PreferenceKeys.lowPowerModeBacktrack
    )

    private val frequencyChangePrefKeys = listOf(
        PreferenceKeys.backtrackFrequency
    )

    override val id: String = PathsToolRegistration.SERVICE_BACKTRACK

    override val name: String = context.getString(R.string.backtrack)

    private val preferenceChanges = sharedPreferences.onEachChange { onPreferencesChanged(it) }

    override fun getFrequency(): Duration {
        return prefs.paths.backtrackRecordFrequency
    }

    override fun isRunning(): Boolean {
        return BacktrackService.isRunning
    }

    override fun isEnabled(): Boolean {
        return prefs.paths.backtrackEnabled
    }

    override fun isBlocked(): Boolean {
        return prefs.isLowPowerModeOn && prefs.lowPowerModeDisablesBacktrack
    }

    override suspend fun enable() {
        val issue = BacktrackLocationIssue.current(context)
        if (issue != null) {
            // Tiles can enable the service without going through the in-app permission dialog.
            onMain { Toast.makeText(context, issue.message, Toast.LENGTH_LONG).show() }
            return
        }

        if (!Permissions.canStartLocationForegroundService(context)) {
            ServiceRestartAlerter(context).alert()
            getAppService<Logger>().warn(
                TAG,
                "Cannot start backtrack: missing location permission for foreground service " +
                    "(app in foreground: ${isAppForeground()}, background location: ${Permissions.isBackgroundLocationEnabled(context)})"
            )
            return
        }

        prefs.paths.backtrackEnabled = true
        ToolBroadcasts.broadcast(PathsToolRegistration.BROADCAST_BACKTRACK_ENABLED)
        if (!isBlocked()) {
            start(true)
        }
    }

    override suspend fun disable() {
        prefs.paths.backtrackEnabled = false
        ToolBroadcasts.broadcast(PathsToolRegistration.BROADCAST_BACKTRACK_DISABLED)
        stop()
        getAppService<IPathService>().endBacktrackPath()
    }

    override suspend fun restart() {
        if (isEnabled() && !isBlocked()) {
            start(false)
        } else {
            stop()
        }
    }

    override suspend fun stop() {
        BacktrackScheduler.stop(context)
    }

    private suspend fun start(startNewPath: Boolean) {
        if (!isEnabled() || isBlocked()) {
            // Can't start
            return
        }

        if (isRunning()) {
            // Already running
            return
        }

        tryStartForegroundOrNotify(context) {
            BacktrackScheduler.start(context, startNewPath)
        }
    }

    private fun onPreferencesChanged(preference: String): Boolean {
        if (preference in stateChangePrefKeys) {
            ToolBroadcasts.broadcast(PathsToolRegistration.BROADCAST_BACKTRACK_STATE_CHANGED)
        }

        if (preference in frequencyChangePrefKeys) {
            ToolBroadcasts.broadcast(
                PathsToolRegistration.BROADCAST_BACKTRACK_FREQUENCY_CHANGED,
                EventData().apply {
                    putLong(PathsToolRegistration.BROADCAST_PARAM_BACKTRACK_FREQUENCY, prefs.paths.backtrackRecordFrequency.inWholeMilliseconds)
                }
            )
        }

        return true
    }

    protected fun finalize() {
        preferenceChanges.cancel()
    }

    companion object {
        private const val TAG = "BacktrackToolService"
    }
}
