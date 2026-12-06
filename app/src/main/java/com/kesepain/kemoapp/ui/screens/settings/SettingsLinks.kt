package com.kesepain.kemoapp.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.SettingsLink
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal fun LazyListScope.settingsLinks(
    phone: Boolean,
    notifications: Boolean,
    onOpen: (String) -> Unit,
    onLock: (() -> Unit)?,
    versions: JsonElement? = null,
) {
    val notificationSummary = if (notifications) R.string.enabled else R.string.disabled
    if (phone) {
        item { SectionHeader(stringResource(R.string.phone_app_preferences)) }
        item { SettingsLink(KemoGlyph.Theme, R.string.theme_settings, stringResource(R.string.phone_appearance_summary)) { onOpen("settings") } }
        item { SettingsLink(KemoGlyph.Notifications, R.string.push_notifications, stringResource(notificationSummary)) { onOpen("notifications") } }
        item { SettingsLink(KemoGlyph.Security, R.string.security, stringResource(R.string.security_summary)) { onOpen("security") } }
        item { SettingsLink(KemoGlyph.AppSettings, R.string.app_configuration, stringResource(R.string.phone_permissions_summary)) { onOpen("app-settings") } }
    } else {
        item { SectionHeader(stringResource(R.string.configuration)) }
        item { SettingsLink(KemoGlyph.AgentConfig, R.string.agent_configuration, stringResource(R.string.agent_configuration_summary)) { onOpen("agent-config") } }
        item { SettingsLink(KemoGlyph.AppSettings, R.string.app_configuration, stringResource(R.string.app_configuration_summary)) { onOpen("app-settings") } }
        item { SettingsLink(KemoGlyph.Security, R.string.security, stringResource(R.string.security_summary)) { onOpen("security") } }
        item { SettingsLink(KemoGlyph.Notifications, R.string.push_notifications, stringResource(notificationSummary)) { onOpen("notifications") } }
        item { SettingsLink(KemoGlyph.Theme, R.string.theme, stringResource(R.string.phone_appearance_summary)) { onOpen("settings") } }
        item { SettingsLink(KemoGlyph.RuntimeStatus, R.string.status_title, stringResource(R.string.status_summary)) { onOpen("status") } }
        item { SectionHeader(stringResource(R.string.about)) }
        versionLinks(versions, onOpen)
    }
    if (onLock != null) item {
        OutlinedButton(onClick = onLock, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.lock_app))
        }
    }
}

internal fun LazyListScope.versionLinks(
    versions: JsonElement?,
    onOpen: (String) -> Unit,
    easterEgg: Boolean = false,
) {
    item {
        val version = (versions as? JsonObject)?.let(::JsonRecord)?.text("version").orEmpty().ifBlank { "—" }
        SettingsLink(KemoGlyph.FrameworkVersion, R.string.about_framework_version, version) { onOpen("versions") }
    }
    item {
        SettingsLink(
            KemoGlyph.AppVersion, R.string.about_app_version, installedAppVersion(),
            onIconLongClick = if (easterEgg) ({ onOpen(APP_EASTER_EGG_ROUTE) }) else null,
            onClick = { onOpen("app-about") },
        )
    }
}

@Composable
internal fun installedAppVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty().ifBlank { "—" }
    }
}
