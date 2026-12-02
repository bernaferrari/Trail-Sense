package com.kylecorry.trail_sense.tools.tools.ui

import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import com.kylecorry.trail_sense.shared.views.compose.from
import com.kylecorry.trail_sense.shared.dialogs.oneTimeSnackbar
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tools

import com.kylecorry.trail_sense.shared.views.compose.AndroidDestinationHost
import com.kylecorry.trail_sense.shared.quickactions.QuickActionFactory
import com.kylecorry.trail_sense.shared.quickactions.ComposeQuickActionButtonView
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.app.PendingIntent
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.runtime.remember
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.MainActivity
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.dialogs.Alerts
import com.kylecorry.trail_sense.shared.dialogs.Pickers
import com.kylecorry.trail_sense.shared.icons.toIconCompat
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.TrailSenseNavigator
import com.kylecorry.trail_sense.tools.guide.infrastructure.UserGuideUtils
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tool
import com.kylecorry.trail_sense.shared.dialogs.dialog
import com.kylecorry.trail_sense.shared.dialogs.item

/**
 * The Tools tab: every tool, pinned ones first; reselecting the tab focuses the search. [onController] offers the
 * activity the screen's [ToolSearchFocusable] while it is shown (null once it leaves).
 */
@Composable
fun ToolsHomeScreen(
    quickActionHost: AndroidDestinationHost,
    onController: (ToolSearchFocusable?) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val appContext = context.applicationContext
    val navigator = LocalNavigator.current
    val pinnedTools = remember { PinnedToolManager(UserPreferences(appContext)) }
    // The user's chosen quick actions (Settings > Tools), shown above the tool grid as they were before Compose
    val lifecycleOwner = LocalLifecycleOwner.current
    val quickActionIds = remember { UserPreferences(appContext).toolQuickActions.sorted() }
    val quickActionButtons = remember(quickActionIds) { quickActionIds.map { ComposeQuickActionButtonView() } }
    DisposableEffect(quickActionHost, lifecycleOwner, quickActionButtons) {
        val factory = QuickActionFactory()
        val actions = quickActionIds.zip(quickActionButtons) { id, button ->
            factory.create(id, button, quickActionHost).also { it.bind(lifecycleOwner) }
        }
        onDispose { actions.forEach { it.unbind(lifecycleOwner) } }
    }
    val tools = remember { Tools.getTools(context) }
    ToolsHomeContent(
        tools = tools,
        pinnedTools = pinnedTools,
        keywordReader = getAppService(),
        onShowLongPressHint = {
            Alerts.oneTimeSnackbar(
                AppHost.from(context), resources.getString(R.string.tool_long_press_hint_toast),
                "tools_long_press_notice_shown", short = false
            )
        },
        quickActions = quickActionButtons,
        onToolClick = { tool ->
            navigator.navigate(tool.route)
        },
        onToolLongClick = { tool, model -> showToolActions(context, navigator, model, tool) },
        onSettingsClick = {
            navigator.navigate(Route.Settings)
        },
        onController = onController
    )
}

private fun showToolActions(
    context: Context,
    navigator: TrailSenseNavigator,
    viewModel: ToolsHomeViewModel,
    tool: Tool
) {
    val actions = buildList<Pair<Int, () -> Unit>> {
        if (tool.isExperimental) add(R.string.experimental to {})
        tool.description?.let { description ->
            add(R.string.pref_category_about to {
                Alerts.dialog(context, tool.name, description, cancelText = null)
            })
        }
        if (viewModel.isPinned(tool.id)) {
            add(R.string.unpin to { viewModel.unpin(tool.id) })
        } else {
            add(R.string.pin to { viewModel.pin(tool.id) })
        }
        tool.guideId?.let { guide ->
            add(R.string.tool_user_guide_title to { UserGuideUtils.showGuide(navigator, guide) })
        }
        tool.settingsRoute?.let { route ->
            add(R.string.settings to { navigator.navigate(route) })
        }
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            add(R.string.add_to_homescreen to { addToHomescreen(context, tool) })
        }
    }

    Pickers.item(context, tool.name, actions.map { context.getString(it.first) }) { index ->
        if (index != null) actions.getOrNull(index)?.second?.invoke()
    }
}

private fun addToHomescreen(context: Context, tool: Tool) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        return
    }

    val shortcutInfo = ShortcutInfoCompat.Builder(context, "tool-${tool.id}")
        .setIcon(tool.icon.toIconCompat(context, 48f))
        .setIntent(MainActivity.openToolIntent(context, tool.id))
        .setShortLabel(tool.name)
        .setLongLabel(tool.name)
        .build()

    val callbackIntent = ShortcutManagerCompat.createShortcutResultIntent(context, shortcutInfo)
    val successCallback = PendingIntent.getBroadcast(
        context,
        0,
        callbackIntent,
        PendingIntent.FLAG_IMMUTABLE
    )
    ShortcutManagerCompat.requestPinShortcut(
        context,
        shortcutInfo,
        successCallback.intentSender
    )
}
