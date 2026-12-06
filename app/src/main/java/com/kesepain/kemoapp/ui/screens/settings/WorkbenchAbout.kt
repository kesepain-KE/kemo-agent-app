package com.kesepain.kemoapp.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.SettingsLink
import com.kesepain.kemoapp.ui.navigation.WorkbenchTabs
import com.kesepain.kemoapp.update.AppUpdateRepository
import kotlinx.serialization.json.JsonElement

private enum class AboutPage(val label: Int) {
    Overview(R.string.about),
    Licenses(R.string.about_licenses),
    Developer(R.string.about_developer),
}

private const val MAINTAINER_SITE = "https://kesepain.com/"
private const val MAINTAINER_EMAIL = "kesepain@kesepain.com"

@Composable
internal fun WorkbenchAbout(
    versions: JsonElement?,
    avatar: ByteArray?,
    onLoadAvatar: () -> Unit,
    onOpen: (String) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(AboutPage.Overview) }
    val pages = rememberSaveableStateHolder()
    val context = LocalContext.current
    val opacity = remember(page) { Animatable(0.92f) }
    LaunchedEffect(page) {
        if (page == AboutPage.Developer) onLoadAvatar()
        opacity.animateTo(1f, tween(140))
    }
    Column(Modifier.fillMaxSize()) {
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        WorkbenchTabs(AboutPage.entries, page, { it.label }) { page = it }
        Box(
            Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = opacity.value },
            contentAlignment = Alignment.TopCenter,
        ) {
            pages.SaveableStateProvider(page) {
                LazyColumn(
                    Modifier.widthIn(max = 560.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (page) {
                        AboutPage.Overview -> {
                            item {
                                AboutIdentity(
                                    title = stringResource(R.string.app_name),
                                    subtitle = stringResource(R.string.about_current_version, installedAppVersion()),
                                    description = stringResource(R.string.about_app_intro),
                                ) {
                                    Image(painterResource(R.drawable.kemo_brand_internal), null, Modifier.size(80.dp))
                                }
                            }
                            versionLinks(versions, onOpen, easterEgg = true)
                            item {
                                SettingsLink(KemoGlyph.File, R.string.about_project_link, stringResource(R.string.about_project_link_value)) {
                                    openExternalUrl(context, AppUpdateRepository.GITHUB_PROJECT_URL)
                                }
                            }
                        }
                        AboutPage.Licenses -> {
                            items(AboutLicenseDocument.entries.size) { index ->
                                val document = AboutLicenseDocument.entries[index]
                                AboutCard {
                                    Text(stringResource(document.title), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(document.summary), style = MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(onClick = { onOpen(document.route) }) {
                                        Text(stringResource(R.string.about_view_license))
                                    }
                                }
                            }
                            item {
                                AboutCard {
                                    Text(stringResource(R.string.about_license_unverified), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(R.string.about_license_unverified_summary), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        AboutPage.Developer -> {
                            item {
                                AboutIdentity(
                                    title = "kesepain",
                                    subtitle = stringResource(R.string.about_maintainer),
                                    description = stringResource(R.string.about_developer_intro),
                                ) { MaintainerAvatar(avatar, 80.dp) }
                            }
                            item { SettingsLink(KemoGlyph.Account, R.string.about_open_github_profile, "@kesepain-KE") {
                                openExternalUrl(context, AppUpdateRepository.GITHUB_PROFILE_URL)
                            } }
                            item { SettingsLink(KemoGlyph.File, R.string.about_developer_site, "kesepain.com") {
                                openExternalUrl(context, MAINTAINER_SITE)
                            } }
                            item { SettingsLink(KemoGlyph.Notifications, R.string.about_developer_email, MAINTAINER_EMAIL) {
                                openExternalUrl(context, "mailto:$MAINTAINER_EMAIL")
                            } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutIdentity(title: String, subtitle: String, description: String, mark: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        mark()
        AboutCard {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AboutCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

internal fun openExternalUrl(context: Context, url: String) {
    try {
        val action = if (url.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
        context.startActivity(Intent(action, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.about_link_unavailable, Toast.LENGTH_SHORT).show()
    }
}
