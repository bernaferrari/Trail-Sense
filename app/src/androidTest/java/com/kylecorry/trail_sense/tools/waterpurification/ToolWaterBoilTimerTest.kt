package com.kylecorry.trail_sense.tools.waterpurification

import android.app.Notification
import android.content.Intent
import androidx.core.content.ContextCompat
import com.kylecorry.andromeda.notify.Notify
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.test_utils.TestUtils
import com.kylecorry.trail_sense.test_utils.views.id
import com.kylecorry.trail_sense.test_utils.AutomationLibrary
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.GPS_WAIT_FOR_TIMEOUT
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.click
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.hasText
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.not
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.scrollUntil
import com.kylecorry.trail_sense.test_utils.AutomationLibrary.string
import com.kylecorry.trail_sense.test_utils.ToolTestBase
import com.kylecorry.trail_sense.test_utils.notifications.hasTitle
import com.kylecorry.trail_sense.test_utils.notifications.notification
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolIds
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WATER_PURIFICATION_DURATION_SECONDS_KEY
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WATER_PURIFICATION_END_TIME_KEY
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.WaterPurificationTimerService
import com.kylecorry.trail_sense.tools.waterpurification.infrastructure.clearWaterBoilCountdown
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

class ToolWaterBoilTimerTest : ToolTestBase(ToolIds.WATER_BOIL_TIMER) {

    private val dial = id("water_boil_dial")

    @Test
    fun verifyBasicFunctionality() {
        // Auto
        hasText(string(R.string.auto), exact = true)
        hasText(dial, Regex("[13]:00"), waitForTime = GPS_WAIT_FOR_TIMEOUT)

        // Select 3 minutes
        click("3m", exact = true)
        hasText(dial, Regex("3:00"))

        // Select 1 minute
        click("1m", exact = true)
        hasText(dial, Regex("1:00"))

        // Start the timer
        scrollUntil { click(string(R.string.start), exact = true) }

        // Verify it is started
        hasText(string(android.R.string.cancel), exact = true)
        hasText(dial, Regex("1:00|0:[0-5]\\d"))

        // TODO: Figure out how to check this on staging builds
        if (AutomationLibrary.packageName == null) {
            notification(WaterPurificationTimerService.NOTIFICATION_ID).hasTitle(R.string.water_boil_timer_title)
        }

        // Cancel the timer
        click(string(android.R.string.cancel), exact = true)

        // Verify it is stopped
        hasText(string(R.string.start), exact = true)
        hasText(dial, Regex("1:00"))

        // TODO: Figure out how to check this on staging builds
        if (AutomationLibrary.packageName == null) {
            not { notification(WaterPurificationTimerService.NOTIFICATION_ID) }
        }
    }

    @Test
    fun restoredServiceUsesTheSavedDeadline() {
        assumeFalse(isStagingBuild)
        val context = TestUtils.context
        val cache = PreferencesSubsystem.getInstance(context).preferences
        val end = Clock.System.now() + 10.seconds
        val id = WaterPurificationTimerService.NOTIFICATION_ID
        try {
            cache.putLong(WATER_PURIFICATION_DURATION_SECONDS_KEY, 180L)
            cache.putInstant(WATER_PURIFICATION_END_TIME_KEY, end)
            ContextCompat.startForegroundService(
                context,
                Intent(context, WaterPurificationTimerService::class.java)
            )
            TestUtils.waitFor(8_000) {
                val active = notification(id).hasTitle(R.string.water_boil_timer_title).notification.notification
                assertEquals(end.toEpochMilliseconds(), active.`when`)
                assertTrue(active.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
                assertTrue(active.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
            }
            hasText(dial, Regex("0:00"), waitForTime = 15_000)
            TestUtils.waitFor {
                val finished = notification(id).hasTitle(R.string.water_boil_timer_done_title).notification.notification
                assertEquals(
                    context.getString(R.string.water_boil_cool),
                    finished.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                )
            }
            assertNull(cache.getInstant(WATER_PURIFICATION_END_TIME_KEY))
        } finally {
            WaterPurificationTimerService.stop(context)
            clearWaterBoilCountdown(cache)
            Notify.cancel(context, id)
        }
    }
}
