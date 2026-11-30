package com.kylecorry.trail_sense.tools.whistle.quickactions

import com.kylecorry.trail_sense.shared.views.compose.AndroidDestinationHost
import androidx.lifecycle.lifecycleScope

import com.kylecorry.trail_sense.shared.icons.trail.*
import android.annotation.SuppressLint
import android.util.Log
import com.kylecorry.luna.concurrency.onDefault
import com.kylecorry.luna.concurrency.onMain
import com.kylecorry.andromeda.sound.SoundPlayer
import com.kylecorry.trail_sense.shared.QuickActionButton
import com.kylecorry.trail_sense.shared.quickactions.QuickActionButtonView
import com.kylecorry.trail_sense.tools.whistle.infrastructure.Whistle
import kotlinx.coroutines.launch

class QuickActionWhistle(btn: QuickActionButtonView, host: AndroidDestinationHost) :
    QuickActionButton(btn, host) {

    private var whistle: SoundPlayer? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()

        host.lifecycleOwner.lifecycleScope.launch {
            onDefault {
                try {
                    whistle = Whistle()
                } catch (e: Exception) {
                    Log.w("Whistle", "Could not open audio output", e)
                    // The whistle couldn't be instantiated
                    onMain {
                        button.isVisible = false
                    }
                }
            }
        }

        setIcon(TrailIcons.ToolWhistle)
        button.setOnPressListener { pressed ->
            if (pressed) whistle?.on() else whistle?.off()
            isRunning = pressed
            setState(pressed)
        }
    }

    override fun onResume() {
        super.onResume()
        setState(false)
    }

    override fun onPause() {
        super.onPause()
        whistle?.off()
        isRunning = false
    }

    override fun onDestroy() {
        super.onDestroy()
        whistle?.release()
        isRunning = false
    }

    companion object {
        var isRunning = false
            private set
    }

}
