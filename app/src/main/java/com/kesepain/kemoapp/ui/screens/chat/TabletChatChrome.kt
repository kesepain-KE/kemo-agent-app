package com.kesepain.kemoapp.ui.screens.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

internal data class TabletChatControls(
    val sessionTitle: String,
    val onToggleWorkbench: () -> Unit,
    val onUndoRound: () -> Unit,
    val draft: MutableState<TextFieldValue>,
)

@Composable
internal fun TabletChatHeader(sessionTitle: String) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            sessionTitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TabletModelMenu(
    controls: ChatControls,
    effort: String,
    efforts: List<String>,
    effortEnabled: Boolean,
    modelEnabled: Boolean,
    onEffort: (String) -> Unit,
    modelsOpen: Boolean,
    onOpenModels: () -> Unit,
    onCloseModels: () -> Unit,
) {
    Box(Modifier.widthIn(max = 188.dp)) {
        ChatModelPill(controls.model, effort, onOpenModels)
        if (modelsOpen) {
            Popup(
                popupPositionProvider = ModelPopoverPosition,
                onDismissRequest = onCloseModels,
                properties = PopupProperties(focusable = true),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f),
                    shadowElevation = 8.dp,
                ) {
                    ChatModelPicker(
                        controls, effort, efforts, effortEnabled, onEffort, modelEnabled,
                        Modifier.width(285.dp).heightIn(max = 400.dp).padding(12.dp),
                        fillList = false,
                    )
                }
            }
        }
    }
}

internal object ModelPopoverPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - popupContentSize.width
        else anchorBounds.left
        val above = anchorBounds.top - popupContentSize.height
        val y = if (above < 0 && windowSize.height - anchorBounds.bottom >= popupContentSize.height) anchorBounds.bottom
        else above
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
    }
}
