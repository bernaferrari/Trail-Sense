package com.kylecorry.trail_sense.tools.navigation.ui

import android.util.Log
import com.kylecorry.trail_sense.shared.camera.CameraScaleType
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.andromeda.camera.AndroidCamera
import com.kylecorry.luna.concurrency.CoroutineQueueRunner
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.shared.views.CameraState
import com.kylecorry.trail_sense.tools.flashlight.domain.FlashlightMode
import com.kylecorry.trail_sense.tools.flashlight.infrastructure.FlashlightSubsystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.kylecorry.trail_sense.shared.dialogs.snackbar

class SightingCompassView(
    private val camera: CameraState,
    private val compass: LinearCompassView,
    private val onClick: () -> Unit = {}
) {

    private val prefs by lazy {
        PreferencesSubsystem.getInstance(camera.context).preferences
    }

    private var _isRunning = false

    private val scope = CoroutineScope(Dispatchers.Default)
    private val zoomRunner = CoroutineQueueRunner(1, dispatcher = Dispatchers.IO)
    private val fovRunner = CoroutineQueueRunner(1, dispatcher = Dispatchers.Default)

    init {
        camera.setShowTorch(false)
        camera.setScaleType(CameraScaleType.Fill)
    }

    fun start() {
        if (!AndroidCamera.isAvailable(camera.context)) {
            return
        }
        try {
            camera.start(
                readFrames = false,
                shouldStabilizePreview = false
            )
        } catch (e: Exception) {
            Log.w("SightingCompass", "Could not start the sightline camera", e)
            Alerts.snackbar(camera.context, camera.context.getString(R.string.no_camera_access))
            stop()
            return
        }

        _isRunning = true

        camera.setOnZoomChangeListener {
            scope.launch {
                zoomRunner.enqueue {
                    prefs.putFloat(CACHE_CAMERA_ZOOM, it)
                }
            }
        }

        camera.setOnClickListener {
            onClick()
        }

        camera.setZoom(prefs.getFloat(CACHE_CAMERA_ZOOM) ?: 0.5f)

        camera.isVisible = true

        val flashlight = FlashlightSubsystem.getInstance(camera.context)
        flashlight.set(FlashlightMode.Off)
    }

    fun update() {
        if (!isRunning()) {
            compass.range = 180f
            return
        }
        scope.launch {
            fovRunner.enqueue {
                val compassWidth = compass.width
                val cameraWidth = camera.width

                if (compassWidth == 0 || cameraWidth == 0) {
                    return@enqueue
                }

                val ratio = compassWidth / cameraWidth.toFloat()

                val minimumFOV = 5f
                compass.range =
                    (camera.fov.first.coerceAtLeast(minimumFOV) * ratio).coerceAtMost(180f)
            }
        }
    }

    fun stop() {
        _isRunning = false
        try {
            camera.stop()
        } catch (e: Exception) {
            Log.w("SightingCompass", "Could not stop the sightline camera", e)
        }
        fovRunner.cancel()
        zoomRunner.cancel()
        camera.isVisible = false
    }

    fun isRunning(): Boolean {
        return _isRunning
    }
}
