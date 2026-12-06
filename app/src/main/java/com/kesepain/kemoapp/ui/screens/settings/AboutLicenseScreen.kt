package com.kesepain.kemoapp.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal enum class AboutLicenseDocument(
    val route: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val fileName: String,
) {
    Project("project-license", R.string.about_project_license, R.string.about_project_license_summary, "kemo-agent-app-LICENSE.txt"),
    ThirdParty("android-notices", R.string.about_third_party, R.string.about_third_party_summary, "kemo-android-NOTICES.txt"),
}

private fun Context.readLicense(document: AboutLicenseDocument): String =
    assets.open("licenses/${document.fileName}").bufferedReader().use { it.readText() }

@Composable
internal fun AboutLicenseScreen(document: AboutLicenseDocument) {
    val context = LocalContext.current
    val result by produceState<Result<String>?>(null, context, document) {
        value = withContext(Dispatchers.IO) { runCatching { context.readLicense(document) } }
    }
    val text = result?.getOrNull()
    val paragraphs = remember(text) { text?.trim()?.split(Regex("\\r?\\n[ \\t]*\\r?\\n")) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Boolean?>(null) }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            saving = true
            scope.launch {
                saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = text ?: context.readLicense(document)
                        val stream = context.contentResolver.openOutputStream(uri)
                            ?: throw IOException("Document provider did not open an output stream")
                        stream.bufferedWriter().use { it.write(content) }
                    }.isSuccess
                }
                saving = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        when {
            result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            paragraphs == null -> Text(stringResource(R.string.about_license_read_failed), Modifier.padding(16.dp))
            else -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LoadingOutlinedButton(
                        onClick = {
                            saved = null
                            try {
                                createFile.launch(document.fileName)
                            } catch (_: ActivityNotFoundException) {
                                saved = false
                            }
                        },
                        loading = saving,
                    ) { Text(stringResource(R.string.about_save_license)) }
                    saved?.let { success ->
                        Text(
                            stringResource(if (success) R.string.about_license_saved else R.string.about_license_save_failed),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (success) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(paragraphs) { paragraph ->
                        Text(paragraph.trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
