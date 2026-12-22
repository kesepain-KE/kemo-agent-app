package com.kesepain.kemoapp.ui.screens.knowledge

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.RefreshButton
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.fileGlyph
import com.kesepain.kemoapp.ui.screens.files.FileActions
import com.kesepain.kemoapp.ui.screens.files.FileActionsMenu
import com.kesepain.kemoapp.ui.screens.files.FilePreviewDialog
import com.kesepain.kemoapp.ui.screens.files.copyWorkspacePath
import kotlinx.serialization.json.JsonElement

@Composable
internal fun KnowledgeScreen(
    value: JsonElement?,
    issue: Int?,
    loading: Boolean,
    accountId: String,
    onRefresh: () -> Unit,
    actions: FileActions,
    available: Boolean,
    onReference: ((RemoteFile) -> Unit)? = null,
    readOnly: Boolean = false,
    onPreview: ((RemoteFile) -> Unit)? = null,
    headerInToolbar: Boolean = false,
) {
    val index = remember(value) { KnowledgeIndex.parse(value) }
    var scope by rememberSaveable(accountId) { mutableStateOf("") }
    var path by rememberSaveable(accountId) { mutableStateOf("") }
    var query by rememberSaveable(accountId, scope, path) { mutableStateOf("") }
    var selected by remember(accountId) { mutableStateOf<KnowledgeEntry?>(null) }
    val location = KnowledgeLocation(scope, path).takeIf(index::contains)
    val navigate: (KnowledgeLocation?) -> Unit = {
        scope = it?.scope.orEmpty()
        path = it?.path.orEmpty()
        query = ""
    }
    val context = LocalContext.current
    LaunchedEffect(accountId, available) { if (available && value == null) onRefresh() }
    LaunchedEffect(index) {
        if (value != null && scope.isNotBlank() && location == null) {
            var parent = KnowledgeLocation(scope, path).parent
            while (parent != null && !index.contains(parent)) parent = parent.parent
            navigate(parent)
        }
    }
    BackHandler(enabled = location != null && selected == null) { navigate(location?.parent) }

    val entries = remember(index, location, query) {
        location?.let(index::children).orEmpty().filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (!headerInToolbar) SectionHeader(stringResource(R.string.knowledge), glyph = KemoGlyph.Knowledge) {
            if (available) RefreshButton(onClick = onRefresh, loading = loading)
        }
        KnowledgePath(location, navigate)
        if (location != null) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text(stringResource(R.string.knowledge_search_folder)) },
                leadingIcon = { KemoIcon(KemoGlyph.Search, null) },
                shape = MaterialTheme.shapes.large,
                singleLine = true,
            )
        }

        key(location) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (issue != null) item { ReferenceMessage(issue) }
                if (value == null && issue == null) item {
                    ReferenceMessage(if (readOnly && !available) R.string.disconnected else R.string.reference_waiting)
                }
                if (location == null) {
                    items(index.scopes, key = { it }) { item ->
                        val root = KnowledgeLocation(item)
                        KnowledgeFolderCard(stringResource(scopeLabel(item)), index.workspacePath(root), actions.copied) {
                            navigate(root)
                        }
                    }
                    if (value != null && index.scopes.isEmpty() && issue == null) item { ReferenceMessage(R.string.no_knowledge) }
                } else {
                    items(entries, key = { it.location.path }) { entry ->
                        if (entry.directory) {
                            KnowledgeFolderCard(entry.name, index.workspacePath(entry.location), actions.copied) {
                                navigate(entry.location)
                            }
                        } else {
                            val summary = entry.size?.let { Formatter.formatShortFileSize(context, it) }
                            val file = index.file(entry)
                            KnowledgeCard(
                                entry.name, folder = false, summary = summary, enabled = available,
                                action = {
                                    if (onReference != null) TextButton(
                                        enabled = available && file.workspacePath.isNotBlank(),
                                        onClick = { onReference(file) },
                                    ) { Text(stringResource(R.string.tablet_reference)) }
                                    FileActionsMenu(file, actions, available, readOnly)
                                },
                            ) { if (onPreview != null) onPreview(file) else selected = entry }
                        }
                    }
                    if (entries.isEmpty()) item {
                        ReferenceMessage(if (query.isBlank()) R.string.knowledge_folder_empty else R.string.knowledge_no_match)
                    }
                }
            }
        }
    }

    if (available) selected?.let { entry ->
        FilePreviewDialog(index.file(entry), actions, onDismiss = { selected = null })
    }
}

@Composable
private fun KnowledgePath(location: KnowledgeLocation?, onSelect: (KnowledgeLocation?) -> Unit) {
    val trail = remember(location) {
        generateSequence(location) { it.parent }.toList().asReversed()
    }
    val scroll = rememberLazyListState()
    LaunchedEffect(trail) { scroll.scrollToItem(trail.size) }
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (location != null) IconButton(onClick = { onSelect(location.parent) }) {
                KemoIcon(KemoGlyph.Back, stringResource(R.string.knowledge_parent_folder))
            }
            LazyRow(
                state = scroll,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    TextButton(onClick = { onSelect(null) }, enabled = location != null) {
                        Text(stringResource(R.string.knowledge))
                    }
                }
                items(trail, key = { "${it.scope}:${it.path}" }) { step ->
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { onSelect(step) }, enabled = step != location) {
                        Text(
                            if (step.path.isEmpty()) stringResource(scopeLabel(step.scope)) else step.path.substringAfterLast('/'),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KnowledgeFolderCard(
    title: String,
    workspacePath: String,
    onCopied: () -> Unit,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    val copy: (@Composable () -> Unit)? = if (workspacePath.isBlank()) null else {
        {
            IconButton(onClick = { copyWorkspacePath(context, title, workspacePath, onCopied) }) {
                KemoIcon(KemoGlyph.Copy, stringResource(R.string.file_copy_relative_path))
            }
        }
    }
    KnowledgeCard(title, folder = true, action = copy, onClick = onOpen)
}

@Composable
private fun KnowledgeCard(
    title: String,
    folder: Boolean,
    summary: String? = null,
    enabled: Boolean = true,
    action: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KemoIcon(if (folder) KemoGlyph.Folder else fileGlyph(title), null, enabled = enabled)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (summary != null) Text(summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (action == null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            else action()
        }
    }
}

@Composable
private fun ReferenceMessage(message: Int) {
    Text(stringResource(message), modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun scopeLabel(scope: String): Int = when (scope) {
    "user" -> R.string.knowledge_user
    "shared" -> R.string.knowledge_shared
    else -> R.string.knowledge_global
}
