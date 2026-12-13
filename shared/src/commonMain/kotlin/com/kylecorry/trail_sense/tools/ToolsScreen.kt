@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.tools.tools.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.quickactions.ComposeQuickActionButtonView
import com.kylecorry.trail_sense.shared.text.LocalAppStrings
import com.kylecorry.trail_sense.shared.text.RawTextReader
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseEmptyState
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupHeader
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseGroupPosition
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseHint
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseListItem
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseTile
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseTileGrid
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolDescriptor
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolKeywordLoader
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolSearch
import com.kylecorry.trail_sense.tools.tools.ui.sort.CategoricalToolSort
import kotlinx.coroutines.launch

/**
 * Pinned shortcuts lead the list. All other tools appear in their categories, and search includes both.
 */
@Composable
fun <T : ToolDescriptor> ToolsScreen(
    tools: List<T>,
    keywordReader: RawTextReader,
    pinnedToolIds: List<Long>,
    quickActions: List<ComposeQuickActionButtonView> = emptyList(),
    onToolClick: (T) -> Unit,
    onToolLongClick: (T) -> Unit,
    onSettingsClick: (() -> Unit)?,
    onSearchFocusRequestChanged: (((() -> Boolean)?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val allTools = tools
    var keywords by remember { mutableStateOf<Map<Long, Set<String>>>(emptyMap()) }
    LaunchedEffect(keywordReader) { keywords = ToolKeywordLoader.load(keywordReader) }
    val toolSearch = remember(allTools, keywords) { ToolSearch(allTools, keywords) }
    val sorter = remember(strings) { CategoricalToolSort(strings) }
    val searchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var filter by rememberSaveable { mutableStateOf("") }

    DisposableEffect(onSearchFocusRequestChanged, keyboard) {
        onSearchFocusRequestChanged?.invoke {
            scope.launch {
                listState.scrollToItem(0)
                if (searchFocusRequester.requestFocus()) keyboard?.show()
            }
            true
        }
        onDispose {
            onSearchFocusRequestChanged?.invoke(null)
        }
    }

    val isSearching = filter.isNotBlank()
    val results = remember(allTools, filter, toolSearch) {
        if (filter.isBlank()) emptyList() else toolSearch.search(filter)
    }
    val categories = remember(allTools, pinnedToolIds, sorter) {
        sorter.sort(allTools.filterNot { it.id in pinnedToolIds })
    }
    val pinned = remember(allTools, pinnedToolIds) {
        pinnedToolIds.mapNotNull { id -> allTools.firstOrNull { it.id == id } }
    }

    val title = appString(Res.string.tools)
    val visibleActions = quickActions.filter { it.isVisible }
    val inHeader = actionsFitHeader(title, visibleActions.size, onSettingsClick != null)

    com.kylecorry.trail_sense.shared.views.compose.TrailSensePage(
        title = title,
        onBack = null,
        modifier = modifier,
        state = listState,
        compactHeader = true,
        actions = {
            ToolBarActions(if (inHeader) visibleActions else emptyList(), onSettingsClick)
        }
    ) {
        item("search") {
            Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)) {
                com.kylecorry.trail_sense.shared.views.compose.TrailSenseSearchBar(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = appString(Res.string.search_tools),
                    clearContentDescription = appString(Res.string.clouds_clear),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                )
                if (!isSearching) {
                    TrailSenseHint("tools_long_press_notice_shown", appString(Res.string.tool_long_press_hint_toast))
                }
            }
        }

        if (!inHeader && !isSearching) quickActionRow(visibleActions)

        if (isSearching) {
            if (results.isEmpty()) {
                item("no_results") {
                    TrailSenseEmptyState(
                        icon = Icons.Rounded.Search,
                        title = appString(Res.string.no_results),
                        compact = true
                    )
                }
            } else {
                item("results") { ToolRows(results, onToolClick, onToolLongClick) }
            }
        } else {
            if (pinned.isNotEmpty()) {
                item("pinned") {
                    Column {
                        TrailSenseGroupHeader(appString(Res.string.pinned))
                        TrailSenseTileGrid(
                            pinned.map { it.tile(onToolClick, onToolLongClick) }
                        )
                    }
                }
            }
            items(categories, key = { "category_${it.categoryName}" }) { group ->
                Column {
                    group.categoryName?.let { TrailSenseGroupHeader(it) }
                    ToolRows(group.tools, onToolClick, onToolLongClick)
                }
            }
        }
    }
}

private fun <T : ToolDescriptor> T.tile(onClick: (T) -> Unit, onLongClick: (T) -> Unit) = TrailSenseTile(
    key = id,
    title = name,
    // No category hues: every well takes the scheme's own colour, so the hub stays calm.
    accent = Color.Unspecified,
    icon = { Icon(rememberVectorPainter(icon), contentDescription = null, modifier = Modifier.size(22.dp)) },
    onClick = { onClick(this) },
    onLongClick = { onLongClick(this) }
)

@Composable
private fun <T : ToolDescriptor> ToolRows(
    tools: List<T>,
    onClick: (T) -> Unit,
    onLongClick: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)) {
        tools.forEachIndexed { index, tool ->
            TrailSenseListItem(
                title = tool.name,
                subtitle = tool.description,
                icon = rememberVectorPainter(tool.icon),
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { onClick(tool) },
                onLongClick = { onLongClick(tool) },
                position = TrailSenseGroupPosition.at(index, tools.size)
            )
        }
    }
}

@Composable
private fun actionsFitHeader(title: String, count: Int, hasSettings: Boolean): Boolean {
    val titleWidth = rememberTextMeasurer().measure(title, MaterialTheme.typography.titleLarge, maxLines = 1).size.width
    val actionsWidth = with(LocalDensity.current) {
        // Include the title gutters, the gap before Settings and the Settings button itself.
        (48.dp * count + 40.dp + if (hasSettings) 48.dp else 0.dp).roundToPx()
    }
    return titleWidth + actionsWidth <= LocalWindowInfo.current.containerSize.width
}

@Composable
private fun ToolBarActions(actions: List<ComposeQuickActionButtonView>, onSettingsClick: (() -> Unit)?) {
    if (actions.isNotEmpty()) {
        Row(Modifier.testTag("tool_quick_actions")) {
            actions.forEach {
                it.Content(
                    modifier = Modifier.size(48.dp),
                    offContainerColor = Color.Transparent,
                    offContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (onSettingsClick != null) {
        IconButton(onClick = onSettingsClick) {
            Icon(Icons.Rounded.Settings, contentDescription = appString(Res.string.settings))
        }
    }
}

private fun LazyListScope.quickActionRow(
    visibleActions: List<ComposeQuickActionButtonView>
) {
    if (visibleActions.isNotEmpty()) {
        item("quick_actions") {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_quick_actions"),
                horizontalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.sm)
            ) {
                visibleActions.forEach { it.Content() }
            }
        }
    }
}
