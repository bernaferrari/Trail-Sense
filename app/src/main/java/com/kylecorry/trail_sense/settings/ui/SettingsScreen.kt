@file:Suppress("FunctionNaming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.settings.ui

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.kylecorry.andromeda.core.system.Package
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.main.MainActivity
import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.main.theme.ThemeChoices
import com.kylecorry.trail_sense.main.theme.isDynamicColorAvailable
import com.kylecorry.trail_sense.plugins.PluginSubsystem
import com.kylecorry.trail_sense.settings.PreferenceKeys
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.device.DeviceProfile
import com.kylecorry.trail_sense.shared.icons.trail.Alert
import com.kylecorry.trail_sense.shared.icons.trail.Apps
import com.kylecorry.trail_sense.shared.icons.trail.BackupRestore
import com.kylecorry.trail_sense.shared.icons.trail.Experimental
import com.kylecorry.trail_sense.shared.icons.trail.Ruler
import com.kylecorry.trail_sense.shared.icons.trail.Sensors
import com.kylecorry.trail_sense.shared.icons.trail.Theme
import com.kylecorry.trail_sense.shared.icons.trail.TrailIcons
import com.kylecorry.trail_sense.shared.icons.trail.Visible
import com.kylecorry.trail_sense.shared.navigation.LocalNavigator
import com.kylecorry.trail_sense.shared.navigation.Route
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseEmptyState
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseListItem
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSearchBar
import com.kylecorry.trail_sense.shared.views.compose.trailSenseSection
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tools

@Composable
fun SettingsToolScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val plugins = remember { getAppService<PluginSubsystem>() }

    SettingsScreen(
        version = Package.getVersionName(context),
        pluginsEnabled = plugins.arePluginsEnabled(),
        onBack = rememberGoBack(),
        onNavigate = { navigator.navigate(it) }
    )
}

@Composable
fun AppearanceSettingsToolScreen() {
    val context = LocalContext.current
    val activity = LocalActivity.current as MainActivity
    val prefs = remember { UserPreferences(context) }
    val cache = remember { PreferencesSubsystem.getInstance(context).preferences }
    SettingsList(title = stringResource(R.string.appearance)) {
        item("appearance_controls") {
            ThemeAppearanceControls(
                prefs = prefs,
                wallpaperAvailable = remember { isDynamicColorAvailable() },
                nightFullscreen = remember { cache.getBoolean(PreferenceKeys.nightModeFullscreen) ?: false },
                compassWallpaperColors = remember { cache.getBoolean(PreferenceKeys.useDynamicColorsOnCompass) ?: false },
                onThemeChanged = {
                    prefs.theme = it
                    activity.reloadTheme()
                },
                onPaletteChanged = { ThemeChoices.changed() },
                onNightFullscreenChanged = {
                    cache.putBoolean(PreferenceKeys.nightModeFullscreen, it)
                    activity.reloadTheme()
                },
                onCompassWallpaperColorsChanged = { cache.putBoolean(PreferenceKeys.useDynamicColorsOnCompass, it) }
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    version: String,
    pluginsEnabled: Boolean,
    onBack: () -> Unit,
    onNavigate: (Route) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toolGroups = remember(LocalConfiguration.current) {
        val categories = com.kylecorry.trail_sense.tools.tools.ui.sort.CategoricalToolSort(getAppService())
            .sort(Tools.getTools(context).filter { it.settingsRoute != null })
            .filter { it.tools.isNotEmpty() }
        groupSettingsTools(categories.map { SettingsToolGroup(it.categoryName, it.tools) }, resources.getString(R.string.other))
    }
    var unitSummary by remember { mutableStateOf(readUnitSummary(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        unitSummary = readUnitSummary(context)
        onPauseOrDispose { }
    }

    var query by rememberSaveable { mutableStateOf("") }
    val groups = buildList {
        add(SettingsGroup(stringResource(R.string.general), listOf(
            SettingsLink(Route.UnitSettings, stringResource(R.string.units), TrailIcons.Ruler, value = unitSummary),
            SettingsLink(Route.AppearanceSettings, stringResource(R.string.appearance), TrailIcons.Theme),
            SettingsLink(Route.ToolsSettings, stringResource(R.string.sky_settings_tools_summary), Icons.Rounded.Widgets),
            SettingsLink(Route.SensorSettings, stringResource(R.string.sensors), TrailIcons.Sensors,
                stringResource(R.string.sky_settings_sensors_summary)),
            SettingsLink(Route.Diagnostics, stringResource(R.string.diagnostics), Icons.Rounded.MonitorHeart),
            SettingsLink(Route.BackupSettings, stringResource(R.string.backup_restore), TrailIcons.BackupRestore,
                stringResource(R.string.sky_settings_backup_summary)),
            SettingsLink(Route.PrivacySettings, stringResource(R.string.privacy), TrailIcons.Visible,
                stringResource(R.string.sky_settings_privacy_summary)),
            SettingsLink(Route.ErrorSettings, stringResource(R.string.errors), TrailIcons.Alert,
                stringResource(R.string.sky_settings_errors_summary))
        )))
        toolGroups.forEach { group ->
            add(SettingsGroup(group.title, group.tools.mapNotNull { tool ->
                tool.settingsRoute?.let { SettingsLink(it, tool.name, tool.icon) }
            }))
        }
        add(SettingsGroup(stringResource(R.string.advanced), buildList {
            add(SettingsLink(Route.ExperimentalSettings, stringResource(R.string.experimental), TrailIcons.Experimental))
            if (pluginsEnabled) {
                add(SettingsLink(Route.PluginsSettings, stringResource(R.string.plugins), TrailIcons.Apps))
            }
        }))
        add(SettingsGroup(stringResource(R.string.pref_category_about), listOf(
            SettingsLink(Route.About, stringResource(R.string.about_app_title), Icons.Rounded.Info,
                stringResource(R.string.about_version, version))
        )))
    }
    val matches = groups.filterSettings(query)
    TrailSensePage(
        title = stringResource(R.string.settings),
        onBack = onBack,
        backLabel = stringResource(R.string.back)
    ) {
        item("search") {
            TrailSenseSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.search),
                clearContentDescription = stringResource(R.string.paths_clear_search)
            )
        }
        if (matches.isEmpty()) {
            item("empty") {
                TrailSenseEmptyState(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.no_results),
                    compact = true
                )
            }
        }
        matches.forEach { group ->
            trailSenseSection(key = group.links.first().route.toString(), title = group.title) {
                group.links.forEach { link ->
                    row { position ->
                        TrailSenseListItem(
                            title = link.title,
                            subtitle = link.summary,
                            subtitleMaxLines = Int.MAX_VALUE,
                            trailingText = link.value,
                            icon = rememberVectorPainter(link.icon),
                            position = position,
                            onClick = { onNavigate(link.route) }
                        )
                    }
                }
            }
        }
    }
}

private data class SettingsLink(
    val route: Route,
    val title: String,
    val icon: ImageVector,
    val summary: String? = null,
    val value: String? = null
)

private data class SettingsGroup(val title: String?, val links: List<SettingsLink>)

private fun List<SettingsGroup>.filterSettings(query: String): List<SettingsGroup> {
    val term = query.trim()
    if (term.isEmpty()) return this
    return mapNotNull { group ->
        if (group.title?.contains(term, ignoreCase = true) == true) return@mapNotNull group
        val matches = group.links.filter { link ->
            link.title.contains(term, ignoreCase = true) ||
                link.summary?.contains(term, ignoreCase = true) == true ||
                link.value?.contains(term, ignoreCase = true) == true
        }
        if (matches.isEmpty()) null else group.copy(links = matches)
    }
}

private fun readUnitSummary(context: Context): String {
    val prefs = UserPreferences(context)
    val device = getAppService<DeviceProfile>()
    return context.getString(when (UnitPreset.from(prefs, device.hasBarometer)) {
        UnitPreset.Metric -> R.string.units_metric
        UnitPreset.Imperial -> R.string.units_imperial
        null -> R.string.units_mixed
    })
}

private data class SettingsToolGroup(
    val title: String?,
    val tools: List<com.kylecorry.trail_sense.tools.tools.infrastructure.Tool>
)

/** Families with a single tool go into one trailing [otherTitle] group (or join the last group if only one is left). */
private fun groupSettingsTools(groups: List<SettingsToolGroup>, otherTitle: String): List<SettingsToolGroup> {
    val (multi, single) = groups.partition { it.tools.size > 1 }
    val loose = single.flatMap { it.tools }.sortedBy { it.name }
    return when {
        loose.isEmpty() -> multi
        loose.size == 1 && multi.isNotEmpty() -> multi.dropLast(1) + multi.last().copy(tools = multi.last().tools + loose)
        else -> multi + SettingsToolGroup(otherTitle, loose)
    }
}
