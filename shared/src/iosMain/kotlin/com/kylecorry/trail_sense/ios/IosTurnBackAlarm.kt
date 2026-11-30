package com.kylecorry.trail_sense.ios

import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.return_time
import com.kylecorry.trail_sense.shared.generated.resources.turn_back_notification_title
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.tools.turn_back.ui.TurnBackAlarm
import kotlin.time.Instant

internal class IosTurnBackAlarm(
    private val scheduler: IosReminderScheduler,
    private val strings: AppStrings,
    private val useAlarm: () -> Boolean
) : TurnBackAlarm {
    override suspend fun start(turnBackTime: Instant, returnTime: Instant): Boolean {
        return scheduler.replace(
            "turn-back",
            listOf(
                IosReminder(turnBackTime, strings.get(Res.string.turn_back_notification_title)),
                IosReminder(returnTime, strings.get(Res.string.return_time))
            ),
            useAlarm()
        )
    }

    override suspend fun stop(): Boolean =
        scheduler.replace("turn-back", emptyList(), useAlarm = false)
}
