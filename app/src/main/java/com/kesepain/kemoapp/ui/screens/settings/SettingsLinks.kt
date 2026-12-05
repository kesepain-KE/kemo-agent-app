package com.kesepain.kemoapp.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.SettingsLink
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal fun LazyListScope.settingsLinks(
    phone: Boolean,
    notifications: Boolean,
    versions: JsonElement?,
    onOpen: (String) -> Unit,
    onLock: (() -> Unit)?,
) {
    val notificationSummary = if (notifications) R.string.enabled else R.string.disabled
    if (phone) {
        item { SectionHeader(stringResource(R.string.phone_app_preferences)) }
        item { SettingsLink(Icons.Default.Palette, R.string.theme_settings, stringResource(R.string.phone_appearance_summary)) { onOpen("settings") } }
        item { SettingsLink(Icons.Default.NotificationsNone, R.string.push_notifications, stringResource(notificationSummary)) { onOpen("notifications") } }
        item { SettingsLink(Icons.Default.Security, R.string.security, stringResource(R.string.security_summary)) { onOpen("security") } }
        item { SettingsLink(Icons.Default.Settings, R.string.app_configuration, stringResource(R.string.phone_permissions_summary)) { onOpen("app-settings") } }
        lockAppItem(onLock)
    } else {
        item { SectionHeader(stringResource(R.string.configuration)) }
        item { SettingsLink(Icons.Default.Tune, R.string.agent_configuration, stringResource(R.string.agent_configuration_summary)) { onOpen("agent-config") } }
        item { SettingsLink(Icons.Default.Settings, R.string.app_configuration, stringResource(R.string.app_configuration_summary)) { onOpen("app-settings") } }
        item { SettingsLink(Icons.Default.Security, R.string.security, stringResource(R.string.security_summary)) { onOpen("security") } }
        item { SettingsLink(Icons.Default.NotificationsNone, R.string.push_notifications, stringResource(notificationSummary)) { onOpen("notifications") } }
        item { SettingsLink(Icons.Default.Palette, R.string.theme, stringResource(R.string.phone_appearance_summary)) { onOpen("settings") } }
        item { SettingsLink(Icons.Default.Assessment, R.string.status_title, stringResource(R.string.status_summary)) { onOpen("status") } }
    }
    item { SectionHeader(stringResource(R.string.about)) }
    item {
        val version = (versions as? JsonObject)?.let(::JsonRecord)?.text("version").orEmpty().ifBlank { "—" }
        SettingsLink(Icons.Default.Info, R.string.about_framework_version, version) { onOpen("versions") }
    }
    item {
        val context = LocalContext.current
        val version = remember(context) {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                .getOrNull().orEmpty().ifBlank { "—" }
        }
        val onIconLongClick: (() -> Unit)? = if (phone) {
            { onOpen(APP_EASTER_EGG_ROUTE) }
        } else null
        SettingsLink(
            Icons.Default.Android, R.string.about_app_version, version,
            onIconLongClick = onIconLongClick,
            onClick = { onOpen("app-about") },
        )
    }
    if (!phone) lockAppItem(onLock)
}

private fun LazyListScope.lockAppItem(onLock: (() -> Unit)?) {
    if (onLock != null) item {
        OutlinedButton(onClick = onLock, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.lock_app))
        }
    }
}
