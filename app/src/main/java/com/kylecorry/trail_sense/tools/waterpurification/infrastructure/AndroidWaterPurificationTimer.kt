package com.kylecorry.trail_sense.tools.waterpurification.infrastructure

import android.content.Context
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem

class AndroidWaterPurificationTimer(context: Context) : WaterPurificationTimer by WaterBoilCountdown(
    cache = PreferencesSubsystem.getInstance(context).preferences,
    supportsAlarmMode = true,
    schedule = { _, seconds -> WaterPurificationTimerService.start(context, seconds); true },
    cancel = { WaterPurificationTimerService.stop(context); true }
)
