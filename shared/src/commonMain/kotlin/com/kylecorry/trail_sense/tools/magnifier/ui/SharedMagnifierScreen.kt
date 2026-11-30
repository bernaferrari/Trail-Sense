@file:Suppress("FunctionNaming")

package com.kylecorry.trail_sense.tools.magnifier.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kylecorry.trail_sense.shared.camera.SharedCameraController
import com.kylecorry.trail_sense.shared.camera.rememberCameraPermissionStatusReader
import com.kylecorry.trail_sense.shared.camera.rememberCameraSettingsOpener
import com.kylecorry.trail_sense.shared.camera.SharedCameraPreview
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.camera_capture
import com.kylecorry.trail_sense.shared.generated.resources.camera_unavailable
import com.kylecorry.trail_sense.shared.generated.resources.camera_unavailable_description
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_allow_camera
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_camera_needed_title
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_capture_failed
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_close_up
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_freeze
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_live
import com.kylecorry.trail_sense.shared.generated.resources.magnifier_torch_failed
import com.kylecorry.trail_sense.shared.generated.resources.open_settings
import com.kylecorry.trail_sense.shared.generated.resources.flashlight_title
import com.kylecorry.trail_sense.shared.generated.resources.retry
import com.kylecorry.trail_sense.shared.generated.resources.tool_magnifier_title
import com.kylecorry.trail_sense.shared.generated.resources.zoom
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.AppPermission
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenEffects
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseButton
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseButtonStyle
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseEmptyState
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseInstrumentScaffold
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

internal fun validMagnifierZoomRange(reported: ClosedFloatingPointRange<Float>?): ClosedFloatingPointRange<Float>? {
    reported ?: return null
    val minimum = reported.start
    if (!minimum.isFinite() || !reported.endInclusive.isFinite() || minimum <= 0f) return null
    val maximum = minOf(reported.endInclusive, MAX_MAGNIFIER_ZOOM)
    if (maximum <= minimum) return null
    return minimum..maximum
}

private const val MAX_MAGNIFIER_ZOOM = 8f

private class MagnifierState {
    var permissionRequest by mutableIntStateOf(0)
    var hasPermission by mutableStateOf<Boolean?>(null)
    var permissionFresh by mutableStateOf(false)
    var cameraReset by mutableIntStateOf(0)
    var resumed by mutableStateOf(false)
    var controller by mutableStateOf<SharedCameraController?>(null)
    var cameraError by mutableStateOf(false)
    var zoomRange by mutableStateOf<ClosedFloatingPointRange<Float>?>(null)
    var zoom by mutableFloatStateOf(1f)
    var closeUpFocus by mutableStateOf(false)
    var torchOn by mutableStateOf(false)
    var frozenFrame by mutableStateOf<ImageBitmap?>(null)
    var captureJob by mutableStateOf<Job?>(null)

    fun acceptController(next: SharedCameraController?) {
        controller = next
        if (next == null) {
            zoomRange = null
            torchOn = false
        } else {
            cameraError = false
            val range = validMagnifierZoomRange(next.zoomRange)
            zoomRange = range
            if (range != null) {
                zoom = zoom.coerceIn(range.start, range.endInclusive)
                try {
                    next.setZoom(zoom)
                } catch (_: Exception) {
                    cameraError = true
                }
            }
            if (closeUpFocus && next.manualFocusSupported) {
                try {
                    next.setFocus(0f)
                } catch (_: Exception) {
                    cameraError = true
                }
            }
        }
    }

    fun pause() {
        resumed = false
        permissionFresh = false
        if (torchOn) {
            try {
                controller?.setTorch(false)
            } catch (_: Exception) {
                Unit
            }
        }
        torchOn = false
        controller = null
        frozenFrame = null
        captureJob?.cancel()
        captureJob = null
    }

    fun retryCamera() {
        cameraError = false
        controller = null
        cameraReset++
    }

    fun requestPermissionAgain() {
        permissionRequest++
    }

    fun changeZoom(value: Float) {
        zoom = value
        try {
            controller?.setZoom(value)
        } catch (_: Exception) {
            cameraError = true
        }
    }

    fun changeCloseUpFocus(enabled: Boolean) {
        closeUpFocus = enabled
        try {
            controller?.setFocus(if (enabled) 0f else null)
        } catch (_: Exception) {
            cameraError = true
        }
    }

    fun changeTorch(enabled: Boolean, onFailure: () -> Unit) {
        val camera = controller ?: return
        try {
            camera.setTorch(enabled)
            torchOn = enabled
        } catch (_: Exception) {
            if (enabled) torchOn = false
            onFailure()
        }
    }

    fun toggleFrozen(scope: CoroutineScope, onFailure: () -> Unit) {
        if (frozenFrame != null) {
            frozenFrame = null
            return
        }
        if (!resumed || captureJob?.isActive == true) return
        val camera = controller ?: return
        val job = scope.launch(start = CoroutineStart.LAZY) {
            captureFrozenFrame(camera, onFailure)
        }
        captureJob = job
        job.start()
    }

    private suspend fun captureFrozenFrame(camera: SharedCameraController, onFailure: () -> Unit) {
        try {
            if (!resumed || controller !== camera) return
            val bytes = camera.capture()
            val image = withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
            if (resumed && controller === camera && captureJob === currentCoroutineContext()[Job]) {
                frozenFrame = image
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (resumed && controller === camera && captureJob === currentCoroutineContext()[Job]) onFailure()
        } finally {
            if (captureJob === currentCoroutineContext()[Job]) captureJob = null
        }
    }

}

/** The shared magnifier: the rear camera as the instrument, with only the controls the camera reports. */
@Composable
fun SharedMagnifierScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effects = LocalScreenEffects.current
    val captureFailureMessage = appString(Res.string.magnifier_capture_failed)
    val torchFailureMessage = appString(Res.string.magnifier_torch_failed)
    val readPermissionStatus = rememberCameraPermissionStatusReader()
    val settingsOpener = rememberCameraSettingsOpener()
    val scope = rememberCoroutineScope()
    val state = remember { MagnifierState() }

    LaunchedEffect(state.permissionRequest) {
        val granted = effects.requestPermission(AppPermission.Camera)
        state.hasPermission = granted
        state.permissionFresh = granted
    }

    LifecycleResumeEffect(readPermissionStatus) {
        state.resumed = true
        if (state.hasPermission != null) {
            scope.launch {
                val granted = try {
                    readPermissionStatus()
                } catch (_: Exception) {
                    false
                }
                state.hasPermission = granted
                state.permissionFresh = granted
            }
        }
        onPauseOrDispose { state.pause() }
    }

    TrailSenseInstrumentScaffold(
        title = appString(Res.string.tool_magnifier_title),
        onBack = onBack,
        modifier = modifier
    ) {
        when {
            state.hasPermission == false -> MagnifierPermissionNeeded(state, settingsOpener)
            state.cameraError -> MagnifierCameraError(state)
            else -> MagnifierCameraContent(
                state,
                scope,
                onCaptureFailure = { effects.showMessage(captureFailureMessage) },
                onTorchFailure = { effects.showMessage(torchFailureMessage) }
            )
        }
    }
}

@Composable
private fun MagnifierPermissionNeeded(state: MagnifierState, openSettings: (() -> Unit)?) {
    TrailSenseEmptyState(
        icon = Icons.Rounded.PhotoCamera,
        title = appString(Res.string.magnifier_camera_needed_title),
        description = appString(Res.string.camera_unavailable_description),
        actionLabel = appString(if (openSettings != null) Res.string.open_settings else Res.string.magnifier_allow_camera),
        onAction = openSettings ?: { state.requestPermissionAgain() },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MagnifierCameraError(state: MagnifierState) {
    TrailSenseEmptyState(
        icon = Icons.Rounded.PhotoCamera,
        title = appString(Res.string.camera_unavailable),
        description = appString(Res.string.camera_unavailable_description),
        actionLabel = appString(Res.string.retry),
        onAction = { state.retryCamera() },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MagnifierCameraContent(
    state: MagnifierState,
    scope: CoroutineScope,
    onCaptureFailure: () -> Unit,
    onTorchFailure: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        MagnifierPreview(state, modifier = Modifier.weight(1f))
        MagnifierControls(state, scope, onCaptureFailure, onTorchFailure)
    }
}

@Composable
private fun MagnifierPreview(state: MagnifierState, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrailSenseSpacing.lg)
            .clip(RoundedCornerShape(TrailSenseShape.groupOuter))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (state.hasPermission == true && state.permissionFresh && state.resumed) {
            key(state.cameraReset) {
                SharedCameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    onReady = state::acceptController,
                    onError = {
                        state.cameraError = true
                        state.controller = null
                    },
                    frameAnalysis = false
                )
            }
        }
        state.frozenFrame?.let {
            Image(
                bitmap = it,
                contentDescription = appString(Res.string.camera_capture),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun MagnifierControls(
    state: MagnifierState,
    scope: CoroutineScope,
    onCaptureFailure: () -> Unit,
    onTorchFailure: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = TrailSenseSpacing.lg,
                end = TrailSenseSpacing.lg,
                top = TrailSenseSpacing.sm,
                bottom = TrailSenseSpacing.lg
            ),
        verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)
    ) {
        state.zoomRange?.let { range ->
            MagnifierZoomControl(state, range)
        }
        TrailSenseButton(
            text = appString(if (state.frozenFrame == null) Res.string.magnifier_freeze else Res.string.magnifier_live),
            icon = if (state.frozenFrame == null) Icons.Default.Pause else Icons.Default.PlayArrow,
            style = TrailSenseButtonStyle.Filled,
            enabled = state.controller != null && state.captureJob?.isActive != true && state.resumed,
            onClick = { state.toggleFrozen(scope, onCaptureFailure) },
            modifier = Modifier.fillMaxWidth()
        )
        val showFocus = state.controller?.manualFocusSupported == true
        val showTorch = state.controller?.torchAvailable == true
        if (showFocus || showTorch) {
            Row(horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)) {
                if (showFocus) {
                    MagnifierToggle(
                        checked = state.closeUpFocus,
                        onCheckedChange = { state.changeCloseUpFocus(it) },
                        label = appString(Res.string.magnifier_close_up),
                        icon = Icons.Default.CenterFocusStrong,
                        enabled = state.frozenFrame == null,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (showTorch) {
                    MagnifierToggle(
                        checked = state.torchOn,
                        onCheckedChange = { state.changeTorch(it, onTorchFailure) },
                        label = appString(Res.string.flashlight_title),
                        icon = if (state.torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MagnifierZoomControl(
    state: MagnifierState,
    range: ClosedFloatingPointRange<Float>
) {
    val label = appString(Res.string.zoom)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(end = TrailSenseSpacing.sm)
        )
        Slider(
            value = state.zoom.coerceIn(range.start, range.endInclusive),
            onValueChange = { state.changeZoom(it) },
            valueRange = range,
            enabled = state.controller != null && state.frozenFrame == null,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label }
        )
    }
}

@Composable
private fun MagnifierToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val height = ButtonDefaults.MediumContainerHeight
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(height)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
        Text(label, style = ButtonDefaults.textStyleFor(height))
    }
}
