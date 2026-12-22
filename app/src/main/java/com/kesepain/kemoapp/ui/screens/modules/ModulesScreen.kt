package com.kesepain.kemoapp.ui.screens.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.IllustratedEmptyState
import com.kesepain.kemoapp.ui.components.ModuleDataCard
import com.kesepain.kemoapp.ui.components.RefreshButton
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.TabletDetail
import kotlinx.serialization.json.JsonElement

@Composable
internal fun ModulesScreen(
    expands: JsonElement?,
    senses: JsonElement?,
    expandsIssue: Int?,
    sensesIssue: Int?,
    loading: Boolean,
    onRefresh: () -> Unit,
    available: Boolean,
    detail: TabletDetail? = null,
    onDetail: ((TabletDetail) -> Unit)? = null,
    headerInToolbar: Boolean = false,
) {
    val expandItems = remember(expands) { expansionReferences(expands) }
    val senseItems = remember(senses) { perceptionReferences(senses) }
    LaunchedEffect(available) { if (available) onRefresh() }
    val listState = rememberLazyListState()
    if (detail != null) {
        val module = expandItems.firstOrNull { "expand:${it.key}" == detail.key }
            ?: senseItems.firstOrNull { "sense:${it.key}" == detail.key }
        if (module != null) ModuleDataCard(module, inPane = true)
        else IllustratedEmptyState(stringResource(R.string.reference_read_failed))
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!headerInToolbar) item {
            SectionHeader(stringResource(R.string.modules_title), glyph = KemoGlyph.Modules) {
                if (available) RefreshButton(onClick = onRefresh, loading = loading)
            }
        }
        moduleSection("expand", R.string.expands, expandItems, expands != null, expandsIssue, R.string.no_modules, onDetail)
        moduleSection("sense", R.string.senses, senseItems, senses != null, sensesIssue, R.string.no_senses, onDetail)
    }
}

private fun LazyListScope.moduleSection(
    key: String,
    title: Int,
    modules: List<ModuleReference>,
    loaded: Boolean,
    issue: Int?,
    empty: Int,
    onDetail: ((TabletDetail) -> Unit)?,
) {
    item(key = "$key-header") { SectionHeader(stringResource(title), modules.size.takeIf { loaded }) }
    if (issue != null || modules.isEmpty()) item(key = "$key-message") {
        Text(
            stringResource(issue ?: if (loaded) empty else R.string.reference_waiting),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    items(modules, key = { "$key:${it.key}" }) { module ->
        ModuleDataCard(
            module, modifier = Modifier.widthIn(max = 600.dp),
            onOpenDetails = onDetail?.let { show -> { show(TabletDetail("$key:${module.key}", module.name)) } },
        )
    }
}
