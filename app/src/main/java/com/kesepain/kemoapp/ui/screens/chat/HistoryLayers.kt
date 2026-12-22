package com.kesepain.kemoapp.ui.screens.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.parseHistoryMessages
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.navigation.LocalMobile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

internal data class ProcessPage(
    val cards: List<JsonObject>,
    val items: List<ChatRenderItem>,
    val cursor: Long,
    val more: Boolean,
)

internal fun parseProcessPage(session: String, turn: String, previous: ProcessPage?, payload: JsonObject): ProcessPage {
    require(payload["session_id"] == JsonPrimitive(session))
    val pagination = payload.getValue("pagination").jsonObject
    val more = pagination["has_more_after"] == JsonPrimitive(true)
    val cursor = pagination["last_seq"]?.jsonPrimitive?.longOrNull ?: 0L
    require(!more || cursor > (previous?.cursor ?: 0L))
    val incoming = payload.getValue("cards").jsonArray.map { it.jsonObject }
    require(incoming.all { it["integration_id"] == JsonPrimitive(turn) && !it["card_id"]?.jsonPrimitive?.contentOrNull.isNullOrBlank() })
    require(payload.getValue("integrations").jsonArray.all { it.jsonObject["integration_id"] == JsonPrimitive(turn) })
    val cards = (previous?.cards.orEmpty() + incoming).distinctBy { it["card_id"] }
    val combined = JsonObject(payload + ("cards" to JsonArray(cards)))
    val entries = parseHistoryMessages(combined, session).filterNot { it.role == ChatRole.USER }.map {
        if (it.role == ChatRole.ASSISTANT) it.copy(id = it.id + ":process", hasProcess = false, assistantFinal = null)
        else it.copy(processOwnerId = it.processOwnerId + ":process")
    }
    val items = buildChatRenderItems(entries, streaming = false).filterNot { it is ChatRenderItem.AssistantFooter }
    return ProcessPage(cards, items, cursor, more)
}

internal class ProcessCache {
    var pages by mutableStateOf(emptyMap<String, ProcessPage>())
    private val attempts = mutableStateMapOf<String, Int>()
    private val consumed = mutableMapOf<String, Int>()
    private val errors = mutableStateMapOf<String, Boolean>()
    private val loading = mutableStateMapOf<String, Boolean>()

    @Composable
    fun Fetch(session: String, entry: ChatEntry) {
        val api = LocalMobile.current
        val id = entry.id
        val ticket = attempts[id] ?: 0
        LaunchedEffect(api, ticket) {
            val before = pages[id]
            if (ticket == consumed[id] || before?.more == false) return@LaunchedEffect
            if (api == null) {
                errors[id] = true
                return@LaunchedEffect
            }
            errors[id] = false
            loading[id] = true
            try {
                val page = withContext(Dispatchers.Default) {
                    val data = api.process(session, entry.integrationId, before?.cursor ?: 0L)
                    parseProcessPage(session, entry.integrationId, before, data.jsonObject)
                }
                consumed[id] = ticket
                pages = pages + (id to page)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errors[id] = true
            } finally {
                loading[id] = false
            }
        }
    }

    @Composable
    fun More(entry: ChatEntry) {
        val id = entry.id
        if (loading[id] == true) LinearProgressIndicator(Modifier.fillMaxWidth())
        else TextButton(onClick = { attempts[id] = (attempts[id] ?: 0) + 1 }) {
            Text(stringResource(if (errors[id] == true) R.string.retry else R.string.m_more))
        }
    }
}

@Composable
internal fun rememberProcesses(session: String, entries: List<ChatEntry>, expanded: List<String>): ProcessCache {
    val cache = remember(LocalMobile.current, session) { ProcessCache() }
    for (entry in entries) {
        if (entry.hasProcess && entry.id in expanded) key(entry.id) { cache.Fetch(session, entry) }
    }
    return cache
}

@Composable
internal fun TurnHeading(entry: ChatEntry, expanded: Boolean?, click: () -> Unit) {
    val label = stringResource(if (expanded == true) R.string.assistant_process_collapse else R.string.assistant_process_expand)
    val action = if (expanded == null) Modifier else Modifier.clickable(onClickLabel = label, onClick = click)
    Row(Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhoneBrandMark(34.dp)
        Text("Kemo", style = MaterialTheme.typography.titleSmall)
        if (expanded != null) Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        entry.usage?.elapsedMs?.takeIf { it > 0L }?.let { Text("${it / 1000}s", style = MaterialTheme.typography.labelSmall) }
        if (expanded != null) KemoIcon(if (expanded) KemoGlyph.Collapse else KemoGlyph.Expand, null, Modifier.size(18.dp))
    }
}
