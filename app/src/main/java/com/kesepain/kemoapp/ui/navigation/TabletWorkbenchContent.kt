package com.kesepain.kemoapp.ui.navigation

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.MainViewModel
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.repo.FileArea
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.RefreshButton
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.fileGlyph
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.screens.files.FileActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import java.text.NumberFormat

internal enum class TabletReferenceTab(val label: Int) {
    Knowledge(R.string.knowledge), Skills(R.string.tablet_skills), Modules(R.string.modules_title),
}

@Composable
internal fun TabletReference(showTabs: Boolean, content: @Composable (TabletReferenceTab) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(TabletReferenceTab.Knowledge) }
    Column(Modifier.fillMaxSize()) {
        if (showTabs) {
            WorkbenchTabs(TabletReferenceTab.entries, tab, { it.label }) { tab = it }
            Text(
                stringResource(R.string.tablet_reference_hint),
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(Modifier.weight(1f)) { content(tab) }
    }
}

@Composable
internal fun TabletSkills(account: String, online: Boolean, read: suspend (String) -> JsonElement) {
    var refresh by remember { mutableIntStateOf(0) }
    val data = tabletRead(account, online, refresh) { read(account) }
    val skills = remember(data.value) { data.value.records("items") }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            SectionHeader(stringResource(R.string.tablet_skills), glyph = KemoGlyph.Skills) {
                RefreshButton(onClick = { refresh++ }, enabled = online, loading = data.loading)
            }
        }
        if (skills.isEmpty() || data.issue != null) item {
            WorkbenchMessage(data.issue ?: if (data.loading) R.string.reference_waiting else R.string.tablet_no_skills)
        }
        items(skills) { skill ->
            Surface(
                modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(skill.text("title", "name"), style = MaterialTheme.typography.titleSmall)
                    val summary = skill.text("description")
                    if (summary.isNotBlank()) Text(summary, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private enum class UsageGroup(val wire: String, val label: Int) {
    Day("day", R.string.tablet_usage_day), Model("model", R.string.tablet_usage_model),
}

@Composable
internal fun TabletTokenUsage(account: String, online: Boolean, refresh: Int, read: suspend (String, String) -> JsonElement) {
    var group by rememberSaveable { mutableStateOf(UsageGroup.Day) }
    val data = tabletRead(account, online, refresh, group) { read(group.wire, account) }
    val rows = remember(data.value) { data.value.records("series") }
    val largest = rows.maxOfOrNull { (it.number("input") ?: 0.0) + (it.number("output") ?: 0.0) } ?: 0.0
    val format = remember { NumberFormat.getIntegerInstance() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                SectionHeader(stringResource(R.string.status_token_panel), glyph = KemoGlyph.Tokens)
            }
            WorkbenchTabs(UsageGroup.entries, group, { it.label }) { group = it }
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rows.isEmpty() || data.issue != null) {
                    WorkbenchMessage(data.issue ?: if (data.loading) R.string.reference_waiting else R.string.phone_usage_waiting)
                }
                rows.forEach { row ->
                    val bucket = row.text("bucket")
                    val name = if (bucket == "unknown") stringResource(R.string.tablet_usage_unknown) else bucket
                    val total = (row.number("input") ?: 0.0) + (row.number("output") ?: 0.0)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                        Text(format.format(total.toLong()), style = MaterialTheme.typography.labelLarge)
                    }
                    if (largest > 0.0) LinearProgressIndicator(
                        progress = { (total / largest).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                    )
                }
            }
        }
    }
}

private enum class TabletFilesTab(val label: Int) {
    Artifacts(R.string.tablet_granted_artifacts), Browser(R.string.tab_files),
}

@Composable
internal fun TabletFiles(
    account: String,
    online: Boolean,
    viewModel: MainViewModel,
    actions: FileActions,
    browser: @Composable () -> Unit,
    onPreview: (RemoteFile) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(TabletFilesTab.Artifacts) }
    Column(Modifier.fillMaxSize()) {
        WorkbenchTabs(TabletFilesTab.entries, tab, { it.label }) { tab = it }
        Box(Modifier.weight(1f)) {
            if (tab == TabletFilesTab.Artifacts) ArtifactList(account, online, viewModel, actions, onPreview)
            else browser()
        }
    }
}

@Composable
private fun ArtifactList(
    account: String, online: Boolean, viewModel: MainViewModel, actions: FileActions, onPreview: (RemoteFile) -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    val data = tabletRead(account, online, refresh) { viewModel.readArtifacts(account) }
    val rows = remember(data.value) {
        data.value.records("items").filter { it.text("grant_id").isNotBlank() && it.text("revoked_at").isBlank() }
    }
    var revoke by remember(account) { mutableStateOf<RemoteFile?>(null) }
    var revoking by remember(account) { mutableStateOf(false) }
    var issue by remember(account) { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            SectionHeader(stringResource(R.string.tablet_granted_artifacts), glyph = KemoGlyph.Download) {
                RefreshButton(onClick = { issue = null; refresh++ }, enabled = online, loading = data.loading)
            }
        }
        val message = issue ?: data.issue ?: if (data.loading) R.string.reference_waiting
            else R.string.no_files.takeIf { rows.isEmpty() }
        if (message != null) item { WorkbenchMessage(message) }
        items(rows, key = { it.text("grant_id") }) { row ->
            val fileName = row.text("file_name", "display_name")
            val displayName = row.text("display_name").ifBlank { fileName }
            val file = RemoteFile(FileArea.Generated, fileName, fileName, grantId = row.text("grant_id"))
            Surface(
                onClick = { onPreview(file) }, enabled = online,
                modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KemoIcon(
                        fileGlyph(fileName, row.text("mime_type", "content_type")), null,
                        Modifier.padding(end = 8.dp).size(22.dp), enabled = online,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(displayName, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        row.number("size_bytes")?.let {
                            Text(Formatter.formatShortFileSize(context, it.toLong()), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    TextButton(
                        onClick = { actions.download(file) }, enabled = online && "download:${file.key}" !in actions.pendingKeys,
                    ) { Text(stringResource(R.string.download)) }
                    TextButton(onClick = { revoke = file }, enabled = online && !revoking) {
                        Text(stringResource(R.string.tablet_revoke))
                    }
                }
            }
        }
    }
    revoke?.let { file ->
        AlertDialog(
            onDismissRequest = { if (!revoking) revoke = null },
            title = { Text(stringResource(R.string.tablet_revoke)) },
            text = { Text(stringResource(R.string.tablet_revoke_confirm, file.name)) },
            confirmButton = {
                TextButton(enabled = online && !revoking, onClick = {
                    revoking = true
                    scope.launch {
                        try {
                            viewModel.revokeArtifact(file.grantId, account)
                            issue = null
                            refresh++
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            issue = referenceIssue(failure, R.string.feedback_file_action_failed)
                        } finally {
                            revoking = false
                            revoke = null
                        }
                    }
                }) { Text(stringResource(R.string.tablet_revoke)) }
            },
            dismissButton = {
                TextButton(enabled = !revoking, onClick = { revoke = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private data class TabletRead(val value: JsonElement? = null, val issue: Int? = null, val loading: Boolean = false)

@Composable
private fun tabletRead(
    account: String,
    online: Boolean,
    refresh: Int,
    group: Any? = null,
    read: suspend () -> JsonElement,
): TabletRead {
    var data by remember(account, online, group) { mutableStateOf(TabletRead(loading = online)) }
    LaunchedEffect(account, online, refresh, group) {
        if (online) {
            data = TabletRead(loading = true)
            data = try {
                TabletRead(value = read())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                TabletRead(issue = referenceIssue(failure, R.string.reference_read_failed))
            }
        }
    }
    return if (online) data else TabletRead(issue = R.string.disconnected)
}

private fun referenceIssue(failure: Exception, default: Int): Int = when {
    failure is BridgeHttpException && failure.code == "capability_not_granted" -> R.string.reference_not_exposed
    failure is BridgeHttpException && failure.code == "artifact_not_granted" -> R.string.file_not_granted
    else -> default
}

@Composable
private fun WorkbenchMessage(id: Int) {
    Text(stringResource(id), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
