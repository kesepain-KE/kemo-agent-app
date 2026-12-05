package com.kesepain.kemoapp.ui.screens.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon

internal data class ChatControls(
    val model: String,
    val models: List<String>,
    val activeRunId: String,
    val modelsLoading: Boolean,
    val available: Boolean,
    val busy: Boolean,
    val onOpenDrawer: () -> Unit,
    val onOpenReference: () -> Unit,
    val onLoadModels: () -> Unit,
    val onSelectModel: (String) -> Unit,
)

@Composable
internal fun PhoneChatHeader(
    controls: ChatControls,
    effort: String,
    streaming: Boolean,
    onModels: () -> Unit,
    onNew: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val canNew = controls.available && !controls.busy && !streaming
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = controls.onOpenDrawer) {
            KemoIcon(KemoGlyph.Sidebar, stringResource(R.string.phone_open_drawer))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ChatModelPill(controls.model, effort, onModels)
        }
        IconButton(onClick = onNew, enabled = canNew) {
            KemoIcon(KemoGlyph.NewChat, stringResource(R.string.phone_new_chat), enabled = canNew)
        }
    }
    if (streaming) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            shape = MaterialTheme.shapes.small,
            color = colors.surfaceContainerLow,
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(7.dp).background(colors.primary, CircleShape))
                Text(stringResource(R.string.phone_run_snapshot), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(controls.activeRunId.takeLast(8), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ChatModelPill(model: String, effort: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = CircleShape, color = colors.surfaceContainer) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            KemoIcon(KemoGlyph.Model, null, Modifier.size(18.dp))
            Text(
                model.ifBlank { stringResource(R.string.model) },
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (effort.isNotBlank()) {
                Text("·", color = colors.onSurfaceVariant)
                Text(
                    effort,
                    modifier = Modifier.widthIn(max = 64.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            KemoIcon(KemoGlyph.Expand, stringResource(R.string.phone_model_and_reasoning), Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun PhoneBrandMark(size: Dp, square: Boolean = false, expanded: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).background(
            if (expanded) colors.surfaceContainerLow else colors.surfaceContainerHigh,
            if (square && !expanded) MaterialTheme.shapes.small else CircleShape,
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (expanded) KemoIcon(KemoGlyph.Collapse, null, Modifier.size(20.dp))
        else Image(
            painterResource(R.drawable.kemo_brand_internal),
            contentDescription = null,
            modifier = Modifier.size(size - 4.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
internal fun PhoneChatGreeting() {
    Column(
        Modifier.fillMaxWidth().padding(top = 56.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(painterResource(R.drawable.kemo_brand_internal), null, Modifier.size(90.dp))
        Text(
            stringResource(R.string.chat_greeting),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneModelSheet(
    controls: ChatControls,
    effort: String,
    efforts: List<String>,
    effortEnabled: Boolean,
    onEffort: (String) -> Unit,
    onDismiss: () -> Unit,
    modelEnabled: Boolean,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        ChatModelPicker(
            controls, effort, efforts, effortEnabled, onEffort, modelEnabled,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(.78f).padding(horizontal = 16.dp),
        )
    }
}

@Composable
internal fun ChatModelPicker(
    controls: ChatControls,
    effort: String,
    efforts: List<String>,
    effortEnabled: Boolean,
    onEffort: (String) -> Unit,
    modelEnabled: Boolean,
    modifier: Modifier,
    fillList: Boolean = true,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val models = remember(controls.models, query) {
        controls.models.filter { it.contains(query.trim(), ignoreCase = true) }
    }
    val listState = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.phone_model_and_reasoning), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.reasoning_effort), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (efforts.isEmpty()) {
                Text(stringResource(R.string.reasoning_effort_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    efforts.forEach { option ->
                        FilterChip(
                            selected = option == effort,
                            enabled = effortEnabled,
                            onClick = { if (option != effort) onEffort(option) },
                            label = { Text(option) },
                        )
                    }
                }
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.phone_model_search)) },
                leadingIcon = { KemoIcon(KemoGlyph.Search, null) },
                shape = MaterialTheme.shapes.large,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = fillList).drawWithContent {
                    drawContent()
                    if (!listState.canScrollForward && !listState.canScrollBackward) return@drawWithContent
                    val layout = listState.layoutInfo
                    val count = layout.totalItemsCount
                    val visible = layout.visibleItemsInfo.size
                    if (visible == 0 || count <= 1) return@drawWithContent
                    val width = 3.dp.toPx()
                    val thumb = (size.height * visible / count).coerceIn(32.dp.toPx().coerceAtMost(size.height), size.height)
                    val index = listState.firstVisibleItemIndex.toFloat() / (count - visible).coerceAtLeast(1)
                    val top = if (listState.canScrollForward) index.coerceIn(0f, 1f) * (size.height - thumb) else size.height - thumb
                    drawRoundRect(colors.surfaceContainerHigh, Offset(size.width - width, 0f), Size(width, size.height), CornerRadius(width))
                    drawRoundRect(colors.primary, Offset(size.width - width, top), Size(width, thumb), CornerRadius(width))
                },
                state = listState,
                contentPadding = PaddingValues(end = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (controls.modelsLoading) item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
                }
                if (models.isEmpty() && !controls.modelsLoading) item {
                    Text(
                        stringResource(when {
                            !fillList && !controls.available -> R.string.disconnected
                            query.isBlank() -> R.string.no_models
                            else -> R.string.phone_no_matching_models
                        }),
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(models, key = { it }) { model ->
                    val selected = model == controls.model
                    Surface(
                        onClick = { if (!selected) controls.onSelectModel(model) },
                        enabled = modelEnabled,
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected, onClick = null, enabled = modelEnabled)
                            Text(model, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
}
