package com.kesepain.kemoapp.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.theme.LocalKemoDesign

@Composable
fun AppSettingsScreen(downloadDirectoryUri: String, onDownloadDirectoryChanged: (String) -> Unit, open: ((String) -> Unit)? = null) {
    val phone = LocalKemoDesign.current
    val context = LocalContext.current
    val directoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            onDownloadDirectoryChanged(uri.toString())
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!phone) item { Text(stringResource(R.string.app_configuration), style = MaterialTheme.typography.headlineSmall) }
        if (open != null) item {
            com.kesepain.kemoapp.ui.navigation.Paper {
                listOf(
                    Triple(com.kesepain.kemoapp.ui.components.KemoGlyph.Theme, R.string.theme_settings, "settings"),
                    Triple(com.kesepain.kemoapp.ui.components.KemoGlyph.Notifications, R.string.push_notifications, "notifications"),
                    Triple(com.kesepain.kemoapp.ui.components.KemoGlyph.Security, R.string.security, "security"),
                ).forEach { (glyph, name, route) ->
                    com.kesepain.kemoapp.ui.navigation.MobileLink(glyph, stringResource(name)) { open(route) }
                }
            }
        }
        item { PermissionCenterCard() }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.download_location), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (downloadDirectoryUri.isBlank()) stringResource(R.string.system_download_directory) else downloadDirectoryUri,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { directoryPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.choose_download_directory))
                    }
                    if (downloadDirectoryUri.isNotBlank()) {
                        OutlinedButton(onClick = { onDownloadDirectoryChanged("") }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.restore_default_download_directory))
                        }
                    }
                }
            }
        }
    }
}
