package com.kesepain.kemoapp.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.*
import com.kesepain.kemoapp.ui.screens.chat.contextTokenSnapshot
import kotlinx.serialization.json.JsonObject
import java.text.NumberFormat

@Composable
internal fun MobileStatus(state: AppUiState, usage: () -> Unit) {
    val session = state.chatSessionId
    var refresh by remember { mutableIntStateOf(0) }
    val connection = connectionLabel(refresh)
    val report = panelRead(session, refresh) { sections("summary,api,tokens,storage", session) }
    val root = report.data
    val runtime = root?.child("runtime")
    val included = runtime?.element("included_sections").stringItems()
    val legacy = included.isEmpty()
    val overview = (if (legacy) root else (state.status as? JsonObject)?.let(::JsonRecord))?.child("overview")
    val api = runtime?.child("api") ?: if (legacy) overview?.child("provider") else null
    val tokens = runtime?.child("tokens")
    val snapshot = contextTokenSnapshot(root?.source, session, state.chatContext)
    val user = state.preferences.accounts.firstOrNull { it.id == state.preferences.currentAccountId }?.boundUser.orEmpty()
    val formatter = remember { NumberFormat.getIntegerInstance() }
    val context = LocalContext.current
    val storage = runtime?.child("storage")?.children("databases").orEmpty()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(user.ifBlank { stringResource(R.string.phone_no_account) }, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(connection), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.configured) RefreshButton(onClick = { refresh++ }, loading = root == null && report.issue == null)
            }
            PanelNotice(report) { refresh++ }
        }
        if (root == null) return@LazyColumn
        item {
            Paper {
                Heading(R.string.status_context_capacity)
                if (snapshot.available) {
                    Text(stringResource(R.string.status_percent_value, snapshot.percent), style = MaterialTheme.typography.headlineMedium)
                    LinearProgressIndicator(progress = { (snapshot.percent / 100).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    Metric(R.string.status_context_used, formatter.format(snapshot.totalTokens) + " / " + formatter.format(snapshot.capacityTokens))
                } else Text(stringResource(R.string.context_data_unavailable))
                val rounds = snapshot.integrationCount?.toString() ?: runtime?.child("context")?.text("rounds").orEmpty()
                val limit = runtime?.child("context")?.text("round_limit")?.toLongOrNull()?.takeIf { it > 0 }
                Metric(R.string.m_rounds, rounds.ifBlank { "—" } + " / " + (limit?.toString() ?: "—"))
            }
        }
        if (api != null && (legacy || "api" in included)) item {
            Paper {
                Heading(R.string.status_model_panel)
                Metric(R.string.status_current_model, api.text("model"))
                Metric(R.string.status_model_protocol, api.text("type", "protocol"))
                Metric(R.string.reasoning_effort, api.text("thinking_effort", "reasoning_effort"))
            }
        }
        if (tokens != null && (legacy || "tokens" in included)) item {
            Paper {
                MobileLink(KemoGlyph.Tokens, stringResource(R.string.m_usage), stringResource(R.string.m_usage_scope), usage)
                HorizontalDivider()
                listOf(R.string.status_token_total to "total_tokens", R.string.status_token_sent to "sent_tokens",
                    R.string.status_token_received to "received_tokens", R.string.status_token_cached to "cached_tokens",
                    R.string.status_request_count to "request_count").forEach { (label, field) ->
                    Metric(label, tokens.number(field)?.let { formatter.format(it) }.orEmpty())
                }
                Metric(R.string.status_cache_rate, tokens.number("cache_rate")?.let { stringResource(R.string.status_percent_value, it) }.orEmpty())
            }
        }
        val knowledge = overview?.child("counts")?.text("knowledge_documents", "knowledge", "documents")
        if (!knowledge.isNullOrBlank()) item { Paper { Metric(R.string.status_knowledge_count, knowledge) } }
        if ("storage" in included && storage.isNotEmpty()) item {
            Paper {
                Heading(R.string.m_storage)
                storage.forEach { db ->
                    val bytes = db.number("main_bytes")?.toLong()
                    val wal = db.number("wal_bytes")?.toLong()
                    val size = if (bytes != null && wal != null)
                        android.text.format.Formatter.formatShortFileSize(context, bytes + wal) else "—"
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(db.text("key"), Modifier.weight(1f))
                        Text(listOf(db.text("state"), size).filter(String::isNotBlank).joinToString(" · "))
                    }
                }
            }
        }
    }
}

private fun JsonRecord.child(name: String) = (element(name) as? JsonObject)?.let(::JsonRecord)

@Composable
private fun Heading(title: Int) {
    Text(stringResource(title), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Metric(title: Int, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, Modifier.weight(1.3f), style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
