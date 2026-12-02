package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kylecorry.trail_sense.shared.dialogs.TrailSenseDialogHost
import com.kylecorry.trail_sense.shared.dialogs.TrailSenseDialogHostState
import com.kylecorry.trail_sense.shared.dialogs.onMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * What the app's window draws above every screen and that any code can reach: dialogs, the snackbar and overlays
 * (such as the quick ruler). The window owns one ([AppHostOwner]), attaches it while alive, and renders it with
 * [AppHostDialogs], [AppHostSnackbar] and [AppHostOverlays].
 */
class AppHost {
    val dialogs = TrailSenseDialogHostState()
    val snackbars = SnackbarHostState()
    internal val snackbarBottomBars = mutableStateMapOf<Any, Dp>()
    internal val overlays = mutableStateListOf<AppOverlay>()

    /** Snackbars outlive the screen that asked for them, like the old View snackbars did. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Shows a snackbar, replacing the current one; returns true when its action was pressed. */
    suspend fun showSnackbar(message: String, actionLabel: String? = null, long: Boolean = false): Boolean {
        snackbars.currentSnackbarData?.dismiss()
        val result = snackbars.showSnackbar(
            message = message,
            actionLabel = actionLabel,
            duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short
        )
        return result == SnackbarResult.ActionPerformed
    }

    /** Shows a snackbar without waiting for it; [onAction] runs when its action is pressed. */
    fun snackbar(message: String, actionLabel: String? = null, long: Boolean = false, onAction: () -> Unit = {}) {
        scope.launch {
            if (showSnackbar(message, actionLabel, long)) {
                onAction()
            }
        }
    }

    /** Draws [content] above the screens (inside the area between the top and the navigation bar) until removed. */
    fun addOverlay(content: @Composable BoxScope.() -> Unit): AppOverlay {
        val overlay = AppOverlay(this, content)
        onMain { overlays.add(overlay) }
        return overlay
    }

    internal fun close() {
        scope.cancel()
    }

    companion object {
        private var attached: AppHost? = null
        private val detached by lazy { AppHost() }

        /** The host the running window draws, or null when none is attached. */
        val attachedHost: AppHost?
            get() = attached

        /** The host the running window draws; with none attached, one that nothing draws. */
        fun current(): AppHost {
            return attached ?: detached
        }

        /** Called by the owning window while it's alive. */
        fun attach(host: AppHost) {
            attached = host
        }

        fun detach(host: AppHost) {
            if (attached === host) {
                attached = null
            }
            host.close()
        }
    }
}

/** A window (on Android, an Activity) that draws an [AppHost]. */
interface AppHostOwner {
    val appHost: AppHost
}

/** Content drawn above the screens; [remove] takes it away. */
class AppOverlay internal constructor(
    private val host: AppHost,
    internal val content: @Composable BoxScope.() -> Unit
) {
    fun remove() {
        onMain { host.overlays.remove(this) }
    }
}

@Composable
fun AppHostDialogs(host: AppHost) {
    TrailSenseDialogHost(host.dialogs)
}

@Composable
fun AppHostOverlays(host: AppHost, modifier: Modifier = Modifier) {
    host.overlays.toList().forEach { overlay ->
        key(overlay) {
            Box(modifier.fillMaxSize()) {
                overlay.content(this)
            }
        }
    }
}

/** Keeps the window's snackbar above the bottom action row while that row is on screen. */
@Composable
fun Modifier.keepSnackbarAbove(): Modifier {
    val host = AppHost.current()
    val density = LocalDensity.current
    val owner = remember(host, density) { Any() }
    DisposableEffect(host, owner) {
        onDispose { host.snackbarBottomBars.remove(owner) }
    }
    return onSizeChanged { host.snackbarBottomBars[owner] = with(density) { it.height.toDp() } }
}

@Composable
fun BoxScope.AppHostSnackbar(host: AppHost, modifier: Modifier = Modifier) {
    val bottom = host.snackbarBottomBars.values.maxOrNull() ?: 0.dp
    SnackbarHost(host.snackbars, modifier.align(Alignment.BottomCenter).padding(bottom = bottom))
}
