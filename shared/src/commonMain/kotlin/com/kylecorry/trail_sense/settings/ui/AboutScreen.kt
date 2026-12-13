@file:Suppress("FunctionNaming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kylecorry.trail_sense.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kylecorry.trail_sense.shared.generated.resources.*
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.TrailLandscape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseListItem
import com.kylecorry.trail_sense.shared.views.compose.TrailSensePage
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import com.kylecorry.trail_sense.shared.views.compose.trailSenseSection

private const val GITHUB_URL = "https://github.com/kylecorry31/Trail-Sense"

/** The app identity, project links and privacy information. */
@Composable
fun AboutScreen(
    version: String,
    onOpenUrl: (String) -> Unit,
    onEmailDeveloper: () -> Unit,
    onLicenses: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val privacyUrl = appString(Res.string.privacy_policy_url)
    val privacySummary = appString(Res.string.about_privacy_summary)
    TrailSensePage(title = appString(Res.string.pref_category_about), backLabel = appString(Res.string.back), modifier = Modifier.testTag("about")) {
        item("identity") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TrailLandscape(Modifier.fillMaxWidth().height(124.dp))
                Text(
                    appString(Res.string.app_name),
                    modifier = Modifier.padding(top = TrailSenseSpacing.md),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    appString(Res.string.about_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    appString(Res.string.about_version, version),
                    modifier = Modifier.padding(top = TrailSenseSpacing.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary
                )
            }
        }
        trailSenseSection("project") {
            row { position ->
                TrailSenseListItem(
                    title = appString(Res.string.pref_github_title),
                    subtitle = appString(Res.string.about_open_source),
                    icon = rememberVectorPainter(Icons.Rounded.Code),
                    trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    position = position,
                    onClick = { onOpenUrl(GITHUB_URL) }
                )
            }
            row { position ->
                TrailSenseListItem(
                    title = appString(Res.string.about_feedback_title),
                    subtitle = appString(Res.string.about_feedback_body),
                    icon = rememberVectorPainter(Icons.Rounded.Email),
                    position = position,
                    onClick = onEmailDeveloper
                )
            }
        }
        trailSenseSection("privacy", footer = privacySummary) {
            row { position ->
                TrailSenseListItem(
                    title = appString(Res.string.pref_privacy_policy_title),
                    trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    position = position,
                    onClick = { onOpenUrl(privacyUrl) }
                )
            }
            row { position ->
                SettingsActionRow(
                    label = appString(Res.string.pref_open_source_licenses_title),
                    position = position,
                    onClick = onLicenses
                )
            }
        }
    }
}
