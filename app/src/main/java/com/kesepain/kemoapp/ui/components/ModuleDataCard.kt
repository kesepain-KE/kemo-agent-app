package com.kesepain.kemoapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.screens.modules.ModuleReference
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ModuleDataCard(
    module: ModuleReference,
    modifier: Modifier = Modifier,
    onOpenDetails: (() -> Unit)? = null,
    inPane: Boolean = false,
) {
    var showDetails by remember(module.key) { mutableStateOf(false) }
    val date = remember(module.updatedAt) { formatUpdatedAt(module.updatedAt) }
    val injectionStatus = stringResource(if (module.injected) R.string.module_injected else R.string.module_not_injected)
    val colors = MaterialTheme.colorScheme
    val details: @Composable ColumnScope.() -> Unit = {
        Text(injectionStatus, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        if (module.description.isNotBlank()) Text(module.description, style = MaterialTheme.typography.bodyMedium)
        if (date.isNotBlank()) Text("${stringResource(R.string.module_updated_at)} · $date", style = MaterialTheme.typography.bodySmall)
        if (module.health.isNotBlank()) Text(stringResource(R.string.sense_health, module.health), style = MaterialTheme.typography.bodySmall)
        if (module.registered != null && module.injectedItems != null) {
            Text(stringResource(R.string.sense_items, module.registered, module.injectedItems), style = MaterialTheme.typography.bodySmall)
        }
        module.interval?.let { Text(stringResource(R.string.sense_update_interval, it), style = MaterialTheme.typography.bodySmall) }
        if (module.injected) SelectionContainer {
            SafeMarkdown(module.markdown, streaming = false, compact = true, modifier = Modifier.fillMaxWidth(), loadRemoteImages = false)
        } else {
            Text(stringResource(R.string.module_no_injected_content), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (inPane) {
        TabletDetailContent(details)
        return
    }
    val mobile = com.kesepain.kemoapp.ui.theme.LocalKemoDesign.current && !com.kesepain.kemoapp.ui.theme.LocalTabletDesign.current
    Card(
        onClick = onOpenDetails ?: { showDetails = true },
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp, max = 144.dp),
        shape = MaterialTheme.shapes.large,
        border = if (mobile) androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant) else null,
        colors = CardDefaults.cardColors(containerColor = if (mobile) colors.surfaceContainer else colors.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(module.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (module.injected) colors.primaryContainer else colors.surfaceContainerHighest,
                    contentColor = if (module.injected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                ) {
                    Text(injectionStatus, Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            if (module.description.isNotBlank()) {
                Text(module.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (date.isNotBlank()) {
                Text("${stringResource(R.string.module_updated_at)} · $date", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (showDetails) DetailBottomSheet(module.name, onDismissRequest = { showDetails = false }, content = details)
}

private fun formatUpdatedAt(value: String): String {
    val seconds = value.toDoubleOrNull() ?: return value
    if (!seconds.isFinite() || seconds <= 0) return ""
    return runCatching {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli((seconds * 1000).toLong()))
    }.getOrDefault(value)
}
