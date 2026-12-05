package com.kesepain.kemoapp.ui.screens.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.local.LocalHistoryMark
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import com.kesepain.kemoapp.ui.components.IllustratedEmptyState
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.theme.LocalKemoDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class PhoneDrawerLinks(
    val accountName: String,
    val username: String,
    val identity: String,
    val onNewChat: () -> Unit,
    val onWorkbench: () -> Unit,
    val shortcuts: List<PhoneDrawerShortcut>,
    val onAccount: () -> Unit,
    val onTheme: (String) -> Unit,
)

internal data class PhoneDrawerShortcut(val title: Int, val glyph: KemoGlyph, val onOpen: () -> Unit)

internal data class HistoryUi(
    val conversations: JsonElement?,
    val query: String,
    val issue: Int?,
    val loading: Boolean,
    val marks: Map<String, LocalHistoryMark>,
    val accountKey: String,
    val available: Boolean,
    val allowChanges: Boolean,
)

internal data class HistoryActions(
    val load: (String, Boolean) -> Unit,
    val select: (String) -> Unit,
    val delete: (String) -> Unit,
    val deleteAll: () -> Unit,
    val rename: (String, String) -> Unit,
    val mark: (String, LocalHistoryMark, Boolean) -> Unit,
)

internal fun historyItems(
    conversations: JsonElement?, marks: Map<String, LocalHistoryMark>, query: String, favorites: Boolean,
): List<JsonRecord> {
    val records = conversations.records("sessions").filter {
        val id = it.text("session_id")
        id.isNotBlank() && !id.startsWith("kb_")
    }.associateBy { it.text("session_id") }.toMutableMap()
    for ((id, mark) in marks) {
        if (id !in records && !id.startsWith("kb_") && (query.isBlank() || mark.title.contains(query, ignoreCase = true))) {
            records[id] = JsonRecord(buildJsonObject {
                put("session_id", id)
                put("title", mark.title)
                put("updated_at", mark.updatedAt)
                put("integration_count", mark.rounds)
            })
        }
    }
    return records.entries.asSequence()
        .filter { (id, _) -> !favorites || marks[id]?.favorite == true }
        .sortedWith(compareByDescending<Map.Entry<String, JsonRecord>> { marks[it.key]?.pinned == true }
            .thenByDescending { dateInstant(it.value.text("updated_at")) })
        .map { it.value }
        .toList()
}

@Composable
internal fun HistoryDrawer(
    drawer: DrawerState,
    historyUi: HistoryUi,
    actions: HistoryActions,
    gesturesEnabled: Boolean = true,
    phone: PhoneDrawerLinks? = null,
    tabletWidth: Dp? = null,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val accountKey = historyUi.accountKey
    val allowChanges = historyUi.allowChanges
    var query by rememberSaveable(accountKey) { mutableStateOf("") }
    var favorites by rememberSaveable(accountKey) { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var selected by remember(accountKey) { mutableStateOf<JsonRecord?>(null) }
    var deleted by remember(accountKey) { mutableStateOf<JsonRecord?>(null) }
    var renamed by remember(accountKey) { mutableStateOf<JsonRecord?>(null) }
    var title by remember(accountKey) { mutableStateOf("") }
    var deleteAll by remember(accountKey) { mutableStateOf(false) }
    val normalizedQuery = query.trim()
    val conversations = historyUi.conversations.takeIf { historyUi.query == normalizedQuery }
    val page = (conversations as? JsonObject)?.let(::JsonRecord)
    val more = page?.boolean("has_more") == true
    val visible = remember(conversations, normalizedQuery, favorites, historyUi.marks) {
        historyItems(conversations, historyUi.marks, normalizedQuery, favorites)
    }
    val hasHistory = visible.isNotEmpty() || more
    val showRename: (JsonRecord) -> Unit = { item ->
        title = item.text("title")
        renamed = item
    }
    val close: () -> Unit = {
        if (searchFocused) focus.clearFocus(force = true)
        scope.launch { drawer.close() }
    }
    LaunchedEffect(drawer.isOpen, accountKey, normalizedQuery, historyUi.available) {
        if (drawer.isOpen && historyUi.available) {
            if (normalizedQuery.isNotBlank()) delay(250)
            actions.load(normalizedQuery, false)
        } else if (searchFocused) focus.clearFocus(force = true)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = tabletWidth?.coerceAtMost(maxWidth * .88f) ?: if (phone != null) maxWidth * .83f else 360.dp
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = gesturesEnabled || drawer.isOpen,
            drawerContent = {
                if (drawer.isOpen) BackHandler(onBack = close)
                ModalDrawerSheet(
                    modifier = Modifier.width(width),
                    drawerShape = RectangleShape,
                    drawerContainerColor = if (phone != null) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                ) {
                    Column(
                        Modifier.fillMaxSize().statusBarsPadding()
                            .then(if (phone != null || tabletWidth != null) Modifier.navigationBarsPadding().imePadding() else Modifier),
                    ) {
                        if (phone == null) HistoryHeading(false, allowChanges, hasHistory, favorites, { favorites = !favorites }, close, compact = tabletWidth != null) { deleteAll = true }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = if (phone != null) PaddingValues(vertical = 4.dp) else PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(if (phone != null) 4.dp else 10.dp),
                        ) {
                            if (phone != null) {
                                item(key = "drawer-header") {
                                    PhoneDrawerHeader(
                                        phone, query, { query = it }, { searchFocused = it }, allowChanges,
                                        onNew = { close(); phone.onNewChat() },
                                        onWorkbench = { close(); phone.onWorkbench() },
                                        onShortcut = { shortcut -> close(); shortcut.onOpen() },
                                    )
                                }
                                item(key = "history-heading") {
                                    HistoryHeading(true, allowChanges, hasHistory, favorites, { favorites = !favorites }, close) { deleteAll = true }
                                }
                            } else if (tabletWidth != null) {
                                item(key = "drawer-search") {
                                    HistorySearchField(query, { query = it }, { searchFocused = it })
                                }
                            }
                            if (historyUi.issue != null) item {
                                Text(stringResource(historyUi.issue), Modifier.padding(horizontal = 16.dp))
                                TextButton(onClick = { actions.load(normalizedQuery, false) }, enabled = historyUi.available) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                            if (visible.isEmpty() && historyUi.issue == null) item {
                                val message = stringResource(when {
                                    tabletWidth != null && !historyUi.available -> R.string.disconnected
                                    historyUi.loading || historyUi.available && historyUi.query != normalizedQuery -> R.string.phone_history_waiting
                                    favorites -> R.string.no_favorite_history
                                    query.isBlank() -> R.string.no_history
                                    else -> R.string.phone_no_matching_history
                                })
                                if (phone == null && tabletWidth == null) IllustratedEmptyState(message)
                                else Text(
                                    message,
                                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(visible, key = { "history:${it.text("session_id")}" }) { item ->
                                val id = item.text("session_id")
                                val mark = historyUi.marks[id]
                                val snapshot = LocalHistoryMark(item.text("title"), item.text("updated_at"), historyRounds(item))
                                HistoryConversationCard(
                                    item,
                                    phone = phone != null || tabletWidth != null,
                                    enabled = allowChanges,
                                    mark = mark,
                                    canMark = accountKey.isNotBlank(),
                                    onMark = { pin -> actions.mark(id, snapshot, pin) },
                                    onRename = { showRename(item) },
                                    onDelete = { deleted = item },
                                    onClick = { selected = item },
                                    modifier = if (phone != null) Modifier.padding(horizontal = 12.dp) else Modifier,
                                )
                            }
                            if (more) item {
                                LoadingOutlinedButton(
                                    onClick = { actions.load(normalizedQuery, true) },
                                    enabled = historyUi.available, loading = historyUi.loading,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                ) { Text(stringResource(R.string.history_load_more)) }
                            }
                        }
                        if (phone != null) PhoneDrawerAccount(phone, onAccount = { close(); phone.onAccount() })
                    }
                }
            },
            content = content,
        )
    }

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(stringResource(R.string.switch_history_title)) },
            text = { Text(stringResource(R.string.switch_history_message, historyTitle(item))) },
            confirmButton = {
                TextButton(enabled = allowChanges, onClick = {
                    selected = null
                    close()
                    actions.select(item.text("session_id"))
                }) { Text(stringResource(R.string.confirm_switch)) }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deleted?.let { item ->
        AlertDialog(
            onDismissRequest = { deleted = null },
            title = { Text(stringResource(R.string.delete_history_title)) },
            text = { Text(stringResource(R.string.delete_history_message, historyTitle(item))) },
            confirmButton = {
                TextButton(enabled = allowChanges, onClick = {
                    deleted = null
                    actions.delete(item.text("session_id"))
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleted = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    renamed?.let { item ->
        AlertDialog(
            onDismissRequest = { renamed = null },
            title = { Text(stringResource(R.string.history_rename)) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.codePointCount(0, it.length) <= 80) title = it },
                    label = { Text(stringResource(R.string.history_title)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = allowChanges && title.isNotBlank() && title.trim() != item.text("title"),
                    onClick = { renamed = null; actions.rename(item.text("session_id"), title.trim()) },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renamed = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (deleteAll) {
        AlertDialog(
            onDismissRequest = { deleteAll = false },
            title = { Text(stringResource(R.string.delete_all_history_title)) },
            text = { Text(stringResource(R.string.delete_all_history_message)) },
            confirmButton = {
                TextButton(enabled = allowChanges, onClick = { deleteAll = false; actions.deleteAll() }) {
                    Text(stringResource(R.string.delete_all))
                }
            },
            dismissButton = { TextButton(onClick = { deleteAll = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun HistoryHeading(
    phone: Boolean,
    allowChanges: Boolean,
    hasHistory: Boolean,
    favorites: Boolean,
    toggleFavorites: () -> Unit,
    close: () -> Unit,
    compact: Boolean = phone,
    onDeleteAll: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.history),
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = toggleFavorites) {
            KemoIcon(
                if (favorites) KemoGlyph.Favorited else KemoGlyph.Favorite,
                stringResource(if (favorites) R.string.history_show_all else R.string.history_show_favorites),
            )
        }
        if (!phone) IconButton(onClick = close) { KemoIcon(KemoGlyph.Close, stringResource(R.string.close)) }
        if (hasHistory || !phone) {
            val canDeleteAll = allowChanges && hasHistory
            IconButton(onClick = onDeleteAll, enabled = canDeleteAll) {
                KemoIcon(KemoGlyph.Delete, stringResource(R.string.delete_all_history), enabled = canDeleteAll)
            }
        }
    }
}

@Composable
private fun PhoneDrawerHeader(
    phone: PhoneDrawerLinks,
    query: String,
    onQuery: (String) -> Unit,
    onSearchFocus: (Boolean) -> Unit,
    allowChanges: Boolean,
    onNew: () -> Unit,
    onWorkbench: () -> Unit,
    onShortcut: (PhoneDrawerShortcut) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PhoneBrandMark(34.dp, square = true)
            Column(Modifier.weight(1f)) {
                Text("kemo-agent", style = MaterialTheme.typography.titleMedium)
                Text(phone.identity, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onNew, enabled = allowChanges) {
                KemoIcon(KemoGlyph.NewChat, stringResource(R.string.phone_new_chat), enabled = allowChanges)
            }
        }
        HistorySearchField(query, onQuery, onSearchFocus)
        Surface(
            onClick = onWorkbench,
            shape = MaterialTheme.shapes.large,
            color = scheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(36.dp).background(scheme.primaryContainer, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                    KemoIcon(KemoGlyph.Workbench, null, Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.phone_personal_workbench), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.phone_workbench_summary), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            phone.shortcuts.forEach { item ->
                Surface(
                    onClick = { onShortcut(item) },
                    modifier = Modifier.fillMaxWidth(),
                    color = scheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KemoIcon(item.glyph, null, Modifier.size(20.dp))
                        Text(stringResource(item.title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySearchField(query: String, onQuery: (String) -> Unit, onSearchFocus: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val hint = stringResource(R.string.phone_search_history)
    BasicTextField(
        query,
        onQuery,
        modifier = Modifier.fillMaxWidth()
            .onFocusChanged { onSearchFocus(it.hasFocus) }
            .semantics { contentDescription = hint },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
        singleLine = true,
        cursorBrush = SolidColor(scheme.primary),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(scheme.surfaceContainer, MaterialTheme.shapes.medium).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KemoIcon(KemoGlyph.Search, null, Modifier.size(18.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    input()
                }
            }
        },
    )
}

@Composable
private fun PhoneDrawerAccount(phone: PhoneDrawerLinks, onAccount: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalKemoDarkTheme.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(onClick = onAccount, color = scheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.weight(1f)) {
            Row(
                Modifier.heightIn(min = 52.dp).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(34.dp).background(scheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    if (phone.accountName.isNotBlank()) {
                        Text(phone.accountName.take(1).uppercase(), color = scheme.onPrimaryContainer, style = MaterialTheme.typography.titleSmall)
                    } else KemoIcon(KemoGlyph.Account, null, Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(phone.accountName.ifBlank { stringResource(R.string.phone_account_management) }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    if (phone.username.isNotBlank() && phone.username != phone.accountName) {
                        Text(phone.username, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        IconButton(onClick = { phone.onTheme(if (dark) "light" else "dark") }) {
            KemoIcon(
                KemoGlyph.Theme,
                stringResource(if (dark) R.string.phone_light_theme else R.string.phone_dark_theme),
            )
        }
    }
}

@Composable
internal fun historyTitle(item: JsonRecord): String =
    item.text("title", "name", "summary_title").ifBlank { stringResource(R.string.untitled_conversation) }

@Composable
private fun HistoryConversationCard(
    item: JsonRecord, phone: Boolean, enabled: Boolean, mark: LocalHistoryMark?, canMark: Boolean,
    onMark: (Boolean) -> Unit, onRename: () -> Unit, onDelete: () -> Unit, onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val summary = item.text("summary", "preview", "last_message", "description")
    val savedAt = remember(item) { formatHistoryDate(item.text("updated_at", "saved_at", "closed_at", "created_at")) }
    val rounds = historyRounds(item)
    val favorite = mark?.favorite == true
    val pinned = mark?.pinned == true
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (phone) scheme.surfaceContainer else scheme.surfaceContainerHigh),
        border = if (phone) null else BorderStroke(1.dp, scheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (phone) KemoIcon(KemoGlyph.History, null, Modifier.size(17.dp))
                Text(
                    historyTitle(item),
                    style = if (phone) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    maxLines = if (phone) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (favorite) KemoIcon(KemoGlyph.Favorited, stringResource(R.string.history_favorite), Modifier.size(16.dp))
                Box {
                    IconButton(onClick = { menu = true }, enabled = enabled || canMark) {
                        KemoIcon(KemoGlyph.More, stringResource(R.string.history_actions), enabled = enabled || canMark)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_rename)) },
                            leadingIcon = { KemoIcon(KemoGlyph.Rename, null, enabled = enabled) },
                            enabled = enabled, onClick = { menu = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (favorite) R.string.history_unfavorite else R.string.history_favorite)) },
                            leadingIcon = { KemoIcon(if (favorite) KemoGlyph.Favorited else KemoGlyph.Favorite, null, enabled = canMark) },
                            enabled = canMark, onClick = { menu = false; onMark(false) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (pinned) R.string.history_unpin else R.string.history_pin)) },
                            leadingIcon = { KemoIcon(if (pinned) KemoGlyph.Unpin else KemoGlyph.Pin, null, enabled = canMark) },
                            enabled = canMark, onClick = { menu = false; onMark(true) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_history)) },
                            leadingIcon = { KemoIcon(KemoGlyph.Delete, null, enabled = enabled) },
                            enabled = enabled, onClick = { menu = false; onDelete() },
                        )
                    }
                }
            }
            if (summary.isNotBlank() || !phone) {
                Text(summary.ifBlank { stringResource(R.string.no_summary) }, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = if (phone) 1 else 4, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    listOfNotNull(
                        stringResource(R.string.history_rounds, rounds),
                        if (pinned) stringResource(R.string.history_pinned) else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                )
                if (savedAt.isNotBlank()) {
                    Text(savedAt, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun historyRounds(item: JsonRecord): Long = item.number("integration_count", "rounds")?.toLong() ?: 0

private fun dateInstant(value: String): Instant? =
    value.toDoubleOrNull()?.let { number ->
        if (number > 10_000_000_000.0) Instant.ofEpochMilli(number.toLong()) else Instant.ofEpochSecond(number.toLong())
    } ?: runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()

private fun formatHistoryDate(value: String): String =
    dateInstant(value)?.let { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault()).format(it) }
        ?: value.take(19).replace('T', ' ')
