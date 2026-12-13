@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.kylecorry.trail_sense.shared.views.compose

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import com.kylecorry.trail_sense.shared.icons.TrailSenseIcons

/** Goes back from the current screen, when there is somewhere to go back to (null on a tab's first screen). */
val LocalTrailSenseBack = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Insets owned by standalone app bars when the navigation host draws behind the status bar. */
internal val LocalAppBarInsets = staticCompositionLocalOf { WindowInsets(0) }

/** The screen's bottom safe area when no navigation bar holds the content above it. */
internal val LocalScreenBottomInsets = staticCompositionLocalOf { WindowInsets(0) }

/** Fit translated headings within the space left by the actual navigation and action buttons. */
@Composable
internal fun TrailSenseBarTitle(title: String) {
    val size = LocalTextStyle.current.fontSize
    Text(
        title,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(16.sp, size),
        modifier = Modifier.semantics { heading() }
    )
}

/**
 * A screen's title bar for screens that don't scroll as a page (instruments, maps, lists with their own scrolling):
 * a back arrow when there is somewhere to go back to, the title, and actions.
 */
@Composable
fun TrailSenseTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = LocalTrailSenseBack.current,
    backLabel: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    androidx.compose.material3.TopAppBar(
        modifier = modifier,
        title = {
            Column {
                TrailSenseBarTitle(title)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(TrailSenseIcons.Filled.ArrowBack, contentDescription = backLabel)
                }
            }
        },
        actions = actions,
        windowInsets = LocalAppBarInsets.current,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
    )
}

/**
 * The standard scrolling page of the family: a large title that collapses into the bar as the page scrolls, a back
 * button when there is somewhere to go back to, 16 dp gutters, content centered at a readable width on tablets, and
 * 16 dp between sections. Sections are usually [trailSenseSection]s.
 */
@Composable
fun TrailSensePage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = LocalTrailSenseBack.current,
    backLabel: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(
        start = TrailSenseSpacing.lg,
        end = TrailSenseSpacing.lg,
        top = TrailSenseSpacing.sm,
        bottom = TrailSenseSpacing.xxxl
    ),
    compactHeader: Boolean = false,
    emptyContent: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    // Keep a separate title line for subtitles and long names. Reserve the back button,
    // two actions and the title gutters before opting into a single row.
    val titleStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    val titleWidth = rememberTextMeasurer().measure(title, titleStyle, maxLines = 1).size.width
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val fits = titleWidth + with(LocalDensity.current) { 176.dp.roundToPx() } <= windowWidth
    val singleRow = subtitle == null && (compactHeader || (onBack != null && fits))
    val appBarState = rememberTopAppBarState()
    val scrollBehavior = if (singleRow) {
        TopAppBarDefaults.pinnedScrollBehavior(appBarState)
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(appBarState)
    }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = LocalScreenBottomInsets.current,
        floatingActionButton = floatingActionButton,
        topBar = {
            val titleContent: @Composable () -> Unit = {
                TrailSenseBarTitle(title)
            }
            val subtitleContent: (@Composable () -> Unit)? = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
            val navigation: @Composable () -> Unit = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(TrailSenseIcons.Filled.ArrowBack, contentDescription = backLabel)
                    }
                }
            }
            val barColors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
            if (singleRow) {
                androidx.compose.material3.TopAppBar(
                    title = titleContent,
                    navigationIcon = navigation,
                    actions = actions,
                    colors = barColors,
                    scrollBehavior = scrollBehavior
                )
            } else if (onBack == null) {
                LargeFlexibleTopAppBar(
                    title = titleContent,
                    subtitle = subtitleContent,
                    navigationIcon = navigation,
                    actions = actions,
                    windowInsets = TopAppBarDefaults.windowInsets,
                    colors = barColors,
                    scrollBehavior = scrollBehavior
                )
            } else {
                MediumFlexibleTopAppBar(
                    title = titleContent,
                    subtitle = subtitleContent,
                    navigationIcon = navigation,
                    actions = actions,
                    windowInsets = TopAppBarDefaults.windowInsets,
                    colors = barColors,
                    scrollBehavior = scrollBehavior
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            val bodyModifier = Modifier.widthIn(max = TrailSenseSize.maximumContentWidth).fillMaxSize()
            val direction = LocalLayoutDirection.current
            val scrollPadding = PaddingValues.Absolute(
                left = contentPadding.calculateLeftPadding(direction),
                top = contentPadding.calculateTopPadding(),
                right = contentPadding.calculateRightPadding(direction),
                bottom = contentPadding.calculateBottomPadding() + padding.calculateBottomPadding()
            )
            if (emptyContent != null) {
                Box(bodyModifier.padding(scrollPadding)) { emptyContent() }
            } else {
                LazyColumn(
                    state = state,
                    modifier = bodyModifier,
                    contentPadding = scrollPadding,
                    verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.lg),
                    content = content
                )
            }
        }
    }
}

/**
 * One section: an optional header and its rows, kept in one lazy item so the header never scrolls away from its group.
 * Rows are added with [TrailSenseRowGroupScope.row] and get their place in the group (round outside, tight where they
 * meet) from the rows actually shown, so a row hidden by a condition never leaves a square corner behind.
 */
fun LazyListScope.trailSenseSection(
    key: String,
    title: String? = null,
    footer: String? = null,
    rows: TrailSenseRowGroupScope.() -> Unit
) {
    item(key = key) {
        TrailSenseRowGroup(title = title, footer = footer, rows = rows)
    }
}

class TrailSenseRowGroupScope internal constructor() {
    internal val rows = mutableListOf<@Composable (TrailSenseGroupPosition) -> Unit>()

    fun row(content: @Composable (position: TrailSenseGroupPosition) -> Unit) {
        rows += content
    }
}

/** A titled group of rows outside a lazy list (or inside one lazy item). See [trailSenseSection]. */
@Composable
fun TrailSenseRowGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    rows: TrailSenseRowGroupScope.() -> Unit
) {
    val scope = TrailSenseRowGroupScope().apply(rows)
    if (scope.rows.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            TrailSenseGroupHeader(title)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TrailSenseSpacing.xxs)) {
            scope.rows.forEachIndexed { index, row ->
                row(TrailSenseGroupPosition.at(index, scope.rows.size))
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = TrailSenseSpacing.lg,
                    end = TrailSenseSpacing.lg,
                    top = TrailSenseSpacing.sm
                )
            )
        }
    }
}

/** The family's section header: primary title-small, owning the 8 dp between it and its group. */
@Composable
fun TrailSenseGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() }.padding(
            start = TrailSenseSpacing.md,
            end = TrailSenseSpacing.md,
            top = TrailSenseSpacing.xs,
            bottom = TrailSenseSpacing.sm
        )
    )
}

/** One option of a [TrailSenseConnectedChoice]. */
data class TrailSenseChoice<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val tag: String? = null
)

/** Equal-width segments by default. Longer lists can scroll horizontally. */
@Composable
fun <T> TrailSenseConnectedChoice(
    options: List<TrailSenseChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    scrollable: Boolean = false
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (scrollable) {
                    Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())
                } else {
                    Modifier
                }
            )
            .selectableGroup()
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            val checked = option.value == selected
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it && !checked) onSelect(option.value) },
                modifier = Modifier
                    .then(if (scrollable) Modifier else Modifier.weight(1f))
                    .then(option.tag?.let { Modifier.testTag(it) } ?: Modifier)
                    .heightIn(min = TrailSenseChoiceDefaults.height)
                    .semantics { role = Role.RadioButton },
                shapes = when {
                    options.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = trailSenseChoiceColors(),
                contentPadding = PaddingValues(horizontal = TrailSenseSpacing.sm)
            ) {
                TrailSenseChoiceContent(label = option.label, icon = option.icon, checked = checked)
            }
        }
    }
}

object TrailSenseChoiceDefaults {
    /** Every selection control in the family is this tall. */
    val height = 48.dp
}

/** The family's selection colours (WiFi Weakspot, Keepout): chosen = solid primary, the rest a quiet raised surface. */
@Composable
fun trailSenseChoiceColors(): ToggleButtonColors {
    val scheme = MaterialTheme.colorScheme
    // Built directly: the defaults factory is named differently across the Material 3 1.5 pre-releases
    return ToggleButtonColors(
        containerColor = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurfaceVariant,
        disabledContainerColor = scheme.onSurface.copy(alpha = 0.1f),
        disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
        checkedContainerColor = scheme.primary,
        checkedContentColor = scheme.onPrimary
    )
}

/** Keep labels in place when switching. Only replace an existing icon with a check. */
@Composable
fun RowScope.TrailSenseChoiceContent(label: String, icon: ImageVector?, checked: Boolean) {
    if (icon != null) {
        Icon(if (checked) Icons.Rounded.Check else icon, null, Modifier.size(ToggleButtonDefaults.IconSize))
        Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
    }
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        autoSize = TextAutoSize.StepBased(12.sp, MaterialTheme.typography.labelLarge.fontSize),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** A group card holding anything (a chart, a choice, a preview) with the group's shape and tone. */
@Composable
fun TrailSenseGroupCard(
    position: TrailSenseGroupPosition,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(TrailSenseSpacing.lg),
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth(),
        shape = trailSenseGroupShape(position),
        color = color
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
