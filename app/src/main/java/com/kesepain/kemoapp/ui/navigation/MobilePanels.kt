package com.kesepain.kemoapp.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.repo.KemoRepository
import com.kesepain.kemoapp.ui.components.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*

internal val LocalMobile = staticCompositionLocalOf<KemoRepository.Mobile?> { null }

internal data class PanelRead(val data: JsonRecord? = null, val issue: Int? = null)

@Composable
internal fun panelRead(
    vararg keys: Any?,
    read: suspend KemoRepository.Mobile.() -> JsonElement,
): PanelRead {
    val api = LocalMobile.current ?: return PanelRead(issue = R.string.disconnected)
    val request = keys.toList()
    val result = remember(api, request) { mutableStateOf(PanelRead()) }
    LaunchedEffect(api, request) {
        result.value = try {
            PanelRead(JsonRecord(api.read().jsonObject))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PanelRead(issue = when ((e as? BridgeHttpException)?.status) {
                403, 404, 405 -> R.string.reference_not_exposed
                else -> R.string.m_failed
            })
        }
    }
    return result.value
}

@Composable
internal fun PanelNotice(result: PanelRead, retry: () -> Unit) {
    if (result.data != null) return
    if (result.issue == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
    } else {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(result.issue), style = MaterialTheme.typography.bodyMedium)
            if (result.issue != R.string.disconnected) TextButton(onClick = retry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
internal fun Paper(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), content = content)
    }
}

@Composable
internal fun MobileLink(glyph: KemoGlyph, label: String, detail: String = "", click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = click)
        .heightIn(min = 60.dp).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(37.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) { KemoIcon(glyph, null, Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun PageButtons(previous: (() -> Unit)?, next: (() -> Unit)?) {
    if (previous != null || next != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(enabled = previous != null, onClick = { previous?.invoke() }) { Text(stringResource(R.string.previous_page)) }
        TextButton(enabled = next != null, onClick = { next?.invoke() }) { Text(stringResource(R.string.next_page)) }
    }
}

private val periods = listOf("today", "7d", "30d", "year", "all")
private val dimensions = listOf("model", "session", "turn", "agent", "task", "tool", "call", "purpose", "request")

@Composable
internal fun MobileUsage() {
    val periodLabels = androidx.compose.ui.res.stringArrayResource(R.array.m_period)
    val groups = androidx.compose.ui.res.stringArrayResource(R.array.m_group)
    var period by rememberSaveable { mutableIntStateOf(1) }
    var group by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(1) }
    var filters by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
    var menu by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val report = panelRead(period, group, page, filters, retry) {
        usage(periods[period], dimensions[group], page, filters).also {
            require(it.jsonObject["tokens"] is JsonObject && it.jsonObject["rows"] is JsonArray)
        }
    }
    val root = report.data
    val stats = (root?.element("tokens") as? JsonObject)?.let(::JsonRecord)
    val rows = root?.children("rows").orEmpty()
    val max = rows.maxOfOrNull { it.number("total_tokens") ?: 0.0 }?.coerceAtLeast(1.0) ?: 1.0
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(period, group, page, filters) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                periodLabels.forEachIndexed { i, name ->
                    FilterChip(period == i, { period = i; page = 1; filters = emptyMap() }, { Text(name) })
                }
            }
            PanelNotice(report) { retry++ }
        }
        if (stats != null) item {
            Paper {
                Text(periodLabels[period] + " · " + stringResource(R.string.m_total), style = MaterialTheme.typography.labelLarge)
                Text(stats.text("total_tokens").ifBlank { "—" }, style = MaterialTheme.typography.headlineLarge)
                val bars = stats.element("trend").stringItems().mapNotNull { it.toFloatOrNull() }
                val labels = stats.element("labels").stringItems()
                if (bars.isNotEmpty()) {
                    val peak = (bars.maxOrNull() ?: 1f).coerceAtLeast(1f)
                    val color = MaterialTheme.colorScheme.primary
                    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = 6.dp)) {
                        val step = size.width / bars.size
                        val gap = (step * .13f).coerceAtMost(6.dp.toPx())
                        bars.forEachIndexed { index, count ->
                            val height = size.height * (count / peak).coerceIn(0f, 1f)
                            drawRoundRect(color.copy(alpha = if (index == bars.lastIndex) 1f else .48f),
                                topLeft = androidx.compose.ui.geometry.Offset(index * step + gap, size.height - height),
                                size = androidx.compose.ui.geometry.Size(step - 2 * gap, height),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(minOf(4.dp.toPx(), step / 5f)))
                        }
                    }
                    if (labels.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(labels.first(), style = MaterialTheme.typography.labelSmall)
                        Text(labels.last(), style = MaterialTheme.typography.labelSmall)
                    }
                }
                val counts = listOf("sent_tokens", "received_tokens", "cache_rate", "request_count")
                val titles = androidx.compose.ui.res.stringArrayResource(R.array.m_counts)
                counts.forEachIndexed { i, field ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(titles[i])
                        Text(stats.text(field).let { if (it.isBlank()) "—" else if (i == 2) "$it%" else it })
                    }
                }
                if (stats.boolean("estimated") == true) Text(stringResource(R.string.context_runtime_estimate))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.m_distribution), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Box {
                    TextButton({ menu = true }) { Text(groups[group]); KemoIcon(KemoGlyph.Expand, null) }
                    DropdownMenu(menu, { menu = false }) {
                        groups.forEachIndexed { i, name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { group = i; page = 1; menu = false })
                        }
                    }
                }
                IconButton({ retry++ }) { KemoIcon(KemoGlyph.Refresh, stringResource(R.string.refresh)) }
            }
            filters.forEach { (k, v) ->
                InputChip(true, { filters = filters - k; page = 1 }, { Text(groups[dimensions.indexOf(k)] + " · " + v + " ×", maxLines = 1) })
            }
            if (root != null && rows.isEmpty()) Text(stringResource(R.string.m_empty))
        }
        items(rows) { row ->
            val id = row.text("id")
            Column(Modifier.fillMaxWidth().clickable(enabled = id.isNotBlank() && group != dimensions.lastIndex) {
                filters = filters + (dimensions[group] to id)
                group = dimensions.lastIndex
                page = 1
            }.heightIn(min = 48.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.text("title", "name", "label", "id").ifBlank { "—" }, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(row.text("total_tokens").ifBlank { "—" })
                }
                LinearProgressIndicator(progress = { ((row.number("total_tokens") ?: 0.0) / max).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        item { Text(stringResource(R.string.m_usage_scope), style = MaterialTheme.typography.bodySmall) }
        item { PageButtons(if (page > 1) ({ page-- }) else null, if (root?.boolean("more") == true) ({ page++ }) else null) }
    }
}

@Composable
internal fun MobileMemory() {
    var query by rememberSaveable { mutableStateOf("") }
    var search by remember { mutableStateOf(query.trim()) }
    var retry by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<JsonRecord?>(null) }
    LaunchedEffect(query) {
        if (query.isNotBlank()) delay(350)
        search = query.trim()
    }
    val result = panelRead(search, retry) { memory(search) }
    val entries = result.data?.children("items").orEmpty()
    val tiers = androidx.compose.ui.res.stringArrayResource(R.array.m_tiers)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(query, { query = it.take(4000) }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, label = { Text(stringResource(R.string.m_search)) }, shape = RoundedCornerShape(16.dp))
            Text(stringResource(R.string.m_scope), Modifier.padding(top = 14.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PanelNotice(result) { retry++ }
            if (result.data != null && entries.isEmpty()) Text(stringResource(R.string.m_empty))
        }
        items(entries) { entry ->
            val tier = listOf("seven_days", "one_month", "half_year", "permanent").indexOf(entry.text("tier"))
            Paper {
                MobileLink(KemoGlyph.Knowledge, entry.text("filename"), tiers.getOrNull(tier).orEmpty()) { detail = entry }
                Text(entry.text("preview"), Modifier.fillMaxWidth().clickable { detail = entry }.padding(bottom = 10.dp),
                    maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    detail?.let { entry ->
        DetailBottomSheet(entry.text("filename"), { detail = null }) {
            val item = panelRead(entry, retry) { memoryItem(entry.text("tier"), entry.text("filename")) }
            PanelNotice(item) { retry++ }
            item.data?.let { data ->
                androidx.compose.foundation.text.selection.SelectionContainer { Text(data.text("content")) }
                val ref = data.text("memory_ref")
                if (ref.isNotBlank()) MemorySources(ref)
            }
        }
    }
}

@Composable
private fun MemorySources(ref: String) {
    var shown by remember(ref) { mutableStateOf(false) }
    var archive by remember(ref) { mutableStateOf<String?>(null) }
    var offsets by remember(ref, archive) { mutableStateOf(listOf(0)) }
    var retry by remember { mutableIntStateOf(0) }
    TextButton({ if (archive != null) archive = null else shown = !shown }) {
        Text(stringResource(if (archive == null) R.string.m_sources else R.string.m_archives))
    }
    if (!shown) return
    val result = panelRead(ref, archive, offsets, retry) { sources(ref, archive, offsets.last()) }
    PanelNotice(result) { retry++ }
    val root = result.data ?: return
    val groups = root.children("archives")
    if (groups.isEmpty()) Text(stringResource(R.string.m_empty))
    groups.forEach { group ->
        val id = group.text("archive_id")
        if (archive == null) {
            MobileLink(KemoGlyph.History, group.text("title", "archive_id"), group.text("source")) { archive = id }
        } else {
            group.children("cards").forEach { record ->
                Text(listOf(record.text("role", "raw_kind", "kind"), record.text("created_at"), record.text("card_id"))
                    .filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val next = (if (archive == null) root else groups.firstOrNull())?.number(
        if (archive == null) "next_offset" else "next_card_offset")?.toInt()
    PageButtons(if (offsets.size > 1) ({ offsets = offsets.dropLast(1) }) else null,
        if (next != null && next > offsets.last()) ({ offsets = offsets + next }) else null)
}
