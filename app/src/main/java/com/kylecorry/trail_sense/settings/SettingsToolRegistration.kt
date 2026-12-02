package com.kylecorry.trail_sense.settings

import com.kylecorry.trail_sense.tools.tools.infrastructure.diagnostics.ToolDiagnosticFactory

import android.content.Context
import com.kylecorry.andromeda.notify.Notify
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.receivers.ServiceRestartAlerter
import com.kylecorry.trail_sense.settings.backup.AutomaticBackupDiagnosticScanner
import com.kylecorry.trail_sense.settings.backup.BackupFailedAlerter
import com.kylecorry.trail_sense.settings.backup.BackupToolService
import com.kylecorry.trail_sense.settings.quickactions.QuickActionSettings
import com.kylecorry.trail_sense.shared.icons.trail.*
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.sensors.SensorService
import com.kylecorry.trail_sense.shared.text.RawTexts
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tool
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolBroadcast
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCategory
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolNotificationChannel
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolQuickAction
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolRegistration
import com.kylecorry.trail_sense.tools.tools.infrastructure.diagnostics.ToolDiagnostic
import com.kylecorry.trail_sense.tools.tools.quickactions.QuickActionToolWidgets
import com.kylecorry.trail_sense.tools.tools.services.WidgetUpdateToolService

object SettingsToolRegistration : ToolRegistration {
    override fun getTool(context: Context): Tool {
        return Tool(
            ToolIds.SETTINGS,
            context.getString(R.string.settings),
            TrailIcons.Settings,
            Route.Settings,
            ToolCategory.Other,
            guideId = RawTexts.guide_tool_settings,
            additionalRoutes = listOf(
                Route.UnitSettings::class,
                Route.AppearanceSettings::class,
                Route.PrivacySettings::class,
                Route.ExperimentalSettings::class,
                Route.ErrorSettings::class,
                Route.SensorSettings::class,
                Route.Licenses::class,
                Route.CellSignalSettings::class,
                Route.CalibrateCompass::class,
                Route.CalibrateAltimeter::class,
                Route.CalibrateGps::class,
                Route.CalibrateBarometer::class,
                Route.ThermometerSettings::class,
                Route.CameraSettings::class,
                Route.ToolsSettings::class,
                Route.BackupSettings::class
                // TODO: Add all the tool settings
            ),
            notificationChannels = listOf(
                ToolNotificationChannel(
                    ServiceRestartAlerter.CHANNEL_SERVICE_RESTART,
                    context.getString(R.string.service_restart),
                    context.getString(R.string.service_restart_channel_description),
                    Notify.CHANNEL_IMPORTANCE_LOW,
                    true
                ),
                ToolNotificationChannel(
                    BackupFailedAlerter.CHANNEL_BACKUP_FAILED,
                    context.getString(R.string.backup_failed),
                    context.getString(R.string.backup_failed),
                    Notify.CHANNEL_IMPORTANCE_LOW,
                    true
                )
            ),
            quickActions = listOf(
                ToolQuickAction(
                    ToolIds.QUICK_ACTION_SETTINGS,
                    context.getString(R.string.settings),
                    ::QuickActionSettings
                ),
                ToolQuickAction(
                    ToolIds.QUICK_ACTION_TOOL_WIDGETS,
                    context.getString(R.string.widgets),
                    ::QuickActionToolWidgets
                )
            ),
            services = listOf(
                BackupToolService(context),
                WidgetUpdateToolService(context)
            ),
            diagnostics = listOf(
                ToolDiagnosticFactory.externalStorage(context),
                ToolDiagnostic(
                    "settings-auto-backup",
                    context.getString(R.string.automatic_backup),
                    scanner = AutomaticBackupDiagnosticScanner()
                )
            ),
            broadcasts = listOf(
                ToolBroadcast(
                    BROADCAST_UPDATE_IN_APP_WIDGET,
                    "Update in-app widget"
                )
            ),
            singletons = listOf(
                { getAppService<SensorService>() }
            )
        )
    }

    const val SERVICE_AUTO_BACKUP = "settings-service-auto-backup"
    const val SERVICE_WIDGET_UPDATER = "settings-service-widget-updater"

    const val BROADCAST_UPDATE_IN_APP_WIDGET = "settings-broadcast-update-in-app-widget"
}
