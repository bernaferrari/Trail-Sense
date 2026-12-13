package com.kylecorry.trail_sense.main

import com.kylecorry.trail_sense.shared.navigation.Route

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kylecorry.trail_sense.shared.views.compose.LocalScreenBottomInsets

class MainBottomNavigationState {
    val items = mutableStateListOf<MainBottomNavigationItem>()
    /** The tab that is lit. */
    var selectedRoute by mutableStateOf<Route?>(null)
    var isEnabled by mutableStateOf(true)
    var useCompactMode by mutableStateOf(false)
    var showAllLabels by mutableStateOf(false)
    var useBlackTheme by mutableStateOf(false)
    var bottomInsetDp by mutableIntStateOf(0)

    /** Whether [route] is one of the visible tabs. */
    fun contains(route: Route): Boolean {
        return items.any { it.route == route && it.visible }
    }
}

data class MainBottomNavigationItem(
    /** The screen the tab opens; it is also the tab's identity. */
    val route: Route,
    val title: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null,
    val visible: Boolean = true
)

/**
 * The family's navigation, as in WiFi Weakspot and the other reforged apps: Material 3 Expressive's short navigation
 * bar on phones (the pill hugs the icon, the label sits under it) and the wide navigation rail on tablets and
 * foldables. Long press a tab for its quick actions; the press is watched without consuming it, so the tab keeps its
 * own ripple and click.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainAdaptiveNavigation(
    state: MainBottomNavigationState,
    onItemClick: (Route) -> Unit,
    onItemLongClick: (Route) -> Unit,
    modifier: Modifier = Modifier,
    showBar: Boolean = true,
    contentWindowInsets: WindowInsets = WindowInsets(0),
    content: @Composable () -> Unit
) {
    val visibleItems = state.items.filter { it.visible }
    val latest by rememberUpdatedState(content)
    val movable = remember { movableContentOf { latest() } }

    @Composable
    fun ItemIcon(item: MainBottomNavigationItem, selected: Boolean) {
        val vector = if (selected) item.selectedIcon else item.unselectedIcon
        if (vector != null) {
            Icon(imageVector = vector, contentDescription = null)
        } else {
            Icon(imageVector = item.icon, contentDescription = null)
        }
    }

    fun Modifier.longPress(item: MainBottomNavigationItem): Modifier {
        if (!state.isEnabled) return this
        return this
            .pointerInput(item.route) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // Observe the release before the navigation item consumes it.
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                        true
                    }
                    if (released == null) {
                        onItemLongClick(item.route)
                        // The press is spent: swallow the rest of it so the tab's own click doesn't also navigate
                        // (which would close the sheet that just opened).
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                }
            }
            .semantics {
                onLongClick(label = item.title) {
                    onItemLongClick(item.route)
                    true
                }
            }
    }

    val horizontalInsets = contentWindowInsets.only(WindowInsetsSides.Horizontal)
    val bottomInsets = contentWindowInsets.only(WindowInsetsSides.Bottom)
    BoxWithConstraints(modifier = modifier.background(MaterialTheme.colorScheme.surface)) {
        if (maxWidth < 600.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).windowInsetsPadding(horizontalInsets)) {
                    CompositionLocalProvider(LocalScreenBottomInsets provides if (showBar) WindowInsets(0) else bottomInsets) {
                        movable()
                    }
                }
                // As in ChangeDetection: screens opened from a tab get the whole canvas; the bar slides away and
                // their back arrow takes over, and it slides back on the tab's first screen.
                AnimatedVisibility(
                    visible = showBar,
                    enter = expandVertically(expandFrom = Alignment.Top),
                    exit = shrinkVertically(shrinkTowards = Alignment.Top)
                ) {
                ShortNavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.testTag("bottom_navigation")
                ) {
                    visibleItems.forEach { item ->
                        val selected = item.route == state.selectedRoute
                        ShortNavigationBarItem(
                            selected = selected,
                            enabled = state.isEnabled,
                            onClick = { onItemClick(item.route) },
                            icon = { ItemIcon(item, selected) },
                            label = if (state.showAllLabels || !state.useCompactMode || selected) {
                                { NavigationLabel(item.title) }
                            } else {
                                null
                            },
                            modifier = Modifier.longPress(item)
                        )
                    }
                }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = showBar) {
                WideNavigationRail(modifier = Modifier.fillMaxHeight()) {
                    visibleItems.forEach { item ->
                        val selected = item.route == state.selectedRoute
                        WideNavigationRailItem(
                            selected = selected,
                            enabled = state.isEnabled,
                            onClick = { onItemClick(item.route) },
                            icon = { ItemIcon(item, selected) },
                            label = { NavigationLabel(item.title) },
                            railExpanded = false,
                            modifier = Modifier.longPress(item)
                        )
                    }
                }
                }
                Box(modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(horizontalInsets)) {
                    CompositionLocalProvider(LocalScreenBottomInsets provides bottomInsets) { movable() }
                }
            }
        }
    }
}

/** Fit longer labels to their tab while letting shorter names use the full system text scale. */
@Composable
private fun NavigationLabel(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(horizontal = 2.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(10.sp, LocalTextStyle.current.fontSize)
    )
}
