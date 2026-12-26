package com.kesepain.kemoapp.ui.screens.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.kesepain.kemoapp.ui.theme.KemoMotion
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import com.kesepain.kemoapp.ui.navigation.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.FileArea
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.screens.files.FileActions
import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatAttachmentUi
import com.kesepain.kemoapp.data.stream.ChatMediaUi
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.ChatContextUpdate
import com.kesepain.kemoapp.data.stream.GuidanceStatus
import com.kesepain.kemoapp.data.stream.ToolCallUi
import com.kesepain.kemoapp.data.stream.ToolStatus
import com.kesepain.kemoapp.ui.components.DetailBottomSheet
import com.kesepain.kemoapp.ui.components.BackgroundPerformanceController
import com.kesepain.kemoapp.ui.components.IllustratedEmptyState
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.SafeMarkdown
import com.kesepain.kemoapp.ui.components.ChatMediaCard
import com.kesepain.kemoapp.ui.components.fileGlyph
import com.kesepain.kemoapp.ui.components.warmMarkdownState
import com.kesepain.kemoapp.ui.screens.files.FilePreviewDialog
import com.kesepain.kemoapp.ui.theme.LocalKemoDesign
import com.kesepain.kemoapp.ui.theme.LocalTabletDesign
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatScreen(
    entries: List<ChatEntry>,
    historyUi: HistoryUi,
    historyActions: HistoryActions,
    status: JsonElement?,
    streaming: Boolean,
    chatClosed: Boolean,
    reasoningEffort: String,
    reasoningEffortOptions: List<String>,
    reasoningEffortAvailable: Boolean,
    reasoningEffortBusy: Boolean,
    onReasoningEffortChange: (String) -> Unit,
    conversationReopening: Boolean,
    sendAvailable: Boolean,
    onSend: suspend (String, String) -> Boolean,
    onNewConversation: () -> Unit,
    onClearConversation: () -> Unit,
    onRetryLastResponse: (String) -> Unit,
    retryDraft: ChatEntry?,
    onTakeRetryDraft: (ChatEntry, Boolean) -> Boolean,
    onCompressConversation: () -> Unit,
    onSaveAndNewConversation: () -> Unit,
    onCopied: () -> Unit,
    pendingAttachments: List<ChatAttachmentUi>,
    attachmentUploading: Boolean,
    guidanceSubmitting: Boolean,
    chatStopping: Boolean,
    onAddAttachment: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onStop: () -> Unit,
    onLoadMedia: (String, String) -> Unit,
    onLoadAttachment: (String) -> Unit,
    fileActions: FileActions,
    modifier: Modifier = Modifier,
    initialStatusPending: Boolean = false,
    earlierBusy: Boolean = false,
    onEarlier: (Long) -> Unit = {},
    onUsage: () -> Unit = {},
    controls: ChatControls? = null,
    tablet: TabletChatControls? = null,
    sessionId: String = "",
    contextUpdate: ChatContextUpdate? = null,
) {
    var input by (tablet?.draft ?: rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) })
    var submitting by remember(sessionId) { mutableStateOf(false) }
    var filePreview by remember(sessionId) { mutableStateOf<RemoteFile?>(null) }
    val onPreviewAttachment: (String, String, String) -> Unit = { area, path, name ->
        filePreview = RemoteFile(if (area == "upload") FileArea.Upload else FileArea.Generated, path, name)
    }
    val onDownloadAttachment: (String) -> Unit = { fileActions.download(RemoteFile(FileArea.Upload, it)) }
    val onDownloadMedia: (String) -> Unit = { fileActions.download(RemoteFile(FileArea.Generated, it)) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    val density = LocalDensity.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val bottomThresholdPx = with(density) { 48.dp.roundToPx() }
    val imeBottom = WindowInsets.ime.getBottom(density)
    val navigationBottom = if (controls != null) WindowInsets.navigationBarsIgnoringVisibility.getBottom(density) else 0
    var chatBottomInWindow by remember { mutableIntStateOf(0) }
    val composerOffsetY = if (imeBottom > 0 && chatBottomInWindow > 0) {
        minOf(0, view.height - imeBottom - chatBottomInWindow + navigationBottom)
    } else 0
    var autoFollow by rememberSaveable { mutableStateOf(true) }
    var composerHeightPx by remember { mutableIntStateOf(0) }
    val jumpButtonGapPx = with(density) { 10.dp.roundToPx() }
    val showJumpToBottom by remember {
        derivedStateOf { !autoFollow && listState.canScrollForward }
    }
    val activeRunId = controls?.activeRunId.orEmpty()
    val modernLayout = controls != null
    val phoneLayout = modernLayout && tablet == null
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val questions = if (phoneLayout && (entries.isNotEmpty() || streaming)) rememberDecisions(sessionId, streaming) else null
    var sessionInfo by remember(sessionId) { mutableStateOf<Boolean?>(null) }
    sessionInfo?.let { SessionInfo(sessionId, it) { sessionInfo = null } }
    val liveAssistantId = if (modernLayout) activeRunId.ifBlank {
        entries.lastOrNull { it.role == ChatRole.ASSISTANT }?.id.orEmpty()
    } else entries.lastOrNull()?.id.orEmpty()
    var expandedTurns by rememberSaveable(sessionId) { mutableStateOf<List<String>>(emptyList()) }
    var keepingProcessPosition by remember(sessionId) { mutableStateOf(false) }
    val processes = rememberProcesses(sessionId, entries, expandedTurns)
    val cursor = entries.firstOrNull()?.earlierCursor ?: 0L
    val headerCount = if (cursor > 0 || entries.isEmpty()) 1 else 0
    val renderItems = remember(entries, streaming, modernLayout, activeRunId, expandedTurns, processes.pages) {
        buildChatRenderItems(entries, streaming, modernLayout, activeRunId, expandedTurns.toSet(), processes.pages)
    }
    val assistantEntries = remember(entries) { entries.filter { it.role == ChatRole.ASSISTANT }.associateBy { it.id } }
    val previousRender = remember(sessionId) { ChatRenderAnchor() }
    SideEffect {
        if (modernLayout && !autoFollow && previousRender.items !== renderItems) {
            val firstIndex = listState.firstVisibleItemIndex
            val firstKey = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstIndex }?.key
            foldedReadingAnchor(previousRender.items, renderItems, firstKey)?.let { listState.requestScrollToItem(it + headerCount) }
        }
        previousRender.items = renderItems
    }
    var showModelSheet by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmUndo by remember(sessionId) { mutableStateOf(false) }
    var showContextDetails by rememberSaveable(sessionId) { mutableStateOf(false) }
    val statusRoot = status as? JsonObject
    var contextRetry by remember(sessionId) { mutableIntStateOf(0) }
    val contextRequest = if (initialStatusPending && phoneLayout && !streaming) {
        PanelRead()
    } else if (phoneLayout && sessionId.isNotBlank() && !streaming) {
        panelRead(sessionId, contextRetry) {
            try {
                sections("summary", sessionId)
            } catch (failure: java.io.IOException) {
                if (failure is com.kesepain.kemoapp.data.remote.BridgeBindingException ||
                    failure is com.kesepain.kemoapp.data.remote.BridgeHttpException && failure.status !in 500..599
                ) throw failure
                delay(1200)
                sections("summary", sessionId)
            }
        }
    } else null
    val scopedStatus = contextRequest?.data?.source
    val tokenSnapshot = remember(status, scopedStatus, sessionId, contextUpdate) {
        val current = contextTokenSnapshot(status, sessionId, contextUpdate)
        val latest = contextTokenSnapshot(scopedStatus, sessionId, contextUpdate)
        when {
            scopedStatus == null || scopedStatus["resolved_session_id"] != JsonPrimitive(sessionId) -> current
            scopedStatus["overview"] == null && (scopedStatus["runtime"] as? JsonObject)?.containsKey("included_sections") == true ->
                latest.copy(cacheHitRate = current.cacheHitRate)
            latest.available && !current.available -> latest
            else -> current
        }
    }
    val commandsAvailable = sendAvailable && !submitting &&
        !streaming && pendingAttachments.isEmpty() && !attachmentUploading
    val hasUserTurn = entries.any { it.role == ChatRole.USER }
    val canUndoConversation = retryDraft == null && tablet != null && sessionId.startsWith("app-") && commandsAvailable && !chatClosed &&
        entries.lastOrNull { it.role == ChatRole.USER }?.text?.isNotBlank() == true
    val canCommand: (ChatCommand) -> Boolean = { command ->
        when (command) {
            ChatCommand.Workbench -> tablet != null
            ChatCommand.Undo -> canUndoConversation
            ChatCommand.Clear -> commandsAvailable && entries.isNotEmpty()
            ChatCommand.Retry -> retryDraft == null && commandsAvailable && !chatClosed && hasUserTurn && entries.any { it.role == ChatRole.ASSISTANT }
            ChatCommand.Compress -> commandsAvailable && !chatClosed && hasUserTurn
            ChatCommand.New, ChatCommand.Save -> commandsAvailable
        }
    }
    val modelEffort = reasoningEffort.takeIf { controls?.model?.isNotBlank() == true }.orEmpty()
    val modelEfforts = reasoningEffortOptions.takeIf { controls?.model?.isNotBlank() == true }.orEmpty()
    val effortEnabled = controls?.let { it.available && !it.busy } == true && !streaming && reasoningEffortAvailable && !reasoningEffortBusy
    val modelEnabled = controls?.let { it.available && !it.busy && !it.modelsLoading } == true && !streaming
    val openModels: () -> Unit = {
        focusManager.clearFocus(force = true)
        showModelSheet = true
        if (controls?.available == true) controls.onLoadModels()
    }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            keepingProcessPosition = false
            snapshotFlow {
                listState.isNearContentEnd(bottomThresholdPx)
            }.distinctUntilChanged().collect { nearBottom -> autoFollow = nearBottom }
        }
    }
    LaunchedEffect(listState, bottomThresholdPx) {
        snapshotFlow {
            !keepingProcessPosition && listState.isNearContentEnd(bottomThresholdPx)
        }.distinctUntilChanged().collect { following -> if (following) autoFollow = true }
    }
    val endIndex = renderItems.size + headerCount + questions?.items.orEmpty().size
    LaunchedEffect(endIndex, autoFollow, isDragged) {
        if (autoFollow && !isDragged && entries.isNotEmpty()) {
            withFrameNanos { }
            listState.followLatestContent(endIndex)
        }
    }
    LaunchedEffect(renderItems.size) {
        withContext(Dispatchers.Default) {
            renderItems.asSequence()
                .map { if (it is ChatRenderItem.AssistantStart) it.segment else it }
                .filterIsInstance<ChatRenderItem.AssistantMarkdown>()
                .filterNot { it.liveTail }
                .forEach { warmMarkdownState(it.block) }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect(BackgroundPerformanceController::setChatScrolling)
    }
    DisposableEffect(listState) {
        onDispose { BackgroundPerformanceController.setChatScrolling(false) }
    }
    LaunchedEffect(streaming, autoFollow, isDragged, endIndex) {
        while (streaming && autoFollow && !isDragged && entries.isNotEmpty()) {
            withFrameNanos { }
            listState.followLatestContent(endIndex)
            delay(120)
        }
        if (autoFollow && !isDragged && entries.isNotEmpty()) {
            withFrameNanos { }
            listState.followLatestContent(endIndex)
        }
    }

    val chatContent: @Composable () -> Unit = {
        Box(
            modifier.fillMaxSize().onGloballyPositioned { coordinates ->
                chatBottomInWindow = coordinates.boundsInWindow().bottom.roundToInt()
            },
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (controls != null) {
                    if (tablet != null) {
                        TabletChatHeader(tablet.sessionTitle)
                    } else {
                        PhoneChatHeader(
                            controls = controls,
                            effort = modelEffort,
                            streaming = streaming,
                            onModels = openModels,
                            onNew = {
                                focusManager.clearFocus(force = true)
                                onNewConversation()
                            },
                        )
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        ReasoningEffortPicker(
                            value = reasoningEffort,
                            options = reasoningEffortOptions,
                            enabled = !streaming && reasoningEffortAvailable && !reasoningEffortBusy,
                            loading = reasoningEffortBusy,
                            onValueChange = onReasoningEffortChange,
                        )
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            KemoIcon(KemoGlyph.History, stringResource(R.string.history))
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(focusManager) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            // Do not consume the gesture: LazyColumn must keep its
                            // normal scroll/fling behavior while a tap still hides
                            // the keyboard.
                            if (waitForUpOrCancellation() != null) {
                                focusManager.clearFocus(force = true)
                            }
                        }
                    },
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = if (controls != null) 8.dp else 16.dp,
                        end = 16.dp,
                        bottom = if (controls != null) with(density) { composerHeightPx.toDp() } + 12.dp else 92.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (cursor > 0) item(key = "older:$cursor") {
                    TextButton({
                        keepingProcessPosition = true
                        autoFollow = false
                        onEarlier(cursor)
                    }, enabled = !earlierBusy && historyUi.available) {
                        Text(stringResource(if (earlierBusy) R.string.loading else R.string.m_earlier))
                    }
                }
                if (entries.isEmpty()) item {
                        if (controls != null) PhoneChatGreeting()
                        else IllustratedEmptyState(stringResource(R.string.chat_greeting))
                    }
                    items(
                        items = renderItems,
                        key = { it.key },
                        contentType = { it.contentType },
                    ) { item ->
                        when (item) {
                            is ChatRenderItem.TurnHeader -> TurnHeading(item.entry, item.expanded) {
                                keepingProcessPosition = true
                                autoFollow = false
                                expandedTurns = ArrayList(expandedTurns.filterNot { it == item.entry.id }).apply {
                                    if (!item.expanded) add(item.entry.id)
                                }
                            }
                            is ChatRenderItem.MoreSteps -> processes.More(item.entry)
                            is ChatRenderItem.User -> UserBubble(
                                item.entry,
                                onCopied,
                                onLoadAttachment,
                                onPreviewAttachment,
                                onDownloadAttachment,
                            )
                            is ChatRenderItem.Guidance -> GuidanceBubble(
                                item.entry,
                                onCopied,
                                onLoadAttachment,
                                onPreviewAttachment,
                                onDownloadAttachment,
                            )
                            is ChatRenderItem.AssistantStart -> if (phoneLayout) {
                                val segment = item.segment
                                assistantEntries[segment.entryId]?.let { entry ->
                                    TurnHeading(entry, item.processExpanded) {
                                        keepingProcessPosition = true
                                        autoFollow = false
                                        expandedTurns = ArrayList(expandedTurns.filterNot { it == entry.id }).apply {
                                            if (item.processExpanded == false) add(entry.id)
                                        }
                                    }
                                }
                                AssistantSegment(segment, streaming && segment.entryId == liveAssistantId, onCopied,
                                    onLoadMedia, onDownloadMedia, onLoadAttachment, onPreviewAttachment, onDownloadAttachment)
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val expanded = item.processExpanded
                                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                        if (expanded == null) {
                                            PhoneBrandMark(32.dp, square = true)
                                        } else {
                                            val label = stringResource(
                                                if (expanded) R.string.assistant_process_collapse else R.string.assistant_process_expand,
                                            )
                                            IconButton(
                                                onClick = {
                                                    keepingProcessPosition = true
                                                    autoFollow = false
                                                    val id = item.segment.entryId
                                                    expandedTurns = ArrayList(expandedTurns.filterNot { it == id }).apply {
                                                        if (!expanded) add(id)
                                                    }
                                                },
                                                modifier = Modifier.size(48.dp).semantics { contentDescription = label },
                                            ) {
                                                PhoneBrandMark(32.dp, square = true, expanded = expanded)
                                            }
                                        }
                                    }
                                    Box(Modifier.weight(1f)) {
                                        AssistantSegment(
                                            item.segment, streaming && item.segment.entryId == liveAssistantId,
                                            onCopied, onLoadMedia, onDownloadMedia, onLoadAttachment, onPreviewAttachment, onDownloadAttachment,
                                        )
                                    }
                                }
                            }
                            is ChatRenderItem.Assistant -> {
                                if (phoneLayout && item.entryId.endsWith(":process")) {
                                    Box(Modifier.fillMaxWidth().padding(start = 15.dp)
                                        .drawBehind {
                                            drawLine(railColor, androidx.compose.ui.geometry.Offset.Zero,
                                                androidx.compose.ui.geometry.Offset(0f, size.height), 1.dp.toPx())
                                        }.padding(start = 14.dp)) {
                                        AssistantSegment(item, false, onCopied, onLoadMedia, onDownloadMedia,
                                            onLoadAttachment, onPreviewAttachment, onDownloadAttachment)
                                    }
                                } else if (modernLayout && !phoneLayout) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Spacer(Modifier.width(48.dp))
                                        Box(Modifier.weight(1f)) {
                                            AssistantSegment(item, streaming && item.entryId == liveAssistantId, onCopied, onLoadMedia, onDownloadMedia,
                                                onLoadAttachment, onPreviewAttachment, onDownloadAttachment)
                                        }
                                    }
                                } else {
                                    AssistantSegment(item, streaming && item.entryId == liveAssistantId, onCopied, onLoadMedia, onDownloadMedia,
                                        onLoadAttachment, onPreviewAttachment, onDownloadAttachment)
                                }
                            }
                        }
                    }
                    questions?.let { feed ->
                    items(feed.items, key = { "decision:" + it.text("decision_id") }) { question ->
                        DecisionCard(sessionId, feed, question) { sessionInfo = true }
                    }
                }
                item(key = "chat-end-anchor") { Spacer(Modifier.height(1.dp)) }
                }
            }
            if (showJumpToBottom) {
                SmallFloatingActionButton(
                    onClick = {
                        keepingProcessPosition = false
                        autoFollow = true
                        scope.launch { listState.animateScrollToItem(endIndex) }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).offset {
                        androidx.compose.ui.unit.IntOffset(0, composerOffsetY - composerHeightPx - jumpButtonGapPx)
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    KemoIcon(KemoGlyph.Latest, stringResource(R.string.jump_to_latest))
                }
            }
            ChatComposer(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .onSizeChanged { composerHeightPx = it.height }
                    .offset { androidx.compose.ui.unit.IntOffset(0, composerOffsetY) }
                    .then(if (controls != null) Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility) else Modifier),
                draft = input,
                retryDraft = retryDraft,
                onTakeRetryDraft = onTakeRetryDraft,
                onDraftChanged = { input = it },
                streaming = streaming && (tablet == null || controls?.available == true),
                chatClosed = chatClosed,
                onClearConversation = { confirmClear = true },
                onRetryLastResponse = { onRetryLastResponse(reasoningEffort) },
                onCompressConversation = onCompressConversation,
                onSaveAndNewConversation = onSaveAndNewConversation,
                canCommand = canCommand,
                onCommand = { command ->
                    input = TextFieldValue()
                    when (command) {
                        ChatCommand.New -> onNewConversation()
                        ChatCommand.Save -> onSaveAndNewConversation()
                        ChatCommand.Clear -> confirmClear = true
                        ChatCommand.Compress -> onCompressConversation()
                        ChatCommand.Retry -> onRetryLastResponse(reasoningEffort)
                        ChatCommand.Undo -> confirmUndo = true
                        ChatCommand.Workbench -> tablet?.onToggleWorkbench?.invoke()
                    }
                },
                sendAvailable = sendAvailable && !submitting,
                reopening = conversationReopening,
                attachments = pendingAttachments,
                attachmentUploading = attachmentUploading,
                guidanceSubmitting = guidanceSubmitting,
                chatStopping = chatStopping,
                onAddAttachment = onAddAttachment,
                onRemoveAttachment = onRemoveAttachment,
                onStop = onStop,
                onOpenReference = controls?.onOpenReference,
                onSessionInfo = { sessionInfo = it },
                tablet = tablet != null,
                contextStatus = { chipModifier ->
                    ComposerContextStatus(tokenSnapshot, chipModifier) {
                        focusManager.clearFocus(force = true)
                        if (!tokenSnapshot.available && contextRequest != null &&
                            (contextRequest.issue != null || contextRequest.data != null)) contextRetry++
                        showContextDetails = true
                    }
                },
                tabletModelMenu = if (tablet != null && controls != null) {
                    {
                        TabletModelMenu(
                            controls, modelEffort, modelEfforts, effortEnabled, modelEnabled, onReasoningEffortChange,
                            modelsOpen = showModelSheet,
                            onOpenModels = openModels,
                            onCloseModels = { showModelSheet = false },
                        )
                    }
                } else null,
            ) {
                val draft = input.text
                if (!submitting && (draft.isNotBlank() || pendingAttachments.isNotEmpty())) {
                    submitting = true
                    scope.launch {
                        try {
                            if (onSend(draft.trim(), reasoningEffort) && input.text == draft) {
                                input = TextFieldValue()
                            }
                        } finally {
                            submitting = false
                        }
                    }
                }
            }
        }
    }

    if (controls == null) {
        HistoryDrawer(drawer, historyUi, historyActions, content = chatContent)
    } else {
        chatContent()
        if (showModelSheet && tablet == null) {
            PhoneModelSheet(
                controls = controls,
                effort = reasoningEffort,
                efforts = modelEfforts,
                effortEnabled = effortEnabled,
                onEffort = onReasoningEffortChange,
                onDismiss = { showModelSheet = false },
                modelEnabled = modelEnabled,
            )
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_conversation)) },
            text = { Text(stringResource(R.string.phone_clear_conversation_confirm)) },
            confirmButton = {
                TextButton(enabled = !streaming && controls?.busy != true, onClick = {
                    confirmClear = false
                    onClearConversation()
                }) { Text(stringResource(R.string.clear_conversation)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (tablet != null && confirmUndo) {
        AlertDialog(
            onDismissRequest = { confirmUndo = false },
            title = { Text(stringResource(R.string.tablet_undo_round)) },
            text = { Text(stringResource(R.string.tablet_undo_confirm)) },
            confirmButton = {
                TextButton(enabled = canUndoConversation && input.text.isBlank(), onClick = {
                    confirmUndo = false
                    tablet.onUndoRound()
                }) { Text(stringResource(R.string.tablet_undo_round)) }
            },
            dismissButton = { TextButton(onClick = { confirmUndo = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showContextDetails) {
        val runtimeContext = statusRoot.obj("runtime").obj("context")
        val overviewContext = statusRoot.obj("overview").obj("context")
        val reportedRounds = runtimeContext.long("rounds") ?: overviewContext.long("rounds") ?: 0L
        val localRounds = entries.count { it.role == ChatRole.USER && (it.text.isNotBlank() || it.attachments.isNotEmpty()) }
        DetailBottomSheet(
            title = stringResource(R.string.context_window_details),
            onDismissRequest = { showContextDetails = false },
        ) {
            if (phoneLayout) {
                when {
                    tokenSnapshot.available -> ContextUsagePanel(tokenSnapshot)
                    contextRequest != null && contextRequest.data == null -> Paper {
                        if (contextRequest.issue == null) {
                            Text(stringResource(R.string.m_reading_context), Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        PanelNotice(contextRequest) { contextRetry++ }
                    }
                    else -> Paper {
                        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.m_no_context), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            if (contextRequest != null) TextButton({ contextRetry++ }) { Text(stringResource(R.string.refresh)) }
                        }
                        tokenSnapshot.cacheHitRate?.let {
                            Text(stringResource(R.string.chat_cache_hit, contextCacheRateLabel(it)), Modifier.padding(bottom = 8.dp))
                        }
                    }
                }
                Paper {
                    MobileLink(KemoGlyph.Tokens, stringResource(R.string.m_usage_detail), stringResource(R.string.m_usage_scope)) {
                        showContextDetails = false
                        onUsage()
                    }
                }
            } else ContextDetailsContent(
                root = statusRoot,
                fallbackRounds = maxOf(reportedRounds, localRounds.toLong()),
                fallbackRoundLimit = runtimeContext.long("round_limit") ?: overviewContext.long("round_limit") ?: 0L,
                tokenSnapshot = tokenSnapshot,
            )
        }
    }
    if (historyUi.available) filePreview?.let { file ->
        FilePreviewDialog(file, fileActions, onDismiss = { filePreview = null })
    }

}

private class ChatRenderAnchor(var items: List<ChatRenderItem> = emptyList())

@Composable
private fun ComposerContextStatus(snapshot: ContextTokenSnapshotUi, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val unavailable = stringResource(R.string.context_data_unavailable)
    val cacheRate = contextCacheRateLabel(snapshot.cacheHitRate)
    val percent = snapshot.percent.takeIf { snapshot.available }
    val contextUsage = stringResource(
        R.string.chat_context_usage,
        if (percent != null) stringResource(R.string.status_percent_value, percent) else unavailable,
    )
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Button
            stateDescription = contextUsage
        },
        shape = CircleShape,
        color = Color.Transparent,
        border = if (LocalTabletDesign.current) BorderStroke(1.dp, colors.outlineVariant) else null,
    ) {
        Row(
            Modifier.heightIn(min = 32.dp).padding(start = 10.dp, end = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.chat_cache_hit, cacheRate),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CircularProgressIndicator(
                progress = { ((percent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.size(20.dp).clearAndSetSemantics { },
                color = colors.primary,
                trackColor = colors.surfaceContainerHighest,
                strokeWidth = 3.dp,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

private fun LazyListState.isNearContentEnd(thresholdPx: Int): Boolean {
    val info = layoutInfo
    if (info.totalItemsCount == 0) return true
    val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return false
    if (lastVisible.index != info.totalItemsCount - 1) return false
    val remaining = lastVisible.offset + lastVisible.size + info.afterContentPadding - info.viewportEndOffset
    return remaining <= thresholdPx
}

private suspend fun LazyListState.followLatestContent(endAnchorIndex: Int) {
    if (endAnchorIndex < 0) return
    scrollToItem(endAnchorIndex)
}

@Composable
private fun contextCacheRateLabel(rate: Double?): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }
    return rate?.let(format::format) ?: stringResource(R.string.context_data_unavailable)
}

private data class ContextTokenRow(val label: String, val value: Long?, val color: Color)

@Composable
private fun ContextUsagePanel(snapshot: ContextTokenSnapshotUi) {
    val mobile = LocalKemoDesign.current && !LocalTabletDesign.current
    val colors = MaterialTheme.colorScheme
    val unavailable = stringResource(R.string.context_data_unavailable)
    val locale = LocalConfiguration.current.locales[0]
    val countFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    fun count(value: Long?, estimate: Boolean = snapshot.estimated): String =
        if (value == null) unavailable else (if (estimate) "~" else "") + countFormat.format(value)
    val neutral = colors.onSurfaceVariant
    val surface = colors.surfaceContainer
    val rows = buildList {
        add(ContextTokenRow(stringResource(R.string.context_system_prompt), snapshot.systemPromptTokens, lerp(surface, neutral, .53f)))
        add(ContextTokenRow(stringResource(R.string.context_tool_definitions), snapshot.toolSchemaTokens, lerp(surface, neutral, .78f)))
        add(ContextTokenRow(stringResource(R.string.context_conversation_summary), snapshot.historyTokens, colors.primary))
        if ((snapshot.otherTokens ?: 0L) > 0) {
            add(ContextTokenRow(stringResource(R.string.context_dynamic), snapshot.otherTokens, colors.onSurface))
        }
    }
    val used = snapshot.totalTokens.takeIf { snapshot.available }
    val percent = if (snapshot.available) stringResource(R.string.status_percent_value, snapshot.percent) else unavailable
    val trackTotal = maxOf(used ?: 0L, snapshot.capacityTokens ?: 0L)
    ContextDetailPanel(
        title = stringResource(R.string.context_token_overview),
        subtitle = when {
            !snapshot.available -> ""
            snapshot.estimated -> stringResource(R.string.context_runtime_estimate)
            snapshot.measurement == "provider_reference" -> stringResource(R.string.context_measurement_provider)
            else -> ""
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (mobile) percent else stringResource(R.string.context_used_percent, percent),
                style = if (mobile) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.context_used_tokens, count(used), count(snapshot.capacityTokens, estimate = false)),
                    style = MaterialTheme.typography.labelLarge)
                if (mobile && snapshot.available) Text(stringResource(when {
                    snapshot.modelWindow -> R.string.m_window
                    snapshot.inputLimitSource == "max_input_tokens" && snapshot.inputLimitTokens != null -> R.string.m_budget
                    else -> R.string.m_capacity
                }), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(if (mobile) 10.dp else 6.dp).clip(CircleShape).background(colors.surfaceContainerHighest)
                .semantics {
                    if (snapshot.available) {
                        progressBarRangeInfo = ProgressBarRangeInfo(snapshot.percent.toFloat().coerceIn(0f, 100f), 0f..100f)
                    }
                },
        ) {
            if (snapshot.available) {
                val trackWidth = maxWidth
                Row(Modifier.fillMaxSize()) {
                    var remaining = trackTotal
                    for (row in rows) {
                        val value = (row.value ?: 0).coerceAtMost(remaining)
                        if (value > 0L) {
                            Box(Modifier.width(trackWidth * (value.toDouble() / trackTotal).toFloat())
                                .fillMaxHeight().background(row.color))
                            remaining -= value
                        }
                    }
                }
            }
        }
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(row.color))
                Text(row.label, Modifier.weight(1f).padding(start = 8.dp, end = 8.dp), style = MaterialTheme.typography.bodyMedium)
                Text(count(row.value.takeIf { snapshot.available }), style = MaterialTheme.typography.labelLarge)
            }
        }
        val inputSource = when (snapshot.inputLimitSource) {
            "max_input_tokens" -> R.string.context_limit_model_input
            "context_window" -> R.string.context_limit_model_window
            "configuration" -> if (snapshot.capabilityUnknown) R.string.context_limit_config_unknown else R.string.context_limit_config
            else -> null
        }
        ContextMetricGrid(listOf(
            ContextMetricUi(
                stringResource(R.string.context_input_limit), count(snapshot.inputLimitTokens, estimate = false),
                note = inputSource?.takeIf { snapshot.inputLimitTokens != null }?.let { stringResource(it) }.orEmpty(),
            ),
            ContextMetricUi(
                stringResource(R.string.context_compression_threshold), count(snapshot.compressionThreshold, estimate = false),
            ),
        ))
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(stringResource(R.string.context_total_cache_hit), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.context_session_cumulative),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Text(contextCacheRateLabel(snapshot.cacheHitRate), style = MaterialTheme.typography.titleMedium)
        }
    }
}

private data class ContextMetricUi(val label: String, val value: String, val unit: String = "", val note: String = "")

@Composable
private fun ContextDetailsContent(
    root: JsonObject?,
    fallbackRounds: Long,
    fallbackRoundLimit: Long,
    tokenSnapshot: ContextTokenSnapshotUi,
) {
    val overview = root.obj("overview")
    val runtime = root.obj("runtime")
    val window = overview.obj("context_window")
    val conversation = window.obj("conversation")
    val tasks = window.obj("tasks")
    val capabilities = window.obj("capabilities")
    val knowledge = window.obj("knowledge")
    val messages = window.obj("messages")
    val integrations = window.obj("integrations")
    val injectionPolicy = window.obj("injection_policy")
    val runtimeContext = runtime.obj("context")

    val sessionId = runtime.text("session_id").ifBlank { overview.text("session_id") }

    val foregroundRounds = conversation.long("foreground_rounds")
        ?: runtimeContext.long("rounds")
        ?: fallbackRounds
    val archivedRounds = conversation.long("archived_rounds") ?: 0L
    val sessionRounds = conversation.long("session_total_rounds")
        ?: overview.obj("context").long("session_total_rounds")
        ?: fallbackRounds
    val unknown = stringResource(R.string.context_data_unavailable)
    fun metric(value: Long?) = value?.toString() ?: unknown

    if (sessionId.isNotBlank()) {
        Text(
            sessionId,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    ContextUsagePanel(tokenSnapshot)

    ContextDetailPanel(
        title = stringResource(R.string.context_injection_policy),
        subtitle = stringResource(R.string.context_read_only_snapshot),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ContextInjectionBubble(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.context_perception_injection),
                policy = injectionPolicy.text("perception"),
            )
            ContextInjectionBubble(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.context_expand_injection),
                policy = injectionPolicy.text("expand"),
            )
        }
    }

    ContextDetailPanel(
        title = stringResource(R.string.context_conversation_stats),
        subtitle = stringResource(R.string.context_foreground_archive),
    ) {
        ContextMetricGrid(
            buildList {
                val cards = stringResource(R.string.context_unit_cards)
                val times = stringResource(R.string.context_unit_times)
                add(ContextMetricUi(stringResource(R.string.context_active_cards), metric(tokenSnapshot.activeCards), cards))
                add(ContextMetricUi(stringResource(R.string.context_history_cards), metric(tokenSnapshot.historyLastSeq), cards))
                add(ContextMetricUi(stringResource(R.string.context_integration_count), metric(tokenSnapshot.integrationCount), times))
                add(ContextMetricUi(stringResource(R.string.context_tool_calls), metric(tokenSnapshot.toolCalls), times))
                if (conversation?.containsKey("foreground_rounds") == true || conversation?.containsKey("archived_rounds") == true) {
                    val rounds = stringResource(R.string.context_unit_rounds)
                    add(ContextMetricUi(stringResource(R.string.context_foreground_rounds), foregroundRounds.toString(), rounds))
                    add(ContextMetricUi(stringResource(R.string.context_archived_rounds), archivedRounds.toString(), rounds))
                    add(ContextMetricUi(stringResource(R.string.context_session_total_rounds), sessionRounds.toString(), rounds))
                }
                if (fallbackRoundLimit > 0) add(ContextMetricUi(stringResource(R.string.status_rounds), "$fallbackRounds / $fallbackRoundLimit"))
            },
        )
    }

    ContextDetailPanel(
        title = stringResource(R.string.context_tasks_schedule),
        subtitle = stringResource(R.string.context_current_schedule),
    ) {
        ContextMetricGrid(
            listOf(
                ContextMetricUi(stringResource(R.string.context_active_plans), metric(tasks.long("active_plans")), stringResource(R.string.context_unit_items)),
                ContextMetricUi(stringResource(R.string.context_waiting_crons), metric(tasks.long("waiting_crons")), stringResource(R.string.context_unit_items)),
            ),
        )
    }

    ContextDetailPanel(
        title = stringResource(R.string.context_tools_agents),
        subtitle = stringResource(R.string.context_capability_state),
    ) {
        ContextMetricGrid(
            listOf(
                ContextMetricUi(stringResource(R.string.context_enabled_tools), metric(capabilities.long("tools_enabled")), stringResource(R.string.context_unit_count)),
                ContextMetricUi(stringResource(R.string.context_disabled_tools), metric(capabilities.long("tools_disabled")), stringResource(R.string.context_unit_count)),
                ContextMetricUi(stringResource(R.string.context_subagents), metric(capabilities.long("agents_enabled")), stringResource(R.string.context_unit_count)),
            ),
        )
    }

    ContextDetailPanel(
        title = stringResource(R.string.context_knowledge_state),
        subtitle = stringResource(R.string.context_current_injection_scope),
    ) {
        ContextMetricGrid(
            listOf(
                ContextMetricUi(stringResource(R.string.context_enabled_knowledge), metric(knowledge.long("enabled")), stringResource(R.string.context_unit_items)),
                ContextMetricUi(stringResource(R.string.context_disabled_knowledge), metric(knowledge.long("disabled")), stringResource(R.string.context_unit_items)),
            ),
        )
    }

    ContextDetailPanel(
        title = stringResource(R.string.context_external_integrations),
        subtitle = stringResource(R.string.context_connection_counts),
    ) {
        ContextMetricGrid(
            listOf(
                ContextMetricUi(stringResource(R.string.context_external_messages), metric(messages.long("connected")), stringResource(R.string.context_unit_count)),
                ContextMetricUi(stringResource(R.string.context_connected_expands), metric(integrations.long("expands")), stringResource(R.string.context_unit_count)),
                ContextMetricUi(stringResource(R.string.context_connected_senses), metric(integrations.long("senses")), stringResource(R.string.context_unit_count)),
            ),
        )
    }
}

@Composable
private fun ContextDetailPanel(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (LocalKemoDesign.current && !LocalTabletDesign.current)
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (subtitle.isNotBlank()) Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            content()
        }
    }
}

@Composable
private fun ContextInjectionBubble(modifier: Modifier, label: String, policy: String) {
    val (title, detail) = when (policy.lowercase()) {
        "round" -> R.string.context_injection_per_round to R.string.context_fixed_snapshot
        "dynamic", "request", "realtime" -> R.string.context_injection_per_request to R.string.context_latest_snapshot
        "off", "disabled", "none" -> R.string.context_injection_disabled to R.string.context_not_injected
        else -> null to null
    }
    Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title?.let { stringResource(it) } ?: policy.ifBlank { stringResource(R.string.context_data_unavailable) }, style = MaterialTheme.typography.titleSmall)
            if (detail != null) Text(stringResource(detail), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ContextMetricGrid(items: List<ContextMetricUi>) {
    val unavailable = stringResource(R.string.context_data_unavailable)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { item ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(item.value, style = MaterialTheme.typography.titleMedium)
                                if (item.unit.isNotBlank() && item.value != unavailable) {
                                    Text(
                                        item.unit,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                                    )
                                }
                            }
                            if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}


@Composable
private fun UserBubble(
    entry: ChatEntry,
    onCopied: () -> Unit,
    onLoadAttachment: (String) -> Unit,
    onPreviewAttachment: (String, String, String) -> Unit,
    onDownloadAttachment: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val copyText = entry.text.ifBlank { entry.attachments.joinToString("\n") { it.name } }
    val copyMessage = {
        if (copyText.isNotBlank()) {
            clipboard.setText(AnnotatedString(copyText))
            onCopied()
        }
    }
    val phone = LocalKemoDesign.current
    val width = if (phone && entry.attachments.isEmpty()) {
        Modifier.widthIn(max = (LocalConfiguration.current.screenWidthDp.dp - 32.dp) * .86f)
    } else Modifier.fillMaxWidth(.86f)
    val foreground = if (phone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer
    Row(Modifier.fillMaxWidth().padding(bottom = if (phone) 16.dp else 10.dp), horizontalArrangement = Arrangement.End) {
        Surface(
            modifier = width.combinedClickable(onClick = {}, onLongClick = copyMessage),
            shape = if (phone) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else MaterialTheme.shapes.extraLarge,
            color = if (phone) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
        ) {
            Column(Modifier.padding(horizontal = if (phone) 14.dp else 16.dp, vertical = if (phone) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.text.isNotBlank()) Text(
                    entry.text,
                    style = if (phone) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 25.5.sp),
                    color = foreground,
                    softWrap = true,
                )
                entry.attachments.forEach { attachment ->
                    ChatAttachmentContent(
                        attachment = attachment,
                        foregroundColor = foreground,
                        onLoadAttachment = onLoadAttachment,
                        onPreviewAttachment = onPreviewAttachment,
                        onDownloadAttachment = onDownloadAttachment,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidanceBubble(
    entry: ChatEntry,
    onCopied: () -> Unit,
    onLoadAttachment: (String) -> Unit,
    onPreviewAttachment: (String, String, String) -> Unit,
    onDownloadAttachment: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val copyText = entry.text.ifBlank { entry.attachments.joinToString("\n") { it.name } }
    val copyMessage = {
        if (copyText.isNotBlank()) {
            clipboard.setText(AnnotatedString(copyText))
            onCopied()
        }
    }
    val statusLabel = when (entry.guidanceStatus) {
        GuidanceStatus.SUBMITTING -> stringResource(R.string.guidance_submitting)
        GuidanceStatus.ACCEPTED -> stringResource(R.string.guidance_accepted)
        GuidanceStatus.QUEUED -> stringResource(R.string.guidance_queued)
        GuidanceStatus.COMPLETED -> stringResource(R.string.guidance_completed)
        GuidanceStatus.ERROR -> stringResource(R.string.guidance_failed)
        null -> ""
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.End) {
        Surface(
            modifier = Modifier.fillMaxWidth(.86f).combinedClickable(onClick = {}, onLongClick = copyMessage),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.guidance_message),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    if (entry.guidanceStatus == GuidanceStatus.SUBMITTING) {
                        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 1.8.dp)
                        Spacer(Modifier.size(6.dp))
                    }
                    if (statusLabel.isNotBlank()) {
                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                if (entry.text.isNotBlank()) {
                    Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                entry.attachments.forEach { attachment ->
                    ChatAttachmentContent(
                        attachment = attachment,
                        foregroundColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onLoadAttachment = onLoadAttachment,
                        onPreviewAttachment = onPreviewAttachment,
                        onDownloadAttachment = onDownloadAttachment,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatAttachmentContent(
    attachment: ChatAttachmentUi,
    foregroundColor: Color,
    onLoadAttachment: (String) -> Unit,
    onPreviewAttachment: (String, String, String) -> Unit,
    onDownloadAttachment: (String) -> Unit,
) {
    val mediaKind = remember(attachment.mediaKind, attachment.mimeType, attachment.name) {
        attachmentMediaKind(attachment)
    }
    if (mediaKind != null) {
        ChatMediaCard(
            media = ChatMediaUi(
                assetId = "upload:${attachment.path}",
                type = mediaKind,
                name = attachment.name,
                path = attachment.path,
                mimeType = attachment.mimeType,
                size = attachment.size,
                localUri = attachment.localUri,
                loading = attachment.loading,
                error = attachment.error,
            ),
            onLoad = { onLoadAttachment(attachment.path) },
            onDownload = { onDownloadAttachment(attachment.path) },
        )
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable {
                onPreviewAttachment("upload", attachment.path, attachment.name)
            },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, foregroundColor.copy(alpha = 0.14f)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KemoIcon(fileGlyph(attachment.name, attachment.mimeType), null, Modifier.size(21.dp))
                Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                    Text(
                        attachment.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.attachment_tap_to_preview),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.attachment_tap_to_preview),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun attachmentMediaKind(attachment: ChatAttachmentUi): String? {
    val declaredKind = attachment.mediaKind.trim().lowercase(Locale.ROOT)
    if (declaredKind in CHAT_ATTACHMENT_MEDIA_KINDS) return declaredKind

    val mimeType = attachment.mimeType.trim().lowercase(Locale.ROOT)
    when {
        mimeType.startsWith("image/") -> return "image"
        mimeType.startsWith("audio/") -> return "audio"
        mimeType.startsWith("video/") -> return "video"
    }

    return when (attachment.name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        in CHAT_ATTACHMENT_IMAGE_EXTENSIONS -> "image"
        in CHAT_ATTACHMENT_AUDIO_EXTENSIONS -> "audio"
        in CHAT_ATTACHMENT_VIDEO_EXTENSIONS -> "video"
        else -> null
    }
}

private val CHAT_ATTACHMENT_MEDIA_KINDS = setOf("image", "audio", "video")
private val CHAT_ATTACHMENT_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif")
private val CHAT_ATTACHMENT_AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "oga", "flac", "opus", "amr")
private val CHAT_ATTACHMENT_VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "m4v", "avi", "3gp")

@Composable
private fun AssistantSegment(
    item: ChatRenderItem.Assistant,
    streaming: Boolean,
    onCopied: () -> Unit,
    onLoadMedia: (String, String) -> Unit,
    onDownloadMedia: (String) -> Unit,
    onLoadAttachment: (String) -> Unit,
    onPreviewAttachment: (String, String, String) -> Unit,
    onDownloadAttachment: (String) -> Unit,
) {
    when (item) {
        is ChatRenderItem.AssistantMeta -> AssistantMetaSegment(
            item, streaming && item.reasoningLive, onCopied,
        )
        is ChatRenderItem.AssistantRetry -> AssistantSegmentSurface(item.first, item.last, onLongCopy = {}) {
            Text(
                stringResource(R.string.chat_retry_snapshot, item.attempt),
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is ChatRenderItem.AssistantGuidance -> GuidanceBubble(
            item.entry, onCopied, onLoadAttachment, onPreviewAttachment, onDownloadAttachment,
        )
        is ChatRenderItem.AssistantMarkdown -> AssistantMarkdownSegment(item, onCopied)
        is ChatRenderItem.AssistantMedia -> AssistantMediaSegment(item, onLoadMedia, onDownloadMedia)
        is ChatRenderItem.AssistantPlaceholder -> AssistantPlaceholderSegment(item)
        is ChatRenderItem.AssistantFooter -> AssistantFooterSegment(item, onCopied)
    }
}

@Composable
private fun AssistantMetaSegment(item: ChatRenderItem.AssistantMeta, streaming: Boolean, onCopied: () -> Unit) {
    val entry = item.entry
    var reasoningExpanded by rememberSaveable(item.key) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val reply = if (LocalKemoDesign.current) entry.assistantFinal?.text ?: entry.text else entry.text
    val copyReply = remember(reply, onCopied) {
        {
            if (reply.isNotBlank()) {
                clipboard.setText(AnnotatedString(reply))
                onCopied()
            }
        }
    }
    val maxReasoningContentHeight =
        (LocalConfiguration.current.screenHeightDp.dp * 0.5f - 52.dp).coerceAtLeast(96.dp)
    AssistantSegmentSurface(item.first, item.last, copyReply) {
        Column(
            Modifier.padding(
                start = if (LocalKemoDesign.current) 0.dp else 14.dp,
                end = if (LocalKemoDesign.current) 0.dp else 14.dp,
                top = if (item.first) 14.dp else 2.dp,
                bottom = if (item.last) 14.dp else 2.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (item.reasoning.isNotBlank()) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().animateContentSize(KemoMotion.ease(KemoMotion.Card))) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { reasoningExpanded = !reasoningExpanded }
                                .then(if (LocalKemoDesign.current) Modifier.heightIn(min = 48.dp) else Modifier)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KemoIcon(KemoGlyph.Model, null, Modifier.size(18.dp))
                            Text(stringResource(R.string.reasoning_process), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(start = 7.dp).weight(1f))
                            if (streaming) {
                                CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                            }
                            KemoIcon(
                                if (reasoningExpanded) KemoGlyph.Collapse else KemoGlyph.Expand,
                                null,
                                Modifier.size(18.dp),
                            )
                        }
                        if (reasoningExpanded) {
                            Text(
                                item.reasoning,
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(max = maxReasoningContentHeight)
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item.tools.forEach { ToolCallCard(it) }
        }
    }
}

@Composable
private fun AssistantMarkdownSegment(item: ChatRenderItem.AssistantMarkdown, onCopied: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val copyReply = remember(item.fullText, onCopied) {
        {
            if (item.fullText.isNotBlank()) {
                clipboard.setText(AnnotatedString(item.fullText))
                onCopied()
            }
        }
    }
    AssistantSegmentSurface(item.first, item.last, copyReply) {
        Box(
            Modifier.padding(
                start = if (LocalKemoDesign.current) 0.dp else 14.dp,
                end = if (LocalKemoDesign.current) 0.dp else 14.dp,
                top = if (item.first) 14.dp else 2.dp,
                bottom = if (item.last) 14.dp else 2.dp,
            ),
        ) {
            if (item.liveTail) {
                if (LocalTabletDesign.current) TabletLiveTail(item.block)
                else Text(
                    item.block,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    softWrap = true,
                )
            } else {
                SafeMarkdown(item.block, streaming = false, modifier = Modifier.fillMaxWidth(), onCopied = onCopied)
            }
        }
    }
}

@Composable
private fun TabletLiveTail(text: String) {
    var previous by remember { mutableStateOf(text) }
    val ink = remember { Animatable(1f) }
    val start = if (text.startsWith(previous) && text.length > previous.length) previous.length else text.length
    val freshFrom = remember(text) { start }
    LaunchedEffect(text) {
        previous = text
        if (freshFrom < text.length) {
            ink.snapTo(.65f)
            ink.animateTo(1f, tween(120))
        } else ink.snapTo(1f)
    }
    val color = MaterialTheme.colorScheme.onSurface
    Text(
        buildAnnotatedString {
            append(text.substring(0, freshFrom))
            withStyle(SpanStyle(color = color.copy(alpha = ink.value))) { append(text.substring(freshFrom)) }
        },
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
    )
}

@Composable
private fun AssistantMediaSegment(
    item: ChatRenderItem.AssistantMedia,
    onLoadMedia: (String, String) -> Unit,
    onDownloadMedia: (String) -> Unit,
) {
    AssistantSegmentSurface(item.first, item.last, onLongCopy = {}) {
        Column(
            Modifier.padding(
                start = if (LocalKemoDesign.current) 0.dp else 14.dp,
                end = if (LocalKemoDesign.current) 0.dp else 14.dp,
                top = if (item.first) 14.dp else 2.dp,
                bottom = if (item.last) 14.dp else 6.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.generated_media), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChatMediaCard(
                media = item.media,
                onLoad = { onLoadMedia(item.media.assetId, item.media.path) },
                onDownload = { onDownloadMedia(item.media.path) },
            )
        }
    }
}

@Composable
private fun AssistantPlaceholderSegment(item: ChatRenderItem.AssistantPlaceholder) {
    AssistantSegmentSurface(item.first, item.last, onLongCopy = {}) {
        Row(
            Modifier.padding(
                start = if (LocalKemoDesign.current) 0.dp else 14.dp,
                end = if (LocalKemoDesign.current) 0.dp else 14.dp,
                top = if (item.first) 14.dp else 2.dp,
                bottom = if (item.last) 14.dp else 2.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.streaming), modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantFooterSegment(item: ChatRenderItem.AssistantFooter, onCopied: () -> Unit) {
    val entry = item.entry
    val phone = LocalKemoDesign.current
    val reply = if (phone) entry.assistantFinal?.text ?: entry.text else entry.text
    var copied by rememberSaveable(entry.id) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val copyReply = {
        if (reply.isNotBlank()) {
            clipboard.setText(AnnotatedString(reply))
            copied = true
            onCopied()
        }
    }
    val copyScale by animateFloatAsState(
        if (phone && copied) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "copy feedback",
    )
    LaunchedEffect(copied) {
        if (copied) {
            delay(if (phone) 2_500 else 1_500)
            copied = false
        }
    }
    AssistantSegmentSurface(item.first, item.last, copyReply) {
        Column(
            Modifier.padding(
                start = if (LocalKemoDesign.current) 0.dp else 14.dp,
                end = 10.dp,
                top = if (item.first) 14.dp else 2.dp,
                bottom = 8.dp,
            ),
        ) {
            if (!phone) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val stats: @Composable () -> Unit = {
                    entry.usage?.let { usage ->
                        listOf(
                            stringResource(R.string.usage_tokens, usage.totalTokens),
                            stringResource(R.string.usage_cache, String.format(Locale.US, "%.1f%%", usage.cacheHitRate * 100.0)),
                            stringResource(R.string.usage_elapsed, formatElapsed(usage.elapsedMs)),
                        ).forEach { label ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (phone) {
                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) { stats() }
                } else {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) { stats() }
                }
                val canCopy = reply.isNotBlank()
                IconButton(onClick = copyReply, enabled = canCopy, modifier = Modifier.size(if (phone) 48.dp else 40.dp)) {
                    val iconModifier = Modifier.size(17.dp).graphicsLayer { scaleX = copyScale; scaleY = copyScale }
                    if (copied) Icon(Icons.Default.CheckCircle, stringResource(R.string.feedback_copied), iconModifier)
                    else KemoIcon(KemoGlyph.Copy, stringResource(R.string.copy_reply), iconModifier, enabled = canCopy)
                }
            }
        }
    }
}

@Composable
private fun AssistantSegmentSurface(
    first: Boolean,
    last: Boolean,
    onLongCopy: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (LocalKemoDesign.current) {
        Box(
            Modifier.fillMaxWidth()
                .padding(bottom = if (last) 14.dp else 0.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongCopy),
        ) { content() }
        return
    }
    val shape = RoundedCornerShape(
        topStart = if (first) 28.dp else 0.dp,
        topEnd = if (first) 28.dp else 0.dp,
        bottomStart = if (last) 28.dp else 0.dp,
        bottomEnd = if (last) 28.dp else 0.dp,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(.92f)
            .padding(bottom = if (last) 10.dp else 0.dp)
            .combinedClickable(onClick = {}, onLongClick = onLongCopy),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) { content() }
}

private fun formatElapsed(milliseconds: Long): String = when {
    milliseconds <= 0 -> "--"
    milliseconds < 1_000 -> "${milliseconds}ms"
    else -> String.format(Locale.US, "%.1fs", milliseconds / 1_000.0)
}

@Composable
private fun ToolCallCard(tool: ToolCallUi) {
    var expanded by rememberSaveable(tool.key) { mutableStateOf(false) }
    var nowMs by remember(tool.key) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tool.status, tool.startedAtMs) {
        while (tool.status == ToolStatus.RUNNING && tool.startedAtMs > 0) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val elapsedMs = if (tool.status == ToolStatus.RUNNING && tool.startedAtMs > 0) {
        (nowMs - tool.startedAtMs).coerceAtLeast(0)
    } else tool.elapsedMs.coerceAtLeast(0)
    val showResult = tool.status != ToolStatus.RUNNING && tool.resultPreview.isNotBlank()
    val maxToolContentHeight =
        (LocalConfiguration.current.screenHeightDp.dp * 0.25f - 52.dp).coerceAtLeast(72.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().animateContentSize(KemoMotion.ease(KemoMotion.Card))) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { expanded = !expanded }
                    .then(if (LocalKemoDesign.current) Modifier.heightIn(min = 48.dp) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tool.name.ifBlank { stringResource(R.string.tool_call) },
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (elapsedMs > 0 || tool.status == ToolStatus.RUNNING) {
                    Text(
                        stringResource(R.string.tool_elapsed, formatElapsed(elapsedMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                when (tool.status) {
                    ToolStatus.RUNNING -> CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    ToolStatus.SUCCESS -> Icon(Icons.Default.CheckCircle, stringResource(R.string.tool_success), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    ToolStatus.FAILED -> Icon(Icons.Outlined.ErrorOutline, stringResource(R.string.tool_failed), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    ToolStatus.CANCELLED, ToolStatus.STILL_RUNNING, ToolStatus.HANDED_OFF -> Text(
                        stringResource(when (tool.status) {
                            ToolStatus.CANCELLED -> R.string.tool_cancelled
                            ToolStatus.HANDED_OFF -> R.string.tool_handed_off
                            else -> R.string.tool_exit_unconfirmed
                        }),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.size(8.dp))
                KemoIcon(if (expanded) KemoGlyph.Collapse else KemoGlyph.Expand, null, Modifier.size(18.dp))
            }
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = maxToolContentHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    if (tool.detailSeq > 0L) {
                        var retry by remember { mutableIntStateOf(0) }
                        val detail = panelRead(tool.session, tool.turn, tool.detailSeq, retry) {
                            tool(tool.session, tool.turn, tool.detailSeq)
                        }
                        PanelNotice(detail) { retry++ }
                        val value = (detail.data?.takeIf { it.text("session_id") == tool.session }
                            ?.children("cards")?.singleOrNull {
                                it.text("integration_id") == tool.turn && it.text("seq").toLongOrNull() == tool.detailSeq
                            }
                            ?.element("tool") as? JsonObject)
                        if (detail.data != null && value == null) Text(stringResource(R.string.m_empty))
                        if (value != null) {
                            if (value.text("arguments_text").isNotBlank()) ToolDetailBlock(stringResource(R.string.tool_arguments), value.text("arguments_text"))
                            if (value.text("result_text").isNotBlank()) ToolDetailBlock(stringResource(R.string.tool_result), value.text("result_text"))
                        }
                    } else if (tool.arguments.isNotBlank()) ToolDetailBlock(stringResource(R.string.tool_arguments), tool.arguments)
                    if (showResult && tool.detailSeq == 0L) ToolDetailBlock(stringResource(R.string.tool_result), tool.resultPreview)
                }
            }
        }
    }
}

@Composable
private fun ToolDetailBlock(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.5.sp, fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ReasoningEffortPicker(
    value: String,
    options: List<String>,
    enabled: Boolean,
    loading: Boolean,
    onValueChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        InputChip(
            selected = true,
            onClick = { expanded = true },
            enabled = enabled,
            label = {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(value.ifBlank { stringResource(R.string.reasoning_effort_unavailable) })
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { effort ->
                DropdownMenuItem(
                    text = { Text(effort) },
                    onClick = { expanded = false; onValueChange(effort) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatComposer(
    modifier: Modifier = Modifier,
    draft: TextFieldValue,
    retryDraft: ChatEntry?,
    onTakeRetryDraft: (ChatEntry, Boolean) -> Boolean,
    onDraftChanged: (TextFieldValue) -> Unit,
    streaming: Boolean,
    chatClosed: Boolean,
    onClearConversation: () -> Unit,
    onRetryLastResponse: () -> Unit,
    onCompressConversation: () -> Unit,
    onSaveAndNewConversation: () -> Unit,
    canCommand: (ChatCommand) -> Boolean,
    onCommand: (ChatCommand) -> Unit,
    sendAvailable: Boolean,
    reopening: Boolean,
    attachments: List<ChatAttachmentUi>,
    attachmentUploading: Boolean,
    guidanceSubmitting: Boolean,
    chatStopping: Boolean,
    onAddAttachment: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onStop: () -> Unit,
    onOpenReference: (() -> Unit)?,
    onSessionInfo: (Boolean) -> Unit,
    tablet: Boolean,
    contextStatus: @Composable (Modifier) -> Unit,
    tabletModelMenu: (@Composable () -> Unit)?,
    onSend: () -> Unit,
) {
    val phone = onOpenReference != null
    var focused by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var pendingCameraUri by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputScrollState = rememberScrollState()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onAddAttachment(uri)
        }
    }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAddAttachment(uri)
    }
    val cameraPicker = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val value = pendingCameraUri
        pendingCameraUri = ""
        if (saved && value.isNotBlank()) onAddAttachment(Uri.parse(value))
    }
    val text = draft.text
    val hasInput = text.isNotBlank() || attachments.isNotEmpty()
    LaunchedEffect(text) {
        inputScrollState.scrollTo(inputScrollState.maxValue)
    }
    val matches = if (phone) ChatCommand.matches(text, tablet) else emptyList()
    val exact = if (phone) ChatCommand.exact(text, tablet) else null
    val canSend = when {
        exact == ChatCommand.Workbench -> canCommand(exact)
        !sendAvailable || attachmentUploading || guidanceSubmitting || chatStopping -> false
        exact != null -> canCommand(exact)
        matches.isNotEmpty() -> false
        else -> hasInput
    }
    fun runCommand(command: ChatCommand) {
        if (!canCommand(command)) return
        // Finish IME composition before the command clears the draft.
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onCommand(command)
    }
    fun submit() {
        if (!canSend) return
        if (exact != null) runCommand(exact) else {
            onSend()
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ComposerPanel(retryDraft?.takeUnless { streaming }) { retryDraft, active ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(retryDraft.text.ifBlank { retryDraft.attachments.joinToString { it.name } },
                        Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(enabled = active && !chatClosed && text.isEmpty() && attachments.isEmpty() && !attachmentUploading,
                        onClick = {
                            if (onTakeRetryDraft(retryDraft, true)) {
                                onDraftChanged(TextFieldValue(retryDraft.text, androidx.compose.ui.text.TextRange(retryDraft.text.length)))
                            }
                        }) { Text(stringResource(R.string.m_restore_draft)) }
                    IconButton(onClick = { onTakeRetryDraft(retryDraft, false) }, enabled = active && !attachmentUploading && !reopening) {
                        KemoIcon(KemoGlyph.Close, stringResource(R.string.close))
                    }
                }
            }
        }
        ComposerPanel(attachments.takeIf { it.isNotEmpty() }) { files, active ->
            Column(
                Modifier.fillMaxWidth().heightIn(max = 164.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                files.chunked(2).forEach { rowAttachments ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowAttachments.forEach { attachment ->
                            InputChip(
                                selected = false,
                                enabled = active && !reopening,
                                onClick = { onRemoveAttachment(attachment.path) },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        attachment.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingIcon = {
                                    KemoIcon(
                                        KemoGlyph.Close,
                                        stringResource(R.string.remove_attachment),
                                        Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                        if (rowAttachments.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        val attachmentChoices: @Composable () -> Unit = {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.take_photo)) },
                leadingIcon = { KemoIcon(KemoGlyph.Camera, null) },
                onClick = {
                    attachmentMenuExpanded = false
                    val uri = createCameraImageUri(context)
                    pendingCameraUri = uri.toString()
                    cameraPicker.launch(uri)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.choose_gallery)) },
                leadingIcon = { KemoIcon(KemoGlyph.Gallery, null) },
                onClick = {
                    attachmentMenuExpanded = false
                    galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.choose_file)) },
                leadingIcon = { KemoIcon(KemoGlyph.Folder, null) },
                onClick = {
                    attachmentMenuExpanded = false
                    filePicker.launch(arrayOf("*/*"))
                },
            )
        }
        val canAttach = sendAvailable && !attachmentUploading && !guidanceSubmitting && !chatStopping
        val attachmentButton: @Composable () -> Unit = {
            Box {
                IconButton(
                    onClick = {
                        if (phone) {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                        }
                        attachmentMenuExpanded = true
                    },
                    enabled = canAttach,
                    colors = if (phone) IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    else IconButtonDefaults.iconButtonColors(),
                ) {
                    if (attachmentUploading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else KemoIcon(KemoGlyph.Attachment, stringResource(R.string.add_attachment), enabled = canAttach)
                }
                if (!phone || tablet) DropdownMenu(expanded = attachmentMenuExpanded, onDismissRequest = { attachmentMenuExpanded = false }) {
                    attachmentChoices()
                }
            }
        }
        val input: @Composable (Modifier) -> Unit = { fieldModifier ->
            val hint = stringResource(when {
                phone && streaming -> R.string.phone_guidance_hint
                tablet -> R.string.tablet_chat_hint
                else -> R.string.chat_hint
            })
            BasicTextField(
                value = draft,
                onValueChange = onDraftChanged,
                readOnly = reopening,
                modifier = fieldModifier
                    .heightIn(min = if (phone) 42.dp else 56.dp, max = if (phone) 144.dp else 280.dp)
                    .verticalScroll(inputScrollState)
                    .then(if (tablet) Modifier.onPreviewKeyEvent { event ->
                        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                        if (!enter || event.isShiftPressed || event.isCtrlPressed || event.isAltPressed ||
                            event.isMetaPressed || draft.composition != null || event.nativeKeyEvent.deviceId == -1
                        ) false else {
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) submit()
                            true
                        }
                    } else Modifier)
                    .onFocusChanged { focused = it.hasFocus }
                    .semantics { contentDescription = hint },
                singleLine = false,
                minLines = 1,
                maxLines = Int.MAX_VALUE,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = if (phone) 42.dp else 56.dp)
                            .padding(vertical = if (phone) 8.dp else 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (text.isBlank()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        inner()
                    }
                },
            )
        }
        if (phone) {
            val colors = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(24.dp)
            ComposerPanel(matches.takeIf { focused && it.isNotEmpty() }) { commands, active ->
                val backslash = text.trimStart().startsWith('\\')
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    color = colors.surfaceContainerHigh, shape = MaterialTheme.shapes.large,
                ) {
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        commands.forEach { command ->
                            val enabled = active && canCommand(command)
                            DropdownMenuItem(
                                leadingIcon = {
                                    when (command) {
                                        ChatCommand.New -> KemoIcon(KemoGlyph.NewChat, null, enabled = enabled)
                                        ChatCommand.Compress -> KemoIcon(KemoGlyph.Compress, null, enabled = enabled)
                                        ChatCommand.Undo -> KemoIcon(KemoGlyph.UndoRound, null, enabled = enabled)
                                        ChatCommand.Workbench -> KemoIcon(KemoGlyph.Workbench, null, enabled = enabled)
                                        ChatCommand.Save -> KemoIcon(KemoGlyph.History, null, enabled = enabled)
                                        ChatCommand.Clear -> KemoIcon(KemoGlyph.Delete, null, enabled = enabled)
                                        ChatCommand.Retry -> KemoIcon(KemoGlyph.Regenerate, null, enabled = enabled)
                                    }
                                },
                                text = {
                                    Column {
                                        val token = if (backslash) command.token.replaceFirstChar { '\\' } else command.token
                                        Text("$token  ${stringResource(command.label)}", style = MaterialTheme.typography.titleSmall)
                                        Text(stringResource(command.detail), style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                enabled = enabled,
                                onClick = { runCommand(command) },
                            )
                        }
                    }
                }
            }
            val focusFraction by animateFloatAsState(
                if (focused) 1f else 0f, KemoMotion.ease(KemoMotion.Press), label = "composerFocus",
            )
            val outline = if (tablet) Color.Transparent else colors.outlineVariant
            Column(
                Modifier.fillMaxWidth()
                    .shadow((2 + 4 * focusFraction).dp, shape)
                    .background(if (tablet) lerp(colors.surfaceContainer, colors.surfaceContainerHigh, focusFraction)
                        else colors.surfaceContainer, shape)
                    .border(1.dp, lerp(outline, colors.primary.copy(alpha = .40f), focusFraction), shape)
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            ) {
                input(Modifier.fillMaxWidth().padding(horizontal = 8.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        attachmentButton()
                        if (!tablet) Box {
                            IconButton({ menuExpanded = true }) { KemoIcon(KemoGlyph.More, stringResource(R.string.quick_actions)) }
                            DropdownMenu(menuExpanded, { menuExpanded = false }) {
                                DropdownMenuItem({ Text(stringResource(R.string.m_todo)) }, { menuExpanded = false; onSessionInfo(true) })
                                DropdownMenuItem({ Text(stringResource(R.string.m_summary)) }, { menuExpanded = false; onSessionInfo(false) })
                                DropdownMenuItem({ Text(stringResource(R.string.knowledge)) }, { menuExpanded = false; onOpenReference?.invoke() })
                            }
                        } else TextButton(onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onOpenReference?.invoke()
                        }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                            KemoIcon(KemoGlyph.Knowledge, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.phone_reference), color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (tabletModelMenu != null) {
                        Box(Modifier.padding(end = 6.dp)) {
                            tabletModelMenu()
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        contextStatus(Modifier.weight(1f, fill = false).padding(end = 6.dp))
                        ComposerAction(
                            glyph = if (streaming) KemoGlyph.Stop else KemoGlyph.Send,
                            pending = if (streaming) chatStopping else reopening,
                            enabled = if (streaming) !chatStopping else canSend,
                            onClick = if (streaming) onStop else ::submit,
                        )
                        val showGuidance = streaming && (hasInput || guidanceSubmitting)
                        AnimatedVisibility(
                            visible = showGuidance,
                            enter = fadeIn(KemoMotion.ease()) + scaleIn(KemoMotion.ease(), initialScale = .94f),
                            exit = fadeOut(KemoMotion.ease()),
                        ) {
                            Row {
                                Spacer(Modifier.width(4.dp))
                                ComposerAction(KemoGlyph.Guidance, guidanceSubmitting, showGuidance && canSend, ::submit)
                            }
                        }
                    }
                }
            }
            if (attachmentMenuExpanded && !tablet) {
                DetailBottomSheet(stringResource(R.string.add_attachment), onDismissRequest = { attachmentMenuExpanded = false }) {
                    attachmentChoices()
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 56.dp, max = 280.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraLarge),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    attachmentButton()
                    input(Modifier.weight(1f))
                    if (streaming) {
                        IconButton(onClick = ::submit, enabled = canSend) {
                            if (guidanceSubmitting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else KemoIcon(KemoGlyph.Guidance, stringResource(R.string.send_guidance), enabled = canSend)
                        }
                    } else {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) { KemoIcon(KemoGlyph.More, stringResource(R.string.quick_actions)) }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.clear_conversation)) },
                                    leadingIcon = { KemoIcon(KemoGlyph.Delete, null) },
                                    onClick = { menuExpanded = false; onClearConversation() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.regenerate_response)) },
                                    leadingIcon = { KemoIcon(KemoGlyph.Regenerate, null, enabled = !chatClosed) },
                                    onClick = { menuExpanded = false; onRetryLastResponse() },
                                    enabled = !chatClosed && retryDraft == null,
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.compress_context)) },
                                    leadingIcon = { KemoIcon(KemoGlyph.Compress, null) },
                                    enabled = !chatClosed && sendAvailable,
                                    onClick = { menuExpanded = false; onCompressConversation() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.save_and_new)) },
                                    leadingIcon = { KemoIcon(KemoGlyph.History, null) },
                                    onClick = { menuExpanded = false; onSaveAndNewConversation() },
                                )
                            }
                        }
                    }
                    contextStatus(Modifier)
                }
                ComposerAction(
                    glyph = if (streaming) KemoGlyph.Stop else KemoGlyph.Send,
                    pending = if (streaming) chatStopping else reopening,
                    enabled = if (streaming) !chatStopping else canSend,
                    onClick = if (streaming) onStop else ::submit,
                    filled = false,
                )
            }
        }
    }
}

@Composable
private fun <T : Any> ComposerPanel(value: T?, content: @Composable (T, Boolean) -> Unit) {
    // Keep only the outgoing content during exit, never its actions.
    AnimatedVisibility(
        visible = value != null,
        enter = fadeIn(KemoMotion.ease()) + scaleIn(KemoMotion.ease(KemoMotion.Card), initialScale = .97f),
        exit = fadeOut(KemoMotion.ease()) + scaleOut(KemoMotion.ease(), targetScale = .97f),
    ) {
        var previous by remember { mutableStateOf(value) }
        if (value != null) SideEffect { previous = value }
        val displayed = value ?: previous
        if (displayed != null) content(displayed, value != null)
    }
}

@Composable
private fun ComposerAction(
    glyph: KemoGlyph,
    pending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    filled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .94f else 1f, KemoMotion.press(pressed), label = "actionPress",
    )
    val stop = glyph == KemoGlyph.Stop
    val background by animateColorAsState(
        if (stop) colors.errorContainer else colors.primary, KemoMotion.ease(KemoMotion.Press), label = "actionColor",
    )
    val foreground by animateColorAsState(
        if (stop) colors.onErrorContainer else colors.onPrimary, KemoMotion.ease(KemoMotion.Press), label = "actionTint",
    )
    val motion = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    val icon: @Composable () -> Unit = {
        if (pending) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                color = foreground)
        } else Crossfade(glyph, animationSpec = KemoMotion.ease(), label = "actionIcon") { item ->
            val label = when (item) {
                KemoGlyph.Stop -> R.string.stop_generation
                KemoGlyph.Guidance -> R.string.send_guidance
                else -> R.string.send
            }
            KemoIcon(item, stringResource(label), if (item == KemoGlyph.Stop) Modifier.size(20.dp) else Modifier,
                tint = if (filled) LocalContentColor.current else foreground, enabled = enabled)
        }
    }
    if (filled) {
        FilledIconButton(
            onClick = onClick, enabled = enabled, interactionSource = interaction,
            modifier = motion.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = background, contentColor = foreground),
        ) { icon() }
    } else {
        IconButton(
            onClick = onClick, enabled = enabled, interactionSource = interaction,
            modifier = Modifier.padding(start = 8.dp).then(motion).background(background, MaterialTheme.shapes.medium),
        ) { icon() }
    }
}

private fun createCameraImageUri(context: Context): Uri {
    val directory = File(context.cacheDir, "chat-captures").apply { mkdirs() }
    val file = File(directory, "camera-${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun JsonObject?.obj(key: String): JsonObject? = this?.get(key) as? JsonObject
private fun JsonObject?.text(key: String): String = (this?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject?.long(key: String): Long? = (this?.get(key) as? JsonPrimitive)?.longOrNull
