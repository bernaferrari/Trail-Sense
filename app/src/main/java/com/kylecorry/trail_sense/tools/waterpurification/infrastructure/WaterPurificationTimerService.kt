package com.kylecorry.trail_sense.tools.waterpurification.infrastructure

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.os.CountDownTimer
import androidx.core.app.NotificationCompat
import com.kylecorry.andromeda.background.services.AndromedaService
import com.kylecorry.andromeda.background.services.ForegroundInfo
import com.kylecorry.andromeda.core.cache.DependencyRegistry
import com.kylecorry.andromeda.core.system.Intents
import com.kylecorry.andromeda.notify.Notify
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.alerts.NotificationSubsystem
import com.kylecorry.trail_sense.shared.extensions.tryStartForegroundOrNotify
import com.kylecorry.trail_sense.shared.icons.trail.Cancel
import com.kylecorry.trail_sense.shared.icons.trail.ToolBoil
import com.kylecorry.trail_sense.shared.icons.trail.ToolBoilDone
import com.kylecorry.trail_sense.shared.icons.trail.TrailIcons
import com.kylecorry.trail_sense.shared.logging.Logger
import com.kylecorry.trail_sense.shared.navigation.NavigationUtils
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.notifications.action
import com.kylecorry.trail_sense.shared.notifications.alert
import com.kylecorry.trail_sense.shared.notifications.persistent
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.tools.waterpurification.WaterBoilTimerToolRegistration
import kotlin.time.Instant

class WaterPurificationTimerService : AndromedaService() {

    private var timer: CountDownTimer? = null
    private var deadlineMillis: Long? = null
    private var delivered = false

    private val cache by lazy { PreferencesSubsystem.getInstance(this).preferences }

    private val cancelAction by lazy {
        Notify.action(
            applicationContext,
            getString(android.R.string.cancel),
            WaterPurificationCancelReceiver.pendingIntent(applicationContext),
            TrailIcons.Cancel
        )
    }

    private val openIntent by lazy {
        NavigationUtils.pendingIntent(
            this@WaterPurificationTimerService,
            Route.WaterPurification
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        timer?.cancel()
        delivered = false
        deadlineMillis = intent?.getLongExtra(EXTRA_DEADLINE, 0L)?.takeIf { it > 0L }
            ?: cache.getInstant(WATER_PURIFICATION_END_TIME_KEY)?.toEpochMilliseconds()
        val end = deadlineMillis
        getAppService<Logger>().info(
            TAG,
            "Started (deadline: $end, restarted by system: ${intent == null})"
        )
        if (end == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        return tryStartForegroundOrNotify {
            super.onStartCommand(intent, flags, startId)
            timer = object : CountDownTimer((end - System.currentTimeMillis()).coerceAtLeast(0L), 1000L) {
                override fun onTick(millisUntilFinished: Long) = Unit
                override fun onFinish() = finish(end, startId)
            }.start()
            START_STICKY
        }
    }

    private fun finish(end: Long, startId: Int) {
        val savedEnd = cache.getInstant(WATER_PURIFICATION_END_TIME_KEY)?.toEpochMilliseconds()
        if (savedEnd == end) {
            clearWaterBoilCountdown(cache)
            stopForeground(STOP_FOREGROUND_DETACH)
            sendDoneNotification()
            delivered = true
        }
        stopSelf(startId)
    }

    private fun sendDoneNotification() {
        val prefs = DependencyRegistry.get<UserPreferences>()
        val useAlarm = prefs.waterBoilTimer.useAlarm
        val notificationChannel = if (useAlarm) {
            WaterBoilTimerToolRegistration.NOTIFICATION_CHANNEL_WATER_BOIL_TIMER_ALARM
        } else {
            WaterBoilTimerToolRegistration.NOTIFICATION_CHANNEL_WATER_BOIL_TIMER
        }
        val notification = Notify.alert(
            this@WaterPurificationTimerService,
            notificationChannel,
            getString(R.string.water_boil_timer_done_title),
            getString(R.string.water_boil_cool),
            TrailIcons.ToolBoilDone,
            group = NOTIFICATION_GROUP_WATER,
            intent = openIntent,
            isAlarm = useAlarm,
            category = NotificationCompat.CATEGORY_ALARM
        )
        DependencyRegistry.get<NotificationSubsystem>().send(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        getAppService<Logger>().info(TAG, "Stopped (completed: $delivered)")
        timer?.cancel()
        if (!delivered && deadlineMillis != null) {
            Notify.cancel(this, NOTIFICATION_ID)
        }
        super.onDestroy()
    }

    override fun getForegroundInfo(): ForegroundInfo {
        val ongoing = Notify.persistent(
            this,
            CHANNEL_ID,
            getString(R.string.water_boil_timer_title),
            getString(R.string.water_boil_verdict_running),
            TrailIcons.ToolBoil,
            group = NOTIFICATION_GROUP_WATER,
            actions = listOf(cancelAction),
            intent = openIntent,
            showForegroundImmediate = true
        )
        val notification = Notification.Builder.recoverBuilder(this, ongoing)
            .setWhen(checkNotNull(deadlineMillis))
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    companion object {

        const val CHANNEL_ID = "Water_Boil_Timer"
        const val NOTIFICATION_ID = 57293759
        private const val TAG = "WaterPurificationTimerService"
        private const val EXTRA_DEADLINE = "water_boil_deadline_millis"
        private const val NOTIFICATION_GROUP_WATER = "trail_sense_water"

        fun start(context: Context, end: Instant) {
            val intent = Intent(context, WaterPurificationTimerService::class.java)
                .putExtra(EXTRA_DEADLINE, end.toEpochMilliseconds())
            Intents.startService(context.applicationContext, intent, true)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WaterPurificationTimerService::class.java))
        }
    }
}
