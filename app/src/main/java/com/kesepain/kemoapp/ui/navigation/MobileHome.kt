package com.kesepain.kemoapp.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.ui.components.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.ui.screens.chat.PhoneBrandMark
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun connectionLabel(refresh: Int = 0): Int {
    val check = panelRead(refresh) { health() }
    return when (check.data?.text("upstream")) {
        "online" -> R.string.connected
        "offline" -> R.string.disconnected
        else -> when {
            check.issue == R.string.disconnected -> R.string.disconnected
            check.issue == null && check.data == null -> R.string.m_checking
            else -> R.string.m_unknown
        }
    }
}

@Composable
internal fun MobileHome(state: AppUiState, open: (String) -> Unit, onLock: (() -> Unit)?, chat: () -> Unit) {
    val account = state.preferences.accounts.firstOrNull { it.id == state.preferences.currentAccountId }
    val connection = connectionLabel()
    val session = state.chatSessionId
    val questions = rememberDecisions(session, state.streaming)
    val stats = panelRead("tokens") { sections("tokens") }.data?.element("runtime") as? JsonObject
    val tokens = (stats?.takeIf { JsonPrimitive("tokens") in (it["included_sections"] as? JsonArray).orEmpty() }?.get("tokens") as? JsonObject)?.let(::JsonRecord)?.text("total_tokens")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().clickable { open("profile") }.heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PhoneBrandMark(34.dp)
                Text(account?.label?.ifBlank { account.boundUser } ?: stringResource(R.string.phone_no_account),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(connection),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (questions.items.isNotEmpty() || state.streaming) item {
            Surface(onClick = chat, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KemoIcon(KemoGlyph.Guidance, null)
                    Text(questions.items.firstOrNull()?.text("question") ?: stringResource(R.string.phone_run_snapshot),
                        Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(if (questions.items.isEmpty()) R.string.phone_return_to_chat else R.string.m_answer))
                }
            }
        }
        item { GroupTitle(R.string.m_running) }
        item {
            Paper {
                MobileLink(KemoGlyph.Tokens, stringResource(R.string.m_usage),
                    tokens?.takeIf(String::isNotEmpty)?.let { stringResource(R.string.m_today, it) }.orEmpty()) { open("usage") }
                HorizontalDivider()
                MobileLink(KemoGlyph.RuntimeStatus, stringResource(R.string.status_title)) { open("status") }
                HorizontalDivider()
                MobileLink(KemoGlyph.Cron, stringResource(R.string.cron_title)) { open("cron") }
                HorizontalDivider()
                MobileLink(KemoGlyph.TaskPlan, stringResource(R.string.m_plans)) { open("plans") }
            }
        }
        item { GroupTitle(R.string.m_reference) }
        item {
            Paper {
                MobileLink(KemoGlyph.Knowledge, stringResource(R.string.m_memory), stringResource(R.string.m_readonly)) { open("memory") }
                HorizontalDivider()
                MobileLink(KemoGlyph.Folder, stringResource(R.string.tab_files)) { open("files") }
                HorizontalDivider()
                MobileLink(KemoGlyph.Knowledge, stringResource(R.string.knowledge)) { open("knowledge") }
                HorizontalDivider()
                MobileLink(KemoGlyph.Modules, stringResource(R.string.modules_title)) { open("modules") }
                HorizontalDivider()
                MobileLink(KemoGlyph.Skills, stringResource(R.string.tablet_skills)) { open("skills") }
            }
        }
        item { GroupTitle(R.string.m_preferences) }
        item {
            Paper {
                MobileLink(KemoGlyph.Account, stringResource(R.string.phone_account_management)) { open("profile") }
                HorizontalDivider()
                MobileLink(KemoGlyph.AgentConfig, stringResource(R.string.agent_configuration)) { open("agent-config") }
                HorizontalDivider()
                MobileLink(KemoGlyph.AppSettings, stringResource(R.string.app_configuration)) { open("app-settings") }
                HorizontalDivider()
                MobileLink(KemoGlyph.AppVersion, stringResource(R.string.about)) { open("about") }
            }
        }
        if (onLock != null) item { OutlinedButton(onLock, Modifier.fillMaxWidth()) { Text(stringResource(R.string.lock_app)) } }
    }
}

@Composable
private fun GroupTitle(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal class DecisionFeed {
    var items by mutableStateOf(emptyList<JsonRecord>())
    var revision by mutableIntStateOf(0)
    var error by mutableStateOf(false)
}

@Composable
internal fun rememberDecisions(session: String, running: Boolean): DecisionFeed {
    val api = LocalMobile.current
    val feed = remember(api, session) { DecisionFeed() }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(feed, running, feed.revision, lifecycle) {
        if (api == null || session.isBlank()) return@LaunchedEffect
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                try {
                    val payload = JsonRecord(api.decisions(session).jsonObject)
                    require(payload.text("session_id") == session)
                    feed.items = payload.children("decisions").filter { it.text("status") == "pending" && it.text("decision_id").isNotBlank() }
                    feed.error = false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if ((e as? BridgeHttpException)?.status in listOf(403,404,405)) {
                        feed.items = emptyList()
                        break
                    }
                    feed.error = true
                }
                if (!running && feed.items.isEmpty()) break
                delay(if (feed.error) 15000L else 6000L)
            } while (true)
        }
    }
    return feed
}

@Composable
internal fun DecisionCard(session: String, feed: DecisionFeed, question: JsonRecord, board: () -> Unit) {
    val api = LocalMobile.current ?: return
    val id = question.text("decision_id")
    var selection by remember(session, id) { mutableStateOf("") }
    var text by remember(session, id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var issue by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val expires = question.number("expires_at")?.times(1000)?.toLong() ?: 0L
    var expired by remember(expires) { mutableStateOf(false) }
    LaunchedEffect(expires) {
        if (expires > 0) {
            delay((expires - System.currentTimeMillis()).coerceAtLeast(0L))
            expired = true
        }
    }
    Paper {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.m_wait), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
            TextButton(board) { Text(stringResource(R.string.m_todo)) }
        }
        Text(question.text("question", "title"), style = MaterialTheme.typography.titleMedium)
        question.children("options").forEach { option ->
            val key = option.text("id")
            Row(Modifier.fillMaxWidth().clickable(enabled = !busy && !expired) { selection = key; text = "" }
                .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selection == key, null)
                Column(Modifier.padding(start = 10.dp)) {
                    Text(option.text("label"))
                    if (option.text("description").isNotEmpty()) Text(option.text("description"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        OutlinedTextField(text, { text = it.take(8000); selection = "" }, Modifier.fillMaxWidth(),
            enabled = !busy && !expired, maxLines = 5, label = { Text(stringResource(R.string.m_other)) })
        if (issue != 0 || expired || feed.error) Text(stringResource(when {
            expired -> R.string.m_conflict
            issue != 0 -> issue
            else -> R.string.m_failed
        }), color = MaterialTheme.colorScheme.error)
        Button(onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        val answer = api.answer(session, id, selection, text).jsonObject["decision"]?.jsonObject
                        check(answer?.get("status") == JsonPrimitive("answered") && answer["decision_id"] == JsonPrimitive(id))
                        feed.items = feed.items.filterNot { it.text("decision_id") == id }
                        android.widget.Toast.makeText(context, R.string.m_answered, android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        issue = if ((e as? BridgeHttpException)?.status == 409) R.string.m_conflict else R.string.m_failed
                    } finally {
                        busy = false
                        feed.revision++
                    }
                }
            }
        }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            enabled = !busy && !expired && (selection.isNotBlank() || text.isNotBlank())) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
            else Text(stringResource(R.string.m_confirm))
        }
    }
}

@Composable
internal fun SessionInfo(session: String, todo: Boolean, dismiss: () -> Unit) {
    var retry by remember { mutableIntStateOf(0) }
    DetailBottomSheet(stringResource(if (todo) R.string.m_todo else R.string.m_summary), dismiss) {
        val result = panelRead(session, todo, retry) { if (todo) board(session) else summary(session) }
        PanelNotice(result) { retry++ }
        val data = (result.data?.element(if (todo) "board" else "summary") as? JsonObject)?.let(::JsonRecord)
        if (result.data != null && data == null) Text(stringResource(R.string.m_empty))
        if (data != null && todo) {
            Text(data.text("goal"), style = MaterialTheme.typography.titleMedium)
            data.children("items").forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(item.text("title"), Modifier.weight(1f))
                    StatusChip(item.text("status"))
                }
                if (item.text("reason").isNotBlank()) Text(item.text("reason"), style = MaterialTheme.typography.bodySmall)
            }
        } else if (data != null) {
            SafeMarkdown(data.text("checkpoint_text"), streaming = false, compact = true, modifier = Modifier.fillMaxWidth(), loadRemoteImages = false)
        }
    }
}
