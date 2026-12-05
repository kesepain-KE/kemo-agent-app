package com.kesepain.kemoapp.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.fileGlyph
import com.kesepain.kemoapp.ui.screens.chat.HistoryActions
import com.kesepain.kemoapp.ui.screens.chat.HistoryUi
import com.kesepain.kemoapp.ui.screens.chat.historyItems
import com.kesepain.kemoapp.ui.screens.chat.historyTitle
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeIndex
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive

internal fun appendKnowledgeCitation(draft: String, workspacePath: String): String {
    if (workspacePath.isBlank()) return draft
    val marker = "@知识:${JsonPrimitive(workspacePath)}"
    if (draft.lineSequence().any { it.trim() == marker }) return draft
    return if (draft.isBlank()) marker else "${draft.trimEnd()}\n$marker"
}

@Composable
internal fun TabletSearch(
    history: HistoryUi,
    actions: HistoryActions,
    knowledge: KnowledgeIndex,
    knowledgeIssue: Int?,
    knowledgeLoading: Boolean,
    onSearchKnowledge: () -> Unit,
    canReference: Boolean,
    onReference: (RemoteFile) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selection by remember { mutableStateOf<JsonRecord?>(null) }
    val normalized = query.trim()
    val page = history.conversations.takeIf { history.query == normalized }
    val sessions = remember(page, history.marks, normalized) { historyItems(page, history.marks, normalized, false).take(20) }
    val references = remember(knowledge, normalized) { knowledge.documents(normalized) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(history.accountKey, history.available, normalized) {
        if (history.available) {
            if (normalized.isNotBlank()) delay(250)
            actions.load(normalized, false)
        }
    }
    LaunchedEffect(history.accountKey, history.available) { if (history.available) onSearchKnowledge() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(.9f).heightIn(max = 540.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.tablet_search_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { KemoIcon(KemoGlyph.Close, stringResource(R.string.close)) }
                }
                OutlinedTextField(
                    query, { query = it.take(200); selection = null },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text(stringResource(R.string.tablet_search_hint)) },
                    leadingIcon = { KemoIcon(KemoGlyph.Search, null) },
                    singleLine = true,
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    item { ResultHeading(R.string.history) }
                    if (sessions.isEmpty()) item {
                        ResultHeading(when {
                            !history.available && !history.loading -> R.string.disconnected
                            history.issue != null -> history.issue
                            history.loading || history.query != normalized -> R.string.phone_history_waiting
                            else -> R.string.phone_no_matching_history
                        })
                    }
                    items(sessions, key = { "session:${it.text("session_id")}" }) { item ->
                        ListItem(
                            headlineContent = { ResultTitle(historyTitle(item)) },
                            leadingContent = { KemoIcon(KemoGlyph.History, null) },
                            trailingContent = {
                                val selected = item == selection
                                TextButton(
                                    enabled = history.allowChanges,
                                    onClick = {
                                        if (selected) {
                                            actions.select(item.text("session_id"))
                                            onDismiss()
                                        } else selection = item
                                    },
                                ) { Text(stringResource(if (selected) R.string.confirm_switch else R.string.tablet_open_session)) }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                    item { ResultHeading(R.string.knowledge) }
                    if (references.isEmpty()) item {
                        ResultHeading(when {
                            !history.available -> R.string.disconnected
                            knowledgeIssue != null -> knowledgeIssue
                            knowledgeLoading -> R.string.reference_waiting
                            else -> R.string.knowledge_no_match
                        })
                    }
                    items(references, key = { "file:${it.location.scope}:${it.location.path}" }) { entry ->
                        val file = knowledge.file(entry)
                        ListItem(
                            headlineContent = { ResultTitle(entry.title.ifBlank { entry.name }) },
                            supportingContent = { ResultTitle(file.workspacePath.ifBlank { file.path }) },
                            leadingContent = { KemoIcon(fileGlyph(entry.name), null) },
                            trailingContent = {
                                TextButton(
                                    enabled = canReference && file.workspacePath.isNotBlank(),
                                    onClick = { onReference(file); onDismiss() },
                                ) { Text(stringResource(R.string.tablet_reference)) }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultHeading(id: Int) {
    Text(
        stringResource(id), Modifier.padding(top = 12.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ResultTitle(text: String) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
