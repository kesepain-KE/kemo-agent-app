package com.kesepain.kemoapp

import android.Manifest
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.kesepain.kemoapp.data.local.AccountConfig
import com.kesepain.kemoapp.data.local.AccountTransferCodec
import com.kesepain.kemoapp.data.local.AppPreferences
import com.kesepain.kemoapp.data.local.Prefs
import com.kesepain.kemoapp.chat.acceptChat
import com.kesepain.kemoapp.chat.ChatKeepAliveService
import com.kesepain.kemoapp.data.remote.EventDto
import com.kesepain.kemoapp.data.remote.EventSocket
import com.kesepain.kemoapp.data.remote.ApiClient
import com.kesepain.kemoapp.data.remote.BridgeBindingException
import com.kesepain.kemoapp.data.remote.BridgeBindingException.Problem
import com.kesepain.kemoapp.data.remote.BridgeCredentials
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.local.LocalHistoryMark
import com.kesepain.kemoapp.data.repo.ConnectionCheckUnavailable
import com.kesepain.kemoapp.data.repo.FileArea
import com.kesepain.kemoapp.data.repo.FileChange
import com.kesepain.kemoapp.data.repo.FilePreviewPayload
import com.kesepain.kemoapp.data.repo.FrameworkOffline
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.data.repo.KemoRepository
import com.kesepain.kemoapp.data.repo.ManagedRunBindingInterrupted
import com.kesepain.kemoapp.data.repo.ManagedRunCursor
import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatAttachmentUi
import com.kesepain.kemoapp.data.stream.ChatMediaUi
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.ChatUsageUi
import com.kesepain.kemoapp.data.stream.GuidanceStatus
import com.kesepain.kemoapp.data.stream.StreamEvent
import com.kesepain.kemoapp.data.stream.ChatContextUpdate
import com.kesepain.kemoapp.data.stream.applyAssistantEvent
import com.kesepain.kemoapp.data.stream.recordAssistantGuidance
import com.kesepain.kemoapp.data.stream.sealUnconfirmed
import com.kesepain.kemoapp.data.stream.withRunEvents
import com.kesepain.kemoapp.data.stream.parseHistoryMessages
import com.kesepain.kemoapp.data.stream.recentHistory
import com.kesepain.kemoapp.data.stream.withdrawalUploads
import com.kesepain.kemoapp.device.DeviceActionCommand
import com.kesepain.kemoapp.device.DeviceActionCoordinator
import com.kesepain.kemoapp.device.DeviceActionReporter
import com.kesepain.kemoapp.security.UnlockManager
import com.kesepain.kemoapp.update.AppAboutUiState
import com.kesepain.kemoapp.update.AppDownloadSource
import com.kesepain.kemoapp.update.AppUpdateRepository
import com.kesepain.kemoapp.update.AppUpdateUiState
import com.kesepain.kemoapp.update.ReleaseCheckResult
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.UUID
import java.io.ByteArrayOutputStream
import java.io.File

private fun JsonElement?.fileListingPath(): String =
    (((this as? JsonObject)?.get("path")) as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun JsonElement?.fileListingPage(): Int =
    (((this as? JsonObject)?.get("pagination") as? JsonObject)?.get("page") as? JsonPrimitive)
        ?.contentOrNull?.toIntOrNull()?.coerceAtLeast(1) ?: 1

private fun appDeviceId(application: Application): String {
    val preferences = application.getSharedPreferences("kemo_device_identity", Context.MODE_PRIVATE)
    preferences.getString("device_id", "")?.takeIf(String::isNotBlank)?.let { return it }
    val androidId = Settings.Secure.getString(application.contentResolver, Settings.Secure.ANDROID_ID)
        .orEmpty().trim().takeIf(String::isNotBlank)
    val value = "android-${androidId ?: UUID.randomUUID()}".take(128)
    preferences.edit().putString("device_id", value).apply()
    return value
}

enum class UiMessageType { Info, Success, Error }

data class UiMessage(val text: String, val type: UiMessageType)

data class AppUiState(
    val preferencesLoaded: Boolean = false,
    val preferences: AppPreferences = AppPreferences(),
    /** A saved profile lets the user enter the local UI without a working bridge connection. */
    val hasSavedAccounts: Boolean = false,
    /** Session-only override used by the connection screen's direct-entry action. */
    val directEntry: Boolean = false,
    /** Changes for every background selection, including when a provider reuses the same URI. */
    val themeBackgroundRevision: Long = 0L,
    /** Monotonic signal consumed by the connection route after saving a verified binding. */
    val connectionSuccessVersion: Long = 0L,
    val configured: Boolean = false,
    val unlocked: Boolean = false,
    val busy: Boolean = false,
    val error: String = "",
    val streaming: Boolean = false,
    val chatEntries: List<ChatEntry> = emptyList(),
    val chatSessionId: String = "",
    val conversationReopening: Boolean = false,
    val conversationRestoring: Boolean = false,
    val chatClosed: Boolean = false,
    val confirmedChatSessionId: String = "",
    val conversations: JsonElement? = null,
    val historyQuery: String = "",
    val historyDate: String? = null,
    val historyTag: Long? = null,
    val historyIssue: Int? = null,
    val tasks: JsonElement? = null,
    val cron: JsonElement? = null,
    val cronIssue: Int? = null,
    val status: JsonElement? = null,
    val chatContext: ChatContextUpdate? = null,
    val expands: JsonElement? = null,
    val senses: JsonElement? = null,
    val expandsIssue: Int? = null,
    val sensesIssue: Int? = null,
    val uploadFiles: JsonElement? = null,
    val generatedFiles: JsonElement? = null,
    val knowledge: JsonElement? = null,
    val knowledgeIssue: Int? = null,
    val models: JsonElement? = null,
    val modelCapabilities: JsonElement? = null,
    val agentConfig: JsonElement? = null,
    val avatarBytes: ByteArray? = null,
    val versions: JsonElement? = null,
    val versionIssue: Int? = null,
    val connectionCheckMessage: Int? = null,
    val connectionIssue: Int? = null,
    val localPasswordConfigured: Boolean = false,
    val pendingChatAttachments: List<ChatAttachmentUi> = emptyList(),
    val retryDraft: ChatEntry? = null,
    val chatAttachmentUploading: Boolean = false,
    val activeRunId: String = "",
    val guidanceSubmitting: Boolean = false,
    val chatStopping: Boolean = false,
) {
    internal fun chatBusy(pending: Set<String>): Boolean =
        conversationReopening || "model" in pending || "conversation:mutation" in pending

    internal val eventSocketTarget: Pair<String, String>?
        get() = if (configured && unlocked && !chatClosed && chatSessionId.isNotBlank() &&
            chatSessionId == confirmedChatSessionId
        ) preferences.currentAccountId to chatSessionId else null
}

internal fun AppUiState.consumeRetryDraft(draft: ChatEntry, restore: Boolean): AppUiState? {
    if (retryDraft !== draft || streaming || chatAttachmentUploading) return null
    if (restore && (chatClosed || pendingChatAttachments.isNotEmpty())) return null
    return copy(retryDraft = null, pendingChatAttachments = if (restore) draft.attachments else pendingChatAttachments)
}

private data class PendingNextTurnGuidance(
    val accountId: String,
    val originRunId: String,
    val entryId: String,
    val text: String,
    val attachments: List<ChatAttachmentUi>,
    val reasoningEffort: String,
)

private data class ConversationTarget(
    val sessionId: String,
    val state: String,
    val rounds: Int,
)

private data class AccountRequestContext(
    val accountId: String,
    val epoch: Long,
)

private data class ChatPersistenceSnapshot(
    val accountId: String,
    val historyJson: String,
    val sessionId: String,
    val activeRunId: String,
)

private fun conversationTarget(payload: JsonElement): ConversationTarget? {
    val session = (payload as? JsonObject)?.get("session") as? JsonObject ?: return null
    val sessionId = (session["session_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    if (sessionId.isBlank() || sessionId.startsWith("kb_")) return null
    return ConversationTarget(
        sessionId = sessionId,
        state = (session["state"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { "open" },
        rounds = ((session["integration_count"] ?: session["rounds"]) as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
    )
}

private fun statusSessionId(payload: JsonElement): String {
    val root = payload as? JsonObject ?: return ""
    fun objectText(parent: String, key: String): String =
        (((root[parent] as? JsonObject)?.get(key)) as? JsonPrimitive)?.contentOrNull.orEmpty()
    return (root["resolved_session_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        .ifBlank { objectText("overview", "session_id") }
        .ifBlank { objectText("runtime", "session_id") }
}

private fun latestOpenConversationTarget(payload: JsonElement): ConversationTarget? {
    val sessions = (payload as? JsonObject)?.get("sessions") as? JsonArray ?: return null
    return sessions.asSequence().mapNotNull { value ->
        val session = value as? JsonObject ?: return@mapNotNull null
        val sessionId = (session["session_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val state = (session["state"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { "open" }
        if (sessionId.isBlank() || sessionId.startsWith("kb_") || state.equals("closed", ignoreCase = true)) return@mapNotNull null
        ConversationTarget(
            sessionId = sessionId,
            state = state,
            rounds = ((session["integration_count"] ?: session["rounds"]) as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        )
    }.firstOrNull()
}

class MainViewModel(application: Application) : AndroidViewModel(application), DefaultLifecycleObserver {
    private val prefs = Prefs(application)
    private val repo = KemoRepository(application)
    internal fun mobile(accountId: String) = repo.Mobile(accountId)
    private val deviceId = appDeviceId(application)
    private val _state = MutableStateFlow(AppUiState())
    private val _messages = MutableSharedFlow<UiMessage>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val _pendingKeys = MutableStateFlow<Set<String>>(emptySet())
    private val appUpdateRepository = AppUpdateRepository(application)
    private val _appAbout = MutableStateFlow(AppAboutUiState())
    private val unlockManager = UnlockManager(
        autoLockMinutes = { _state.value.preferences.autoLockMinutes },
        canAutoLock = { _state.value.localPasswordConfigured },
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()
    val pendingKeys: StateFlow<Set<String>> = _pendingKeys.asStateFlow()
    val appAbout: StateFlow<AppAboutUiState> = _appAbout.asStateFlow()
    private var eventSocket: EventSocket? = null
    private var socketStartGeneration: Long = 0L
    private var observedAccountId: String? = null
    private var accountEpoch = 0L
    private var accountRestoreJob: Job? = null
    private var reconnectingAccountId: String = ""
    private var lastForegroundReconnectAt: Long = 0L
    private var chatJob: Job? = null
    /** Account that owns [chatJob]; used to keep late cleanup from touching a newer account. */
    private var chatJobAccountId: String = ""
    private var persistChatJob: Job? = null
    private var accountSwitchGeneration: Long = 0L
    private var accountSwitchJob: Job? = null
    /**
     * Guidance that has been queued locally while a run is stopping.  Keep it
     * account-scoped: switching away from an unreachable LAN account must not
     * block the user from selecting another account, and a late completion from
     * one account must never consume guidance belonging to another account.
     */
    private val pendingNextTurnGuidance = mutableMapOf<String, PendingNextTurnGuidance>()
    private val recentNotifications = mutableMapOf<String, Long>()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        viewModelScope.launch {
            prefs.flow.collectLatest { values ->
                val account = values.accounts.firstOrNull { it.id == values.currentAccountId }
                val localPasswordConfigured = account != null && repo.appPasswordConfigured(account.id)
                val hasSavedAccounts = values.accounts.isNotEmpty()
                val accountId = account?.id.orEmpty()
                val accountChanged = observedAccountId != accountId
                if (accountChanged) {
                    observedAccountId = accountId
                    accountEpoch += 1L
                    detachLocalAccountRuntime()
                }
                _state.update { current ->
                    if (accountChanged) {
                        val restored = runCatching {
                            ApiClient.json.decodeFromString<List<ChatEntry>>(values.chatHistoryJson)
                        }.getOrDefault(emptyList()).recentHistory()
                        current.copy(
                            preferencesLoaded = true,
                            preferences = values,
                            hasSavedAccounts = hasSavedAccounts,
                            configured = false,
                            localPasswordConfigured = localPasswordConfigured,
                            connectionIssue = if (account?.peerId == "") R.string.feedback_bridge_binding_required else null,
                            chatEntries = restored,
                            retryDraft = null,
                            chatSessionId = values.chatSessionId.ifBlank { "app-${UUID.randomUUID()}" },
                            conversationReopening = false,
                            conversationRestoring = false,
                            chatClosed = false,
                            confirmedChatSessionId = "",
                            streaming = values.chatActiveRunId.isNotBlank(),
                            activeRunId = values.chatActiveRunId,
                            guidanceSubmitting = false,
                            chatStopping = false,
                            pendingChatAttachments = emptyList(),
                            chatAttachmentUploading = false,
                            conversations = null,
                            historyQuery = "", historyDate = null, historyTag = null,
                            historyIssue = null,
                            tasks = null,
                            cron = null,
                            cronIssue = null,
                            status = null,
                            chatContext = null,
                            expands = null,
                            senses = null,
                            expandsIssue = null,
                            sensesIssue = null,
                            uploadFiles = null,
                            generatedFiles = null,
                            knowledge = null,
                            knowledgeIssue = null,
                            models = null,
                            modelCapabilities = null,
                            agentConfig = null,
                            avatarBytes = null,
                            versions = null,
                            versionIssue = null,
                            connectionCheckMessage = null,
                            error = "",
                        )
                    } else current.copy(
                        preferences = values,
                        hasSavedAccounts = hasSavedAccounts,
                        localPasswordConfigured = localPasswordConfigured,
                    )
                }
                if (accountChanged) {
                    if (!localPasswordConfigured && (hasSavedAccounts || _state.value.directEntry)) unlockManager.unlock()
                    if (account != null) scheduleAccountReconnect(account.id, accountEpoch)
                }
                if (values.chatSessionId.isBlank() && _state.value.chatSessionId.isNotBlank()) {
                    persistChatNow(accountId)
                }
            }
        }
        viewModelScope.launch {
            unlockManager.unlocked.collect { unlocked -> _state.update { it.copy(unlocked = unlocked) } }
        }
        viewModelScope.launch {
            _state.map { it.eventSocketTarget }.distinctUntilChanged().collectLatest { selection ->
                stopEventSocket()
                if (selection != null) startSocket(selection.first, selection.second)
            }
        }
        repo.onBindingRejected = { accountId, credentials, problem ->
            viewModelScope.launch { markBindingRejected(accountId, credentials, problem) }
        }
    }

    /** Recheck the selected binding on foregrounding, without replacing credentials. */
    override fun onStart(owner: LifecycleOwner) {
        val now = System.currentTimeMillis()
        if (now - lastForegroundReconnectAt < FOREGROUND_RECONNECT_COOLDOWN_MS) return
        lastForegroundReconnectAt = now
        val accountId = _state.value.preferences.currentAccountId
        if (accountId.isNotBlank()) {
            scheduleAccountReconnect(accountId, accountEpoch)
        }
    }

    fun enterAppDirectly() {
        _state.update { it.copy(directEntry = true, error = "") }
        unlockManager.unlock()
    }

    fun connect(displayName: String, baseUrl: String, peerId: String, connectionKey: String) =
        connectInternal(null, displayName, baseUrl, peerId, connectionKey)

    fun reconnectAccount(accountId: String, displayName: String, baseUrl: String, peerId: String, connectionKey: String) =
        connectInternal(accountId, displayName, baseUrl, peerId, connectionKey)

    private fun connectInternal(
        editingAccountId: String?,
        displayName: String,
        baseUrl: String,
        peerId: String,
        connectionKey: String,
    ) = launchBusy("bridge:connect", failureMessage = R.string.feedback_bridge_unreachable) {
        val currentId = _state.value.preferences.currentAccountId
        val connected = repo.bindAccount(displayName, baseUrl, peerId, connectionKey, editingAccountId)
        if (currentId.isNotBlank() && currentId != connected.id) {
            val outgoing = captureChatPersistenceSnapshot(currentId)
            prefs.switchCurrentAccount(
                targetAccountId = connected.id,
                outgoingAccountId = outgoing?.accountId.orEmpty(),
                historyJson = outgoing?.historyJson ?: "[]",
                sessionId = outgoing?.sessionId.orEmpty(),
                activeRunId = outgoing?.activeRunId.orEmpty(),
            )
        } else if (currentId == connected.id) {
            refreshCurrentBinding(connected.id)
        }
        _state.update {
            it.copy(connectionSuccessVersion = it.connectionSuccessVersion + 1L, error = "")
        }
    }

    private fun refreshCurrentBinding(accountId: String) {
        accountRestoreJob?.cancel()
        accountRestoreJob = null
        stopEventSocket()
        _state.update { it.copy(configured = false, connectionIssue = null, connectionCheckMessage = null) }
        scheduleAccountReconnect(accountId, accountEpoch)
    }

    fun unlockWithPassword(value: String) {
        viewModelScope.launch {
            val account = currentAccount() ?: return@launch
            if (repo.verifyAppPassword(account.id, value)) unlockManager.unlock() else _state.update { it.copy(error = getApplication<Application>().getString(R.string.error_generic)) }
        }
    }

    fun unlockWithBiometric() { unlockManager.unlock() }
    fun lock() {
        if (_state.value.localPasswordConfigured) unlockManager.lock()
    }

    suspend fun sendChat(prompt: String, reasoningEffort: String, expected: AppUiState): Boolean {
        val request = accountRequestContext()
        if (request.accountId != expected.preferences.currentAccountId || expected.chatSessionId != _state.value.chatSessionId ||
            expected.activeRunId != _state.value.activeRunId
        ) return false
        return _state.acceptChat(
            prompt, pendingKeys, isCurrent = { isCurrentAccountRequest(request) },
            reopen = { id -> repo.reopenConversation(id, conversationClientId(), request.accountId) },
            onFailure = { failure ->
                val app = getApplication<Application>()
                val message = when (failure) {
                    is BridgeBindingException -> app.getString(failure.problem.messageRes())
                    is BridgeHttpException -> {
                        val reason = when (failure.status) {
                            404 -> R.string.history_missing
                            409 -> R.string.history_in_use
                            else -> R.string.error_generic
                        }
                        val code = failure.code?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,80}")) }
                        app.getString(reason) + " (HTTP ${failure.status})" + code?.let { " $it" }.orEmpty()
                    }
                    is java.io.IOException -> app.getString(R.string.feedback_bridge_unreachable)
                    else -> app.getString(R.string.history_reopen_invalid)
                }
                _state.update { it.copy(error = message) }
                _messages.tryEmit(UiMessage(message, UiMessageType.Error))
            },
        ) { snapshot ->
            if (snapshot.streaming) submitGuidance(prompt, reasoningEffort, snapshot.pendingChatAttachments)
            else startChat(prompt, reasoningEffort, snapshot.pendingChatAttachments)
        }
    }

    private fun submitGuidance(prompt: String, reasoningEffort: String, attachments: List<ChatAttachmentUi>) {
        val snapshot = _state.value
        val runId = snapshot.activeRunId
        val requestContext = accountRequestContext()
        if (!snapshot.streaming || runId.isBlank() || snapshot.guidanceSubmitting) return
        val entryId = "guidance-${UUID.randomUUID()}"
        val entry = ChatEntry(
            id = entryId,
            role = ChatRole.GUIDANCE,
            text = prompt,
            attachments = attachments,
            guidanceStatus = if (snapshot.chatStopping) GuidanceStatus.QUEUED else GuidanceStatus.SUBMITTING,
        )
        _state.update {
            it.copy(
                chatEntries = (it.chatEntries.map { item ->
                    if (item.id == runId && !snapshot.chatStopping) item.recordAssistantGuidance(entryId) else item
                } + entry.copy(processOwnerId = if (snapshot.chatStopping) "" else runId)).recentHistory(),
                pendingChatAttachments = emptyList(),
                guidanceSubmitting = !snapshot.chatStopping,
                error = "",
            )
        }
        if (snapshot.chatStopping) {
            pendingNextTurnGuidance[snapshot.preferences.currentAccountId] = PendingNextTurnGuidance(
                accountId = snapshot.preferences.currentAccountId,
                originRunId = runId,
                entryId = entryId,
                text = prompt,
                attachments = attachments,
                reasoningEffort = reasoningEffort,
            )
            emitMessage(R.string.feedback_guidance_queued, UiMessageType.Info)
            scheduleChatPersist()
            return
        }
        scheduleChatPersist()
        viewModelScope.launch {
            runCatching {
                repo.submitGuidance(runId, snapshot.chatSessionId, prompt, entryId, attachments.map { it.path }, requestContext.accountId)
            }.onSuccess { value ->
                if (!isCurrentAccountRequest(requestContext)) return@onSuccess
                val status = ((value as? JsonObject)?.get("status") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val queued = status == "queued_next_turn"
                if (queued) {
                    pendingNextTurnGuidance[snapshot.preferences.currentAccountId] = PendingNextTurnGuidance(
                        accountId = snapshot.preferences.currentAccountId,
                        originRunId = runId,
                        entryId = entryId,
                        text = prompt,
                        attachments = attachments,
                        reasoningEffort = reasoningEffort,
                    )
                }
                _state.update { current ->
                    current.copy(
                        guidanceSubmitting = false,
                        chatEntries = current.chatEntries.map { item ->
                            if (item.id == entryId) item.copy(guidanceStatus = if (queued) GuidanceStatus.QUEUED else GuidanceStatus.ACCEPTED) else item
                        },
                    )
                }
                emitMessage(if (queued) R.string.feedback_guidance_queued else R.string.feedback_guidance_sent, UiMessageType.Success)
            }.onFailure { failure ->
                if (!isCurrentAccountRequest(requestContext)) return@onFailure
                if (failure is BridgeHttpException && failure.status == 404) {
                    pendingNextTurnGuidance[snapshot.preferences.currentAccountId] = PendingNextTurnGuidance(
                        accountId = snapshot.preferences.currentAccountId,
                        originRunId = runId,
                        entryId = entryId,
                        text = prompt,
                        attachments = attachments,
                        reasoningEffort = reasoningEffort,
                    )
                    _state.update { current ->
                        current.copy(
                            guidanceSubmitting = false,
                            chatEntries = current.chatEntries.map { item ->
                                if (item.id == entryId) item.copy(guidanceStatus = GuidanceStatus.QUEUED) else item
                            },
                        )
                    }
                    emitMessage(R.string.feedback_guidance_queued, UiMessageType.Info)
                } else {
                    _state.update { current ->
                        current.copy(
                            guidanceSubmitting = false,
                            pendingChatAttachments = (current.pendingChatAttachments + attachments).distinctBy { it.path },
                            chatEntries = current.chatEntries.map { item ->
                                if (item.id == entryId) item.copy(guidanceStatus = GuidanceStatus.ERROR) else item
                            },
                            error = getApplication<Application>().getString(R.string.error_generic),
                        )
                    }
                    emitMessage(R.string.feedback_guidance_failed, UiMessageType.Error)
                }
            }
            scheduleChatPersist()
        }
    }

    fun stopChat() {
        val snapshot = _state.value
        val requestContext = accountRequestContext()
        val runId = snapshot.activeRunId
        val sessionId = snapshot.chatSessionId
        if (!snapshot.streaming || snapshot.chatStopping || runId.isBlank() || sessionId.isBlank()) return
        _state.update { it.copy(chatStopping = true, error = "") }
        viewModelScope.launch {
            runCatching { repo.cancelRun(runId, sessionId, requestContext.accountId) }
                .onSuccess {
                    if (isCurrentAccountRequest(requestContext) && _state.value.activeRunId == runId) {
                        emitMessage(R.string.feedback_stop_requested, UiMessageType.Info)
                    }
                }
                .onFailure {
                    if (isCurrentAccountRequest(requestContext) && _state.value.activeRunId == runId) {
                        _state.update { current -> current.copy(chatStopping = false, error = getApplication<Application>().getString(R.string.error_generic)) }
                        emitMessage(R.string.feedback_stop_failed, UiMessageType.Error)
                    }
                }
        }
    }

    private fun startChat(
        prompt: String,
        reasoningEffort: String,
        pendingAttachments: List<ChatAttachmentUi>,
        reuseUserEntryId: String? = null,
        retryOf: ChatEntry? = null,
    ) {
        val requestContext = accountRequestContext()
        if (requestContext.accountId.isBlank()) return
        val assistantId = UUID.randomUUID().toString()
        val sessionId = _state.value.chatSessionId.ifBlank { "app-${UUID.randomUUID()}" }
        val startedAt = System.currentTimeMillis()
        val userEntry = ChatEntry(reuseUserEntryId ?: "user-$startedAt", ChatRole.USER, text = prompt, attachments = pendingAttachments)
        val assistantEntry = ChatEntry(assistantId, ChatRole.ASSISTANT, startedAtMs = startedAt)
        _state.update {
            val entries = if (reuseUserEntryId == null) {
                it.chatEntries + userEntry
            } else {
                it.chatEntries.map { entry -> if (entry.id == reuseUserEntryId) userEntry else entry }
            }
            it.copy(
                chatEntries = (entries + assistantEntry).recentHistory(),
                chatSessionId = sessionId,
                chatClosed = false,
                streaming = true,
                activeRunId = assistantId,
                chatStopping = false,
                guidanceSubmitting = false,
                error = "",
                pendingChatAttachments = emptyList(),
            )
        }
        scheduleChatPersist(requestContext)
        // Persist the detached run identity before opening the network stream.
        // If Android kills the process immediately afterwards, the next launch
        // can still retrieve the bridge snapshot instead of losing the run.
        val initialPersistence = captureChatPersistenceSnapshot(requestContext.accountId)
        viewModelScope.launch {
            if (initialPersistence != null && isCurrentAccountRequest(requestContext)) {
                persistChatSnapshot(initialPersistence)
            }
        }
        // This request is initiated while the App is visible. Promote the process
        // before launching the stream so Android/ColorOS cannot suspend the socket
        // merely because the user backgrounds the Activity or turns the screen off.
        ChatKeepAliveService.start(getApplication())
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val ownerJob = currentCoroutineContext()[Job]
            try {
                var streamFailed = false
                var terminalStatus = ""
                val result = runCatching {
                    coroutineScope {
                        val events = Channel<StreamEvent>(Channel.UNLIMITED)
                        val renderer = launch {
                            while (true) {
                                val first = events.receiveCatching().getOrNull() ?: break
                                val batch = mutableListOf(first)
                                delay(STREAM_RENDER_INTERVAL_MS)
                                while (true) batch += events.tryReceive().getOrNull() ?: break
                                applyStreamEvents(assistantId, batch, requestContext)
                            }
                        }
                        try {
                            repo.streamChat(
                                prompt,
                                sessionId,
                                assistantId,
                                conversationClientId(),
                                pendingAttachments.map { it.path },
                                reasoningEffort,
                                accountId = requestContext.accountId,
                            ) { event ->
                                if (isCurrentAccountRequest(requestContext) && _state.value.activeRunId == assistantId) {
                                    if (event is StreamEvent.Error) streamFailed = true
                                    if (event is StreamEvent.Done && event.status.isNotBlank()) terminalStatus = event.status
                                    events.trySend(event)
                                }
                            }
                        } finally {
                            events.close()
                            renderer.join()
                        }
                    }
                }
                // runCatching also catches CancellationException. Never allow a
                // cancelled old-account stream to execute normal completion logic.
                currentCoroutineContext().ensureActive()
                if (!isCurrentAccountRequest(requestContext) || _state.value.activeRunId != assistantId) return@launch
                if (result.exceptionOrNull() is ManagedRunBindingInterrupted) {
                    persistChatNow(requestContext.accountId)
                    if (isCurrentAccountRequest(requestContext)) ChatKeepAliveService.stop(getApplication())
                    return@launch
                }
                val wasStopping = terminalStatus == "cancelled" ||
                    (terminalStatus.isBlank() && _state.value.chatStopping)
                val failed = !wasStopping && (result.isFailure || streamFailed || terminalStatus in setOf("failed", "interrupted"))
                val failureText = getApplication<Application>().getString(R.string.chat_transport_failed)
                val emptyText = getApplication<Application>().getString(R.string.chat_empty_response)
                val stoppedText = getApplication<Application>().getString(R.string.chat_stopped)
                val finishedAt = System.currentTimeMillis()
                _state.update { current ->
                    if (current.preferences.currentAccountId != requestContext.accountId ||
                        accountEpoch != requestContext.epoch ||
                        current.activeRunId != assistantId
                    ) return@update current
                    current.copy(
                        streaming = false,
                        activeRunId = if (current.activeRunId == assistantId) "" else current.activeRunId,
                        chatStopping = false,
                        guidanceSubmitting = false,
                        error = if (failed) failureText else current.error,
                    retryDraft = if (failed && current.chatSessionId == sessionId && retryOf != null) retryOf else current.retryDraft,
                        chatEntries = current.chatEntries.map { entry ->
                            if (entry.role == ChatRole.GUIDANCE && entry.guidanceStatus == GuidanceStatus.ACCEPTED) {
                                entry.copy(guidanceStatus = GuidanceStatus.COMPLETED)
                            } else if (entry.id != assistantId) entry
                            else {
                                val hasVisibleContent = entry.text.isNotBlank() || entry.reasoning.isNotBlank() || entry.tools.isNotEmpty() || entry.media.isNotEmpty()
                                entry.copy(
                                    text = when {
                                        failed && !hasVisibleContent -> failureText
                                        wasStopping && !hasVisibleContent -> stoppedText
                                        !hasVisibleContent -> emptyText
                                        else -> entry.text
                                    },
                                    assistantFinal = entry.assistantFinal.takeUnless { failed || wasStopping },
                                    tools = entry.tools.map { it.sealUnconfirmed(finishedAt) },
                                    usage = (entry.usage ?: ChatUsageUi()).copy(
                                        elapsedMs = entry.usage?.elapsedMs?.takeIf { it > 0 }
                                            ?: (finishedAt - entry.startedAtMs).coerceAtLeast(0),
                                    ),
                                )
                            }
                        }
                    )
                }
                if (!isCurrentAccountRequest(requestContext)) return@launch
                persistChatNow(requestContext.accountId)
                if (failed) {
                    _messages.emit(UiMessage(failureText, UiMessageType.Error))
                } else if (!wasStopping) {
                    val entry = _state.value.chatEntries.firstOrNull { it.id == assistantId }
                    val reply = entry?.assistantFinal?.text ?: entry?.text.orEmpty()
                    postNotification(
                        key = "conversation:$sessionId",
                        channel = KemoApp.CHAT_CHANNEL,
                        title = getApplication<Application>().getString(R.string.notification_chat_complete_title),
                        text = getApplication<Application>().getString(
                            R.string.notification_chat_complete_body,
                            prompt.take(48).ifBlank { reply.take(48).ifBlank { getApplication<Application>().getString(R.string.app_name) } },
                        ),
                        openTasks = false,
                    )
                }
                loadStatusForAccount(requestContext.accountId, sessionId, requestContext.epoch)
                if (!isCurrentAccountRequest(requestContext)) return@launch
                val queued = pendingNextTurnGuidance[requestContext.accountId]
                    ?.takeIf { it.originRunId == assistantId }
                if (queued != null) pendingNextTurnGuidance.remove(requestContext.accountId)
                if (queued != null) {
                    startChat(
                        prompt = queued.text,
                        reasoningEffort = queued.reasoningEffort,
                        pendingAttachments = queued.attachments,
                        reuseUserEntryId = queued.entryId,
                    )
                }
            } finally {
                // A queued guidance turn sets streaming=true before this finally
                // block, so it keeps the same foreground interval without a gap.
                if (chatJob === ownerJob) {
                    chatJob = null
                    chatJobAccountId = ""
                    if (!_state.value.streaming) ChatKeepAliveService.stop(getApplication())
                }
            }
        }
        chatJob = job
        chatJobAccountId = requestContext.accountId
        job.start()
    }

    fun takeRetryDraft(draft: ChatEntry, restore: Boolean): Boolean {
        val current = _state.value
        val next = current.consumeRetryDraft(draft, restore) ?: return false
        return _state.compareAndSet(current, next)
    }

    fun retryLastResponse(reasoningEffort: String) {
        withdrawLastRound(R.string.feedback_regenerate_unavailable) { lastUser ->
            startChat(lastUser.text, reasoningEffort, lastUser.attachments, retryOf = lastUser)
        }
    }

    fun undoLastRound(onRestored: (String) -> Unit) {
        if (!_state.value.chatSessionId.startsWith("app-") || _state.value.pendingChatAttachments.isNotEmpty()) return
        withdrawLastRound(R.string.tablet_undo_unavailable) { lastUser ->
            onRestored(lastUser.text)
            loadStatusInternal()
        }
    }

    private fun withdrawLastRound(failureMessage: Int, after: suspend (ChatEntry) -> Unit) {
        val snapshot = _state.value
        if (snapshot.streaming || snapshot.chatClosed || snapshot.chatAttachmentUploading || snapshot.pendingChatAttachments.isNotEmpty() || snapshot.retryDraft != null) return
        val userIndex = snapshot.chatEntries.indexOfLast { it.role == ChatRole.USER }
        val lastUser = snapshot.chatEntries.getOrNull(userIndex)
        val sessionId = snapshot.chatSessionId
        if (userIndex < 0 || lastUser == null || (lastUser.text.isBlank() && lastUser.attachments.isEmpty()) || sessionId.isBlank()) {
            emitMessage(failureMessage, UiMessageType.Info)
            return
        }
        launchBusy("conversation:mutation", failureMessage = failureMessage) {
            val request = accountRequestContext()
            val history = repo.conversationMessages(sessionId, accountId = request.accountId) as? JsonObject
            val pagination = history?.get("pagination") as? JsonObject
            val count = (pagination?.get("integration_count") as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            require(count != null && count > 0)
            fun current() = isCurrentAccountRequest(request) && _state.value.chatSessionId == sessionId &&
                !_state.value.streaming && _state.value.chatEntries.lastOrNull { it.role == ChatRole.USER }?.id == lastUser.id
            suspend fun reconcile(payload: JsonElement? = null) {
                if (!current()) return
                _state.update { it.copy(retryDraft = lastUser) }
                val latest = payload ?: repo.conversationMessages(sessionId, accountId = request.accountId)
                val refreshed = withContext(Dispatchers.Default) { parseHistoryMessages(latest, sessionId) }
                if (!current()) return
                _state.update { it.copy(chatEntries = refreshed.recentHistory(), chatContext = null, status = null) }
                emitMessage(R.string.m_changed, UiMessageType.Info)
                persistChatNow(request.accountId)
                loadStatusInternal()
            }
            val remote = withContext(Dispatchers.Default) {
                parseHistoryMessages(requireNotNull(history), sessionId).lastOrNull { it.role == ChatRole.USER }
            }
            if (!current()) return@launchBusy
            val localTurn = lastUser.integrationId.ifBlank {
                snapshot.chatEntries.getOrNull(userIndex + 1)?.takeIf { it.role == ChatRole.ASSISTANT }?.integrationId.orEmpty()
            }
            if (localTurn.isBlank() || remote?.integrationId != localTurn || remote.text != lastUser.text) {
                reconcile(requireNotNull(history))
                return@launchBusy
            }
            val files = withdrawalUploads(requireNotNull(history), localTurn, lastUser.attachments)
            if (files == null) {
                emitMessage(R.string.m_attachments, UiMessageType.Error)
                return@launchBusy
            }
            val result = try {
                repo.withdrawIntegration(sessionId, localTurn, count, lastUser.text, request.accountId, files) as? JsonObject
            } catch (failure: BridgeHttpException) {
                if (failure.status != 409) throw failure
                reconcile()
                return@launchBusy
            }
            check(result?.get("withdrawn") == JsonPrimitive(true) && result["session_id"] == JsonPrimitive(sessionId) &&
                result["integration_id"] == JsonPrimitive(localTurn))
            if (!current()) return@launchBusy
            _state.update { current ->
                current.copy(
                    chatEntries = current.chatEntries.takeWhile { it.id != lastUser.id },
                    chatClosed = false,
                    pendingChatAttachments = lastUser.attachments,
                    status = null,
                    chatContext = null,
                    error = "",
                )
            }
            persistChatNow(request.accountId)
            if (isCurrentAccountRequest(request) && _state.value.chatSessionId == sessionId) after(lastUser)
        }
    }

    fun reportCopied() = emitMessage(R.string.feedback_copied, UiMessageType.Success)

    fun addChatAttachment(uri: Uri) {
        if ("conversation:mutation" in _pendingKeys.value) return
        if (!_state.value.configured || _state.value.conversationReopening || _state.value.chatAttachmentUploading) return
        val request = accountRequestContext()
        viewModelScope.launch {
            _state.update { it.copy(chatAttachmentUploading = true, error = "") }
            runCatching {
                require(_state.value.pendingChatAttachments.size < 20) { "单轮最多添加 20 个文件" }
                val result = repo.uploadFile(uri, request.accountId)
                if (!isCurrentAccountRequest(request)) return@launch
                val root = result as? JsonObject ?: error("上传响应无效")
                val path = (root["relative_path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                require(path.isNotBlank()) { "上传响应缺少文件路径" }
                val name = path.substringAfterLast('/').substringAfterLast('\\')
                val mimeType = (root["mime_type"] as? JsonPrimitive)?.contentOrNull
                    ?: getApplication<Application>().contentResolver.getType(uri)
                    ?: "application/octet-stream"
                val mediaKind = (root["media_kind"] as? JsonPrimitive)?.contentOrNull
                    ?: when {
                        mimeType.startsWith("image/") -> "image"
                        mimeType.startsWith("audio/") -> "audio"
                        mimeType.startsWith("video/") -> "video"
                        else -> "file"
                    }
                val size = ((root["size_bytes"] ?: root["size"]) as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
                _state.update { current ->
                    current.copy(
                        pendingChatAttachments = (
                            current.pendingChatAttachments + ChatAttachmentUi(
                                name = name,
                                path = path,
                                mimeType = mimeType,
                                mediaKind = mediaKind,
                                size = size,
                                checksum = ((root["checksum_sha256"] ?: root["sha256"]) as? JsonPrimitive)?.contentOrNull.orEmpty(),
                        localUri = uri.toString(),
                            )
                            ).distinctBy { it.path },
                    )
                }
            }.onFailure {
                currentCoroutineContext().ensureActive()
                if (!isCurrentAccountRequest(request)) return@launch
                _state.update { it.copy(error = getApplication<Application>().getString(R.string.error_generic)) }
                emitMessage(R.string.feedback_attachment_failed, UiMessageType.Error)
            }
            _state.update { it.copy(chatAttachmentUploading = false) }
        }
    }

    fun removeChatAttachment(path: String) = _state.update { current ->
        if (current.conversationReopening) current else current.copy(pendingChatAttachments = current.pendingChatAttachments.filterNot { it.path == path })
    }

    private fun applyStreamEvents(
        entryId: String,
        events: List<StreamEvent>,
        requestContext: AccountRequestContext? = null,
    ) {
        if (events.isEmpty()) return
        if (requestContext != null &&
            (!isCurrentAccountRequest(requestContext) || _state.value.activeRunId != entryId)
        ) return
        val now = System.currentTimeMillis()
        _state.update { current ->
            if (requestContext != null &&
                (current.preferences.currentAccountId != requestContext.accountId ||
                    accountEpoch != requestContext.epoch ||
                    current.activeRunId != entryId)
            ) return@update current
            val confirmed = events.any { event ->
                event !is StreamEvent.Error && (event !is StreamEvent.Done || event.status == "completed")
            }
            current.copy(
                confirmedChatSessionId = if (confirmed) current.chatSessionId else current.confirmedChatSessionId,
                chatContext = current.chatContext.withRunEvents(current.chatSessionId, events),
                chatEntries = current.chatEntries.map { entry ->
                    if (entry.id != entryId) entry else events.fold(entry) { value, event -> value.applyAssistantEvent(event, now) }
                },
            )
        }
        if (requestContext == null || isCurrentAccountRequest(requestContext)) {
            scheduleChatPersist(requestContext)
        }
    }

    fun loadChatMedia(assetId: String, path: String) {
        val requestContext = accountRequestContext()
        val media = _state.value.chatEntries.asSequence()
            .flatMap { it.media.asSequence() }
            .firstOrNull { it.assetId == assetId && it.path == path }
            ?: return
        if (media.loading || media.localUri.isNotBlank()) return
        _state.update { current ->
            current.copy(chatEntries = current.chatEntries.map { entry ->
                entry.copy(media = entry.media.map { item ->
                    if (item.assetId == assetId && item.path == path) item.copy(loading = true, error = "") else item
                })
            })
        }
        viewModelScope.launch {
            val result = runCatching {
                repo.cacheChatMedia(path, media.name, accountId = requestContext.accountId)
            }
            currentCoroutineContext().ensureActive()
            if (!isCurrentAccountRequest(requestContext)) return@launch
            result.onSuccess { uri ->
                _state.update { current ->
                    current.copy(chatEntries = current.chatEntries.map { entry ->
                        entry.copy(media = entry.media.map { item ->
                            if (item.assetId == assetId && item.path == path) item.copy(localUri = uri, loading = false, error = "") else item
                        })
                    })
                }
                scheduleChatPersist(requestContext)
            }.onFailure {
                _state.update { current ->
                    current.copy(chatEntries = current.chatEntries.map { entry ->
                        entry.copy(media = entry.media.map { item ->
                            if (item.assetId == assetId && item.path == path) item.copy(loading = false, error = getApplication<Application>().getString(R.string.media_preview_failed)) else item
                        })
                    })
                }
                emitMessage(R.string.media_preview_failed, UiMessageType.Error)
            }
        }
    }

    fun loadChatAttachment(path: String) {
        val requestContext = accountRequestContext()
        val attachment = _state.value.chatEntries.asSequence()
            .flatMap { it.attachments.asSequence() }
            .firstOrNull { it.path == path }
            ?: return
        if (attachment.loading || attachment.localUri.isNotBlank()) return
        _state.update { current ->
            current.copy(chatEntries = current.chatEntries.map { entry ->
                entry.copy(attachments = entry.attachments.map { item ->
                    if (item.path == path) item.copy(loading = true, error = "") else item
                })
            })
        }
        viewModelScope.launch {
            val result = runCatching {
                repo.cacheChatMedia(path, attachment.name, scope = "upload", accountId = requestContext.accountId)
            }
            currentCoroutineContext().ensureActive()
            if (!isCurrentAccountRequest(requestContext)) return@launch
            result.onSuccess { uri ->
                _state.update { current ->
                    current.copy(chatEntries = current.chatEntries.map { entry ->
                        entry.copy(attachments = entry.attachments.map { item ->
                            if (item.path == path) item.copy(localUri = uri, loading = false, error = "") else item
                        })
                    })
                }
                scheduleChatPersist(requestContext)
            }.onFailure {
                val message = getApplication<Application>().getString(R.string.media_preview_failed)
                _state.update { current ->
                    current.copy(chatEntries = current.chatEntries.map { entry ->
                        entry.copy(attachments = entry.attachments.map { item ->
                            if (item.path == path) item.copy(loading = false, error = message) else item
                        })
                    })
                }
                emitMessage(R.string.media_preview_failed, UiMessageType.Error)
            }
        }
    }

    private fun currentConversationRound(): Int {
        val localRounds = _state.value.chatEntries.count { it.role == ChatRole.USER }
        val root = _state.value.status as? JsonObject
        val runtime = root?.get("runtime") as? JsonObject
        val runtimeContext = runtime?.get("context") as? JsonObject
        val overview = root?.get("overview") as? JsonObject
        val overviewContext = overview?.get("context") as? JsonObject
        val reportedRounds = listOfNotNull(
            (runtimeContext?.get("rounds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull(),
            (overviewContext?.get("rounds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull(),
            (overviewContext?.get("session_total_rounds") as? JsonPrimitive)?.contentOrNull?.toIntOrNull(),
        ).maxOrNull() ?: 0
        return maxOf(localRounds, reportedRounds)
    }

    private fun conversationClientId(): String = "app_$deviceId".take(128)

    fun newConversation() {
        if (_state.value.streaming || _state.value.chatAttachmentUploading || _state.value.chatBusy(_pendingKeys.value)) return
        resetConversationState()
        viewModelScope.launch { persistChatNow() }
        // Ask the bridge for the fresh session snapshot immediately. This keeps
        // the panel populated with zero/initial values without waiting for the
        // next outbound chat request to trigger a status refresh.
        viewModelScope.launch { loadStatusInternal() }
    }

    private fun resetConversationState() {
        _state.update {
            it.copy(
                chatEntries = emptyList(),
                chatSessionId = "app-${UUID.randomUUID()}",
                retryDraft = null,
                chatClosed = false,
                conversationReopening = false,
                conversationRestoring = false,
                confirmedChatSessionId = "",
                pendingChatAttachments = emptyList(),
                chatAttachmentUploading = false,
                activeRunId = "",
                guidanceSubmitting = false,
                chatStopping = false,
                // Runtime/context telemetry belongs to the conversation session.
                // Clear it synchronously so the header and context sheet never
                // display data from the discarded session.
                status = null,
                chatContext = null,
                tasks = null,
                error = "",
            )
        }
    }

    fun clearConversation() {
        if (_state.value.streaming) return
        launchBusy("conversation:mutation", R.string.feedback_conversation_cleared) {
            val sessionId = _state.value.chatSessionId
            if (sessionId.isNotBlank() && (_state.value.chatEntries.isNotEmpty() || currentConversationRound() > 0)) {
                deleteHistorySession(sessionId, accountRequestContext())
            }
            resetConversationState()
            persistChatNow()
            refreshNewConversation(accountRequestContext())
        }
    }

    fun compressConversation() = launchBusy("conversation:mutation") {
        if (_state.value.streaming || _state.value.chatClosed) return@launchBusy
        val sessionId = _state.value.chatSessionId
        require(sessionId.isNotBlank() && _state.value.chatEntries.isNotEmpty())
        repo.compressConversation(sessionId)
        loadStatusInternal()
    }

    fun saveAndNewConversation() = launchBusy("conversation:mutation") {
        if (_state.value.streaming) return@launchBusy
        val request = accountRequestContext()
        val sessionId = _state.value.chatSessionId
        if (sessionId.isNotBlank() && _state.value.chatEntries.isNotEmpty() && !_state.value.chatClosed) {
            val result = repo.closeConversation(sessionId, conversationClientId()) as? JsonObject
            if (result?.get("closed") != JsonPrimitive(true)) throw BridgeHttpException(409, "conversation_in_use")
        }
        if (!isCurrentAccountRequest(request)) return@launchBusy
        resetConversationState()
        persistChatNow()
        refreshNewConversation(request)
    }

    private fun refreshNewConversation(request: AccountRequestContext) {
        viewModelScope.launch { loadStatusInternal(request) }
        viewModelScope.launch { loadConversationsInternal(request = request) }
    }

    fun switchConversation(sessionId: String) = launchBusy("conversation:mutation") {
        if (_state.value.streaming || sessionId.isBlank() || sessionId.startsWith("kb_")) return@launchBusy
        val request = accountRequestContext()
        val payload = try {
            repo.conversationMessages(sessionId, accountId = request.accountId)
        } catch (failure: BridgeHttpException) {
            if (failure.status != 404) throw failure
            prefs.removeHistoryMarks(request.accountId, setOf(sessionId))
            loadConversationsInternal()
            throw BridgeHttpException(404, "conversation_not_found")
        }
        if (!isCurrentAccountRequest(request)) return@launchBusy
        val entries = withContext(Dispatchers.Default) { parseHistoryMessages(payload, sessionId) }
        if (!isCurrentAccountRequest(request) || _state.value.streaming) return@launchBusy
        val closed = (payload as? JsonObject)?.get("state") != JsonPrimitive("open")
        _state.update {
            it.copy(
                chatEntries = entries.recentHistory(), chatSessionId = sessionId, chatClosed = closed,
                conversationReopening = false, conversationRestoring = false,
                retryDraft = null,
                confirmedChatSessionId = sessionId, status = null, chatContext = null, tasks = null, error = "",
            )
        }
        persistChatNow()
        viewModelScope.launch { loadStatusInternal(request) }
    }

    private suspend fun deleteHistorySession(sessionId: String, request: AccountRequestContext) {
        require(!sessionId.startsWith("kb_"))
        val response = repo.deleteConversation(sessionId, conversationClientId(), request.accountId)
        check((response as? JsonObject)?.get("deleted") == JsonPrimitive(true))
        prefs.removeHistoryMarks(request.accountId, setOf(sessionId))
        if (!isCurrentAccountRequest(request)) throw CancellationException()
    }

    fun deleteConversation(sessionId: String) = launchBusy("conversation:mutation", R.string.feedback_history_deleted) {
        if (_state.value.streaming) return@launchBusy
        val request = accountRequestContext()
        deleteHistorySession(sessionId, request)
        if (_state.value.chatSessionId == sessionId) {
            resetConversationState()
            persistChatNow()
            refreshNewConversation(request)
        } else loadConversationsInternal(request = request)
    }

    fun deleteAllConversations() = launchBusy("conversation:mutation") {
        if (_state.value.streaming) return@launchBusy
        val request = accountRequestContext()
        val result = repo.deleteAllConversations(request.accountId) as? JsonObject ?: error("invalid bulk result")
        val deleted = (result["deleted_session_ids"] as? JsonArray)?.mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull
        }?.toSet() ?: error("invalid bulk result")
        fun count(key: String) = (result[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: error("invalid bulk result")
        val skipped = count("skipped_sessions")
        val failed = count("failed_sessions")
        prefs.removeHistoryMarks(request.accountId, deleted)
        if (!isCurrentAccountRequest(request)) return@launchBusy
        if (_state.value.chatSessionId in deleted) {
            resetConversationState()
            persistChatNow()
            refreshNewConversation(request)
        } else loadConversationsInternal(request = request)
        val context = getApplication<Application>()
        val message = if (skipped == 0 && failed == 0) context.getString(R.string.feedback_history_deleted_count, deleted.size)
            else context.getString(R.string.feedback_history_partial, deleted.size, skipped, failed)
        _messages.emit(UiMessage(message, if (skipped + failed == 0) UiMessageType.Success else UiMessageType.Error))
    }

    fun renameConversation(sessionId: String, title: String) =
        launchBusy("conversation:mutation", R.string.feedback_history_renamed) {
            if (_state.value.streaming || sessionId.startsWith("kb_")) return@launchBusy
            val request = accountRequestContext()
            val value = title.trim()
            require(value.isNotEmpty() && value.codePointCount(0, value.length) <= 80)
            repo.renameConversation(sessionId, value, request.accountId)
            prefs.renameHistoryMark(request.accountId, sessionId, value)
            if (isCurrentAccountRequest(request)) loadConversationsInternal()
        }

    fun toggleHistoryMark(sessionId: String, snapshot: LocalHistoryMark, pin: Boolean) {
        val request = accountRequestContext()
        if (request.accountId.isBlank() || sessionId.isBlank() || sessionId.startsWith("kb_")) return
        viewModelScope.launch { prefs.toggleHistoryMark(request.accountId, sessionId, snapshot, pin) }
    }

    fun loadDashboard() {
        if (!_state.value.configured || accountRestoreJob?.isActive == true) return
        val request = accountRequestContext()
        viewModelScope.launch {
            coroutineScope {
                launch { loadTasksInternal(request) }
                launch { loadStatusInternal(request) }
                launch { loadModulesInternal(request) }
                launch { loadAgentConfigInternal(request) }
            }
        }
    }

    fun loadTasks() = launchBusy("refresh:tasks") { loadTasksInternal() }
    fun refreshTabletPlans() = viewModelScope.launch {
        val request = accountRequestContext()
        val sessionId = _state.value.chatSessionId
        loadSessionPlans(request, sessionId)
    }
    fun loadCron() = launchBusy("refresh:cron") { loadCronInternal(accountRequestContext()) }
    fun earlierTurns(before: Long) = launchBusy("history:earlier") {
        val request = accountRequestContext()
        val snapshot = _state.value
        val session = snapshot.chatSessionId
        if (before <= 0 || snapshot.chatEntries.firstOrNull()?.earlierCursor != before) return@launchBusy
        val payload = mobile(request.accountId).earlier(session, before)
        val older = withContext(Dispatchers.Default) { parseHistoryMessages(payload, session) }
        check(older.isNotEmpty() && older.first().earlierCursor < before)
        if (!isCurrentAccountRequest(request)) return@launchBusy
        _state.update { current ->
            if (current.chatSessionId != session || current.chatEntries.firstOrNull()?.earlierCursor != before) current
            else {
                val ids = current.chatEntries.mapTo(hashSetOf()) { it.id }
                val distinct = older.filterNot { it.id in ids }
                val combined = distinct + current.chatEntries.first().copy(earlierCursor = 0L) + current.chatEntries.drop(1)
                current.copy(chatEntries = listOf(combined.first().copy(earlierCursor = older.first().earlierCursor)) + combined.drop(1))
            }
        }
    }

    fun filterHistory(query: String, date: String?, tag: Long?) {
        viewModelScope.launch { loadConversationsInternal(query, date = date, tag = tag) }
    }

    fun loadConversations(query: String, append: Boolean) {
        viewModelScope.launch { loadConversationsInternal(query, append = append) }
    }
    fun loadStatus() = launchBusy("refresh:status") { loadStatusInternal() }
    fun loadModules() = launchBusy("refresh:modules") { loadModulesInternal() }
    fun loadFiles(scope: String, path: String, page: Int = 1) = launchBusy("refresh:files:$scope") {
        loadFileDirectory(scope, path, page, refresh = true)
    }
    fun uploadFile(uri: Uri) = launchBusy("upload", R.string.feedback_uploaded) {
        val request = accountRequestContext()
        repo.uploadFile(uri, request.accountId)
        if (isCurrentAccountRequest(request)) loadFileDirectory("upload", "", 1, refresh = true)
    }
    fun loadKnowledge() = launchBusy("refresh:knowledge") { loadKnowledgeInternal(accountRequestContext()) }

    suspend fun readSkills(accountId: String): JsonElement = repo.skills(accountId)
    suspend fun readTokenUsage(group: String, accountId: String): JsonElement = repo.tokenUsage(group, accountId)
    suspend fun readArtifacts(accountId: String): JsonElement = repo.artifacts(accountId)

    suspend fun revokeArtifact(id: String, accountId: String) {
        repo.revokeArtifact(id, accountId)
    }

    private suspend fun loadKnowledgeInternal(request: AccountRequestContext) {
        loadReference(request, { repo.knowledge(request.accountId) }) { value, issue ->
            copy(knowledge = value ?: knowledge, knowledgeIssue = issue)
        }
    }

    suspend fun readCronDetail(id: String): JsonElement {
        val request = accountRequestContext()
        return repo.cronDetail(id, request.accountId).also {
            if (!isCurrentAccountRequest(request)) throw CancellationException()
        }
    }
    fun loadModels(refresh: Boolean = false) = launchBusy("refresh:models") { loadValue({ repo.models(refresh) }) { value -> copy(models = value) } }
    fun loadAgentConfig() = launchBusy("refresh:config") { loadAgentConfigInternal() }
    fun loadModelCapabilities(model: String, refresh: Boolean = false) {
        val normalized = model.trim()
        if (normalized.isBlank()) {
            _state.update { it.copy(modelCapabilities = null) }
            return
        }
        val loadedModel = ((_state.value.modelCapabilities as? JsonObject)?.get("model") as? JsonPrimitive)
            ?.contentOrNull.orEmpty()
        if (!refresh && loadedModel == normalized) return
        launchBusy("refresh:model-capabilities") {
            loadValue({ repo.modelCapabilities(normalized, refresh) }) { value ->
                copy(modelCapabilities = value)
            }
        }
    }
    fun loadProfileAvatar() = viewModelScope.launch {
        val request = accountRequestContext()
        val avatar = runCatching { repo.avatar(request.accountId) }
        currentCoroutineContext().ensureActive()
        if (avatar.isSuccess && isCurrentAccountRequest(request)) {
            _state.update { it.copy(avatarBytes = avatar.getOrNull()) }
        }
    }

    fun loadFrameworkVersion() = launchBusy("refresh:framework-version") {
        val request = accountRequestContext()
        loadReference(request, { repo.frameworkVersion(request.accountId) }) { value, issue ->
            copy(versions = value ?: versions, versionIssue = issue)
        }
    }

    fun checkCurrentConnection() = launchBusy("check:connection") {
        val request = accountRequestContext()
        val message = checkedConnection { repo.checkSavedConnection(request.accountId) }
        if (!isCurrentAccountRequest(request)) return@launchBusy
        _state.update { it.copy(connectionCheckMessage = message) }
        emitMessage(message, if (message == R.string.connection_check_success) UiMessageType.Success else UiMessageType.Error)
        if (message == R.string.connection_check_success && !_state.value.configured) {
            scheduleAccountReconnect(request.accountId, request.epoch)
        }
    }

    suspend fun checkConnection(address: String, peerId: String, key: String, editingId: String?): Int =
        checkedConnection { repo.checkConnection(address, peerId, key, editingId) }

    private suspend fun checkedConnection(check: suspend () -> Unit): Int = try {
        check()
        R.string.connection_check_success
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        when (failure) {
            is BridgeBindingException -> failure.problem.messageRes()
            is FrameworkOffline -> R.string.connection_check_framework_offline
            is ConnectionCheckUnavailable -> R.string.connection_check_unavailable
            else -> R.string.feedback_bridge_unreachable
        }
    }

    fun loadAppAbout() {
        if (_appAbout.value.avatarBytes != null || _appAbout.value.avatarLoading) return
        _appAbout.update { it.copy(avatarLoading = true) }
        viewModelScope.launch {
            val avatar = runCatching { appUpdateRepository.loadGitHubAvatar() }.getOrNull()
            _appAbout.update { it.copy(avatarBytes = avatar, avatarLoading = false) }
        }
    }

    private fun scheduleAccountReconnect(accountId: String, expectedEpoch: Long) {
        if (accountId.isBlank()) return
        if (accountRestoreJob?.isActive == true && reconnectingAccountId == accountId) return
        accountRestoreJob?.cancel()
        reconnectingAccountId = accountId
        val request = AccountRequestContext(accountId, expectedEpoch)
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val ownerJob = currentCoroutineContext()[Job]
            val restore = !_state.value.configured
            try {
                repo.verifySavedBinding(accountId)
                if (!isCurrentAccountRequest(request)) return@launch
                val statusKey = "initial-status:$accountId:$expectedEpoch"
                _pendingKeys.update { it + statusKey }
                _state.update { it.copy(
                    configured = true, connectionIssue = null, conversationRestoring = restore, error = "",
                ) }
                coroutineScope {
                    try {
                        if (restore) {
                            launch { loadAgentConfigForAccount(accountId, expectedEpoch) }
                            launch { loadConversationsForAccount(accountId, expectedEpoch) }
                            launch { loadModulesInternal(request) }
                            launch { loadCronInternal(request) }
                            restoreAccountChat(accountId, expectedEpoch)
                            if (!isCurrentAccountRequest(request) || !_state.value.conversationRestoring) return@coroutineScope
                            _state.update { it.copy(conversationRestoring = false) }
                        }
                        val sessionId = _state.value.chatSessionId
                        if (restore) launch { loadSessionPlans(request, sessionId) }
                        loadStatusForAccount(accountId, sessionId, expectedEpoch)
                    } finally {
                        _pendingKeys.update { it - statusKey }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (isCurrentAccountRequest(request)) {
                    val issue = (failure as? BridgeBindingException)?.problem?.messageRes()
                        ?: R.string.feedback_bridge_unreachable
                    _state.update { it.copy(configured = false, conversationRestoring = false, connectionIssue = issue) }
                }
            } finally {
                if (accountRestoreJob === ownerJob) {
                    accountRestoreJob = null
                    reconnectingAccountId = ""
                }
            }
        }
        accountRestoreJob = job
        job.start()
    }

    private fun <T> Result<T>.restoredOrNull(): T? = getOrElse {
        if (it is CancellationException || it is BridgeBindingException) throw it
        null
    }

    private suspend fun restoreAccountChat(accountId: String, expectedEpoch: Long) {
        if (accountId.isBlank()) return
        val clientId = conversationClientId()
        val existingRunId = _state.value.activeRunId
        if (chatJob?.isActive == true && chatJobAccountId == accountId && existingRunId.isNotBlank()) {
            return
        }
        val initial = _state.value
        val storedRunId = initial.preferences.chatActiveRunId
        val storedSessionId = initial.preferences.chatSessionId
        fun stillRestoring() = _state.value.preferences.currentAccountId == accountId && accountEpoch == expectedEpoch &&
            _state.value.conversationRestoring && _state.value.chatSessionId == initial.chatSessionId
        val (discoveredRun, activeTarget) = coroutineScope {
            val active = if (storedRunId.isBlank() || storedSessionId.isBlank()) async {
                runCatching { repo.activeConversation(clientId, accountId = accountId) }
            } else null
            val run = if (storedRunId.isBlank()) runCatching {
                activeManagedRun(repo.activeRuns(clientId, accountId = accountId))
                    ?: storedSessionId.takeIf { it.isNotBlank() && !it.startsWith("kb_") }?.let { saved ->
                        activeManagedRun(repo.activeRuns(clientId, sessionId = saved, accountId = accountId))
                    }
            }.restoredOrNull() else null
            if (run != null) active?.cancel()
            run to if (run == null) active?.await()?.restoredOrNull()?.let(::conversationTarget) else null
        }
        if (!stillRestoring()) return
        val savedRunId = storedRunId.ifBlank { discoveredRun?.first.orEmpty() }
        val savedSessionId = discoveredRun?.second ?: storedSessionId
        if (savedRunId.isNotBlank() && savedSessionId.isNotBlank()) {
            val savedEntries = runCatching {
                if (savedSessionId == storedSessionId) {
                    ApiClient.json.decodeFromString<List<ChatEntry>>(_state.value.preferences.chatHistoryJson)
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList()).recentHistory()
            if (_state.value.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch) return
            _state.update { current ->
                current.copy(
                    chatEntries = savedEntries,
                    retryDraft = null,
                    chatSessionId = savedSessionId,
                    chatClosed = false,
                    streaming = true,
                    activeRunId = savedRunId,
                    guidanceSubmitting = false,
                    chatStopping = false,
                    status = null,
                    chatContext = null,
                    error = "",
                )
            }
            persistChatNow(accountId)
            if (_state.value.chatSessionId == savedSessionId && accountEpoch == expectedEpoch) {
                resumePersistedRun(accountId, expectedEpoch, savedRunId, savedSessionId)
            }
            return
        }
        val canRestoreStored = (activeTarget == null || activeTarget.rounds == 0) &&
            storedSessionId.isNotBlank() && storedSessionId != activeTarget?.sessionId && !storedSessionId.startsWith("kb_")
        val savedHistory = if (canRestoreStored) runCatching {
            repo.conversationMessages(storedSessionId, accountId = accountId)
        }.restoredOrNull() else null
        val target = if (savedHistory != null) {
            val lifecycle = ((savedHistory as? JsonObject)?.get("state") as? JsonPrimitive)?.contentOrNull
            ConversationTarget(storedSessionId, lifecycle.orEmpty().ifBlank { "open" }, 0)
        } else activeTarget ?: runCatching {
            latestOpenConversationTarget(repo.conversations(limit = 10, accountId = accountId))
        }.restoredOrNull() ?: return
        val entries = when {
            savedHistory != null -> parseHistoryMessages(savedHistory, target.sessionId)
            target.rounds > 0 -> runCatching {
                parseHistoryMessages(repo.conversationMessages(target.sessionId, accountId = accountId), target.sessionId)
            }.restoredOrNull() ?: return
            target.sessionId == _state.value.chatSessionId -> _state.value.chatEntries
            else -> emptyList()
        }
        if (!stillRestoring()) return
        _state.update { current ->
            if (current.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch) current
            else current.copy(
                chatEntries = entries.recentHistory(),
                chatSessionId = target.sessionId,
                retryDraft = current.retryDraft.takeIf { current.chatSessionId == target.sessionId },
                chatClosed = !target.state.equals("open", ignoreCase = true),
                confirmedChatSessionId = target.sessionId,
                streaming = false,
                activeRunId = "",
                guidanceSubmitting = false,
                chatStopping = false,
                status = null,
                chatContext = null,
                error = "",
            )
        }
        persistChatNow(accountId)
    }

    private fun activeManagedRun(value: JsonElement): Pair<String, String>? {
        val root = value as? JsonObject ?: return null
        val runs = root["runs"] as? JsonArray ?: return null
        val item = runs.firstOrNull() as? JsonObject ?: return null
        val runId = (item["run_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val sessionId = (item["session_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        return if (runId.isNotBlank() && sessionId.isNotBlank()) runId to sessionId else null
    }

    private fun resumePersistedRun(accountId: String, expectedEpoch: Long, runId: String, sessionId: String) {
        if (runId.isBlank() || sessionId.isBlank()) return
        if (chatJob?.isActive == true && chatJobAccountId == accountId) return
        chatJob?.cancel()
        val requestContext = AccountRequestContext(accountId, expectedEpoch)
        ChatKeepAliveService.start(getApplication())
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val ownerJob = currentCoroutineContext()[Job]
            val cursor = ManagedRunCursor()
            var prepared = false
            var terminalStatus = ""
            try {
                while (
                    currentCoroutineContext().isActive &&
                    _state.value.preferences.currentAccountId == accountId &&
                    accountEpoch == expectedEpoch &&
                    _state.value.activeRunId == runId
                ) {
                    val after = cursor.after
                    val snapshotResult = runCatching { repo.runSnapshot(runId, sessionId, after, accountId) }
                    currentCoroutineContext().ensureActive()
                    val snapshotFailure = snapshotResult.exceptionOrNull()
                    if (snapshotFailure != null) {
                        if (snapshotFailure is BridgeBindingException) {
                            if (isCurrentAccountRequest(requestContext)) ChatKeepAliveService.stop(getApplication())
                            return@launch
                        }
                        if (snapshotFailure is BridgeHttpException && snapshotFailure.status == 404) {
                            restoreCompletedRunFromHistory(accountId, expectedEpoch, runId, sessionId)
                            terminalStatus = "history"
                            break
                        }
                        delay(MANAGED_RUN_RECONNECT_DELAY_MS)
                        continue
                    }
                    val snapshot = snapshotResult.getOrThrow()
                    if (!isCurrentAccountRequest(requestContext) || _state.value.activeRunId != runId) break
                    _state.update { it.copy(confirmedChatSessionId = sessionId) }
                    if (!prepared && (!snapshot.terminal || snapshot.events.isNotEmpty())) {
                        prepared = true
                        _state.update { current ->
                            if (current.preferences.currentAccountId != accountId ||
                                accountEpoch != expectedEpoch ||
                                current.activeRunId != runId
                            ) return@update current
                            val existing = current.chatEntries.firstOrNull { it.id == runId }
                            val blank = (existing ?: ChatEntry(
                                id = runId,
                                role = ChatRole.ASSISTANT,
                                startedAtMs = snapshot.createdAt.takeIf { it > 0 }?.times(1_000)
                                    ?: System.currentTimeMillis(),
                            )).copy(
                                text = "",
                                reasoning = "",
                                tools = emptyList(),
                                usage = null,
                                media = emptyList(),
                                assistantParts = emptyList(),
                                assistantFinal = null,
                            )
                            val withUser = if (
                                current.chatEntries.none { it.role == ChatRole.USER } && snapshot.prompt.isNotBlank()
                            ) {
                                current.chatEntries + ChatEntry(
                                    id = "recovered-user-${snapshot.createdAt}",
                                    role = ChatRole.USER,
                                    text = snapshot.prompt,
                                    attachments = snapshot.uploadedFiles.map { path ->
                                        ChatAttachmentUi(
                                            name = path.substringAfterLast('/').substringAfterLast('\\').ifBlank { "file" },
                                            path = path,
                                        )
                                    },
                                )
                            } else {
                                current.chatEntries
                            }
                            val entries = if (existing == null) withUser + blank else withUser.map {
                                if (it.id == runId) blank else it
                            }
                            current.copy(chatEntries = entries.recentHistory())
                        }
                    }
                    applyStreamEvents(runId, cursor.replay(snapshot), requestContext)
                    if (snapshot.terminal) {
                        if (cursor.after > after && cursor.after < snapshot.lastEventId) continue
                        terminalStatus = snapshot.status
                        break
                    }
                    var resumedStatus = ""
                    val reconnect = runCatching {
                        repo.resumeRun(runId, sessionId, cursor.after, accountId) { eventId, event ->
                            if (cursor.accept(eventId)) {
                                applyStreamEvents(runId, listOf(event), requestContext)
                                when (event) {
                                    is StreamEvent.Done -> resumedStatus = event.status.ifBlank { "completed" }
                                    is StreamEvent.Error -> resumedStatus = "failed"
                                    else -> Unit
                                }
                            }
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    if (resumedStatus.isNotBlank()) {
                        terminalStatus = resumedStatus
                        break
                    }
                    if (reconnect.exceptionOrNull() is BridgeBindingException) {
                        if (isCurrentAccountRequest(requestContext)) ChatKeepAliveService.stop(getApplication())
                        return@launch
                    }
                    if (reconnect.isFailure) delay(MANAGED_RUN_RECONNECT_DELAY_MS)
                }
                currentCoroutineContext().ensureActive()
                if (terminalStatus.isNotBlank() && terminalStatus != "history") {
                    finishRecoveredRun(accountId, expectedEpoch, runId, terminalStatus)
                }
            } finally {
                if (chatJob === ownerJob) {
                    chatJob = null
                    chatJobAccountId = ""
                    if (_state.value.activeRunId != runId || !_state.value.streaming) {
                        ChatKeepAliveService.stop(getApplication())
                    }
                }
            }
        }
        chatJob = job
        chatJobAccountId = accountId
        job.start()
    }

    private suspend fun restoreCompletedRunFromHistory(accountId: String, expectedEpoch: Long, runId: String, sessionId: String) {
        val history = runCatching {
            parseHistoryMessages(
                repo.conversationMessages(sessionId, accountId = accountId),
                sessionId,
            )
        }.getOrNull()
        if (_state.value.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch) return
        _state.update { current ->
            current.copy(
                chatEntries = history?.takeIf { it.isNotEmpty() }?.recentHistory() ?: current.chatEntries,
                streaming = false,
                activeRunId = if (current.activeRunId == runId) "" else current.activeRunId,
                chatStopping = false,
                guidanceSubmitting = false,
            )
        }
        pendingNextTurnGuidance[accountId]?.takeIf { it.originRunId == runId }?.let {
            pendingNextTurnGuidance.remove(accountId)
        }
        persistChatNow(accountId)
    }

    private suspend fun finishRecoveredRun(accountId: String, expectedEpoch: Long, runId: String, status: String) {
        if (_state.value.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch) return
        val failed = status in setOf("failed", "interrupted")
        val finishedAt = System.currentTimeMillis()
        _state.update { current ->
            current.copy(
                streaming = false,
                activeRunId = if (current.activeRunId == runId) "" else current.activeRunId,
                chatStopping = false,
                guidanceSubmitting = false,
                error = if (failed) getApplication<Application>().getString(R.string.chat_transport_failed) else current.error,
                chatEntries = current.chatEntries.map { entry ->
                    if (entry.id != runId) entry else entry.copy(
                        assistantFinal = entry.assistantFinal.takeIf { status == "completed" },
                        tools = entry.tools.map { it.sealUnconfirmed(finishedAt) },
                        usage = (entry.usage ?: ChatUsageUi()).copy(
                            elapsedMs = entry.usage?.elapsedMs?.takeIf { it > 0 }
                                ?: (finishedAt - entry.startedAtMs).coerceAtLeast(0),
                        ),
                    )
                },
            )
        }
        pendingNextTurnGuidance[accountId]?.takeIf { it.originRunId == runId }?.let {
            pendingNextTurnGuidance.remove(accountId)
        }
        persistChatNow(accountId)
        loadStatusForAccount(accountId, _state.value.chatSessionId, expectedEpoch)
        loadConversationsForAccount(accountId, expectedEpoch)
    }

    private var statusRequest = 0L

    private suspend fun loadStatusForAccount(
        accountId: String,
        sessionId: String,
        expectedEpoch: Long,
        reportFailure: Boolean = false,
    ) {
        val requestContext = AccountRequestContext(accountId, expectedEpoch)
        fun current() = isCurrentAccountRequest(requestContext) && _state.value.chatSessionId == sessionId
        if (!current()) return
        val sequence = ++statusRequest
        val contextAtRequest = _state.value.chatContext
        val result = runCatching {
            repo.status(accountId = accountId, sessionId = sessionId, clientId = conversationClientId())
        }
        currentCoroutineContext().ensureActive()
        if (sequence != statusRequest || !current()) return
        result.onSuccess { value ->
            applyAuthoritativeStatus(value, accountId, expectedEpoch, contextAtRequest, sequence)
        }.onFailure {
            if (reportFailure) _state.update { it.copy(error = getApplication<Application>().getString(R.string.error_generic)) }
        }
    }

    private suspend fun applyAuthoritativeStatus(
        value: JsonElement,
        accountId: String,
        expectedEpoch: Long,
        contextAtRequest: ChatContextUpdate?,
        sequence: Long,
    ) {
        if (_state.value.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch) return
        val resolvedSessionId = statusSessionId(value)
        val currentSessionId = _state.value.chatSessionId
        if (resolvedSessionId.isBlank() || resolvedSessionId == currentSessionId) {
            _state.update {
                it.copy(
                    status = value,
                    chatContext = it.chatContext.takeIf { context -> it.streaming || context !== contextAtRequest },
                )
            }
            return
        }
        // Status can reconcile an unconfirmed cache, never override a selection or a fresh conversation.
        fun canResolve(state: AppUiState) = !state.streaming && !state.chatClosed && !state.conversationReopening &&
            !state.conversationRestoring && state.confirmedChatSessionId.isBlank() && state.chatEntries.isNotEmpty() &&
            "conversation:mutation" !in _pendingKeys.value
        if (!canResolve(_state.value)) return
        val resolved = runCatching {
            repo.conversationMessages(resolvedSessionId, accountId = accountId)
        }.getOrNull() ?: return
        val resolvedClosed = (resolved as? JsonObject)?.get("state") != JsonPrimitive("open")
        val resolvedEntries = runCatching { parseHistoryMessages(resolved, resolvedSessionId) }.getOrNull() ?: return
        val current = _state.value
        if (current.preferences.currentAccountId != accountId || accountEpoch != expectedEpoch ||
            sequence != statusRequest || !canResolve(current) || current.chatSessionId != currentSessionId
        ) return
        _state.update {
            it.copy(
                chatEntries = resolvedEntries.recentHistory(),
                chatSessionId = resolvedSessionId,
                confirmedChatSessionId = resolvedSessionId,
                retryDraft = null,
                chatClosed = resolvedClosed,
                status = value,
                chatContext = null,
                error = "",
            )
        }
        persistChatNow(accountId)
    }

    private suspend fun loadConversationsForAccount(accountId: String, expectedEpoch: Long) {
        val request = AccountRequestContext(accountId, expectedEpoch)
        if (isCurrentAccountRequest(request)) loadConversationsInternal(request = request)
    }

    private var configRequest = 0L

    private suspend fun loadAgentConfigForAccount(accountId: String, expectedEpoch: Long, reconnect: Boolean = true) {
        val request = AccountRequestContext(accountId, expectedEpoch)
        if (!isCurrentAccountRequest(request)) return
        val sequence = ++configRequest
        loadValue(
            requestContext = request,
            block = { repo.config(accountId = accountId) },
            reducer = { value -> copy(agentConfig = value, modelCapabilities = if (reconnect) null else modelCapabilities) },
            stillCurrent = { sequence == configRequest },
            reportFailure = !reconnect,
        )
    }

    fun checkForAppUpdate(forceRefresh: Boolean = false) {
        if (_appAbout.value.update is AppUpdateUiState.Checking ||
            _appAbout.value.update is AppUpdateUiState.Downloading) return
        _appAbout.update { it.copy(update = AppUpdateUiState.Checking) }
        viewModelScope.launch {
            val currentVersion = runCatching {
                getApplication<Application>().packageManager
                    .getPackageInfo(getApplication<Application>().packageName, 0)
                    .versionName.orEmpty()
            }.getOrDefault("")
            val result = runCatching { appUpdateRepository.checkLatestRelease(currentVersion, forceRefresh) }
            _appAbout.update { current ->
                current.copy(
                    update = result.fold(
                        onSuccess = { checked ->
                            when (checked) {
                                is ReleaseCheckResult.UpdateAvailable -> AppUpdateUiState.Available(checked.release)
                                is ReleaseCheckResult.UpToDate -> AppUpdateUiState.UpToDate(checked.release)
                                is ReleaseCheckResult.ReleaseWithoutApk -> AppUpdateUiState.ReleaseWithoutApk(checked.release)
                                ReleaseCheckResult.NoPublishedRelease -> AppUpdateUiState.NoPublishedRelease
                            }
                        },
                        onFailure = { AppUpdateUiState.Failed },
                    ),
                )
            }
        }
    }

    fun selectAppUpdateDownloadSource(sourceId: String) {
        val supported = sourceId == AppUpdateRepository.AUTO_DOWNLOAD_SOURCE_ID ||
            AppUpdateRepository.DOWNLOAD_SOURCES.any { it.id == sourceId }
        if (!supported || _appAbout.value.update is AppUpdateUiState.Downloading) return
        _appAbout.update { it.copy(selectedDownloadSourceId = sourceId) }
    }

    fun downloadAppUpdate() {
        val release = when (val update = _appAbout.value.update) {
            is AppUpdateUiState.Available -> update.release
            is AppUpdateUiState.DownloadFailed -> update.release
            else -> return
        }
        val selectedSourceId = _appAbout.value.selectedDownloadSourceId
        _appAbout.update { it.copy(update = AppUpdateUiState.Downloading(release, 0)) }
        viewModelScope.launch {
            var lastSource: AppDownloadSource? = null
            var lastProgress = -1
            val result = runCatching {
                appUpdateRepository.downloadApk(release, selectedSourceId) { source, downloaded, total ->
                    val progress = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    if (source.id != lastSource?.id || progress != lastProgress) {
                        lastSource = source
                        lastProgress = progress
                        _appAbout.update { current ->
                            if (current.update is AppUpdateUiState.Downloading) {
                                current.copy(update = AppUpdateUiState.Downloading(release, progress, source))
                            } else current
                        }
                    }
                }
            }
            result.onSuccess { downloaded ->
                _appAbout.update {
                    it.copy(update = AppUpdateUiState.Downloaded(release, downloaded.file.absolutePath, downloaded.source))
                }
                _messages.emit(UiMessage(getApplication<Application>().getString(R.string.feedback_update_downloaded), UiMessageType.Success))
            }.onFailure {
                _appAbout.update { it.copy(update = AppUpdateUiState.DownloadFailed(release, lastSource)) }
                _messages.emit(UiMessage(getApplication<Application>().getString(R.string.feedback_update_download_failed), UiMessageType.Error))
            }
        }
    }

    fun installDownloadedUpdate() {
        val update = _appAbout.value.update as? AppUpdateUiState.Downloaded ?: return
        val context = getApplication<Application>()
        val file = File(update.filePath)
        if (!file.isFile) {
            _appAbout.update { it.copy(update = AppUpdateUiState.DownloadFailed(update.release, update.source)) }
            emitMessage(R.string.feedback_update_download_failed, UiMessageType.Error)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            emitMessage(R.string.feedback_update_install_permission, UiMessageType.Info)
            return
        }
        runCatching {
            val uri = appUpdateRepository.contentUri(file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }.onFailure {
            emitMessage(R.string.feedback_update_install_failed, UiMessageType.Error)
        }
    }

    fun taskAction(id: String, action: String, sessionId: String, accountId: String) =
        launchBusy("task:$id:$action", taskActionSuccessMessage(action)) {
            val request = accountRequestContext()
            if (request.accountId != accountId || _state.value.chatSessionId != sessionId) throw CancellationException()
            repo.taskAction(id, action, sessionId, accountId)
            loadSessionPlans(request, sessionId)
        }
    fun createCron(rawJson: String) = launchBusy("cron:new", R.string.feedback_cron_saved) { repo.createCron(rawJson); loadTasksInternal() }
    fun updateCron(id: String, rawJson: String) = launchBusy("cron:$id", R.string.feedback_cron_saved) { repo.updateCron(id, rawJson); loadTasksInternal() }
    fun deleteCron(id: String) = launchBusy("cron:$id", R.string.feedback_cron_deleted) { repo.deleteCron(id); loadTasksInternal() }
    fun downloadFile(file: RemoteFile) =
        launchBusy("download:${file.key}", R.string.feedback_downloaded, R.string.feedback_file_action_failed) {
            val request = accountRequestContext()
            repo.downloadFile(file, request.accountId)
        }

    fun changeFile(file: RemoteFile, change: FileChange, name: String) {
        val message = when (change) {
            FileChange.Copy -> R.string.feedback_file_duplicated
            FileChange.Rename -> R.string.feedback_file_renamed
            FileChange.Trash -> R.string.feedback_file_trashed
        }
        launchBusy("file:${file.key}", message, R.string.feedback_file_action_failed) {
            val request = accountRequestContext()
            repo.changeFile(file, change, name, request.accountId)
            if (!isCurrentAccountRequest(request)) return@launchBusy
            if (file.area.knowledge) loadKnowledgeInternal(request)
            else {
                val listing = if (file.area == FileArea.Upload) _state.value.uploadFiles else _state.value.generatedFiles
                loadFileDirectory(file.area.scope, listing.fileListingPath(), listing.fileListingPage(), refresh = true)
            }
        }
    }

    suspend fun previewFile(file: RemoteFile): FilePreviewPayload {
        val request = accountRequestContext()
        val preview = repo.previewFile(file, request.accountId)
        if (!isCurrentAccountRequest(request)) {
            preview.file.delete()
            throw CancellationException()
        }
        return preview
    }

    fun selectModel(model: String) = launchBusy("model", R.string.feedback_model_switched) {
        repo.setModel(model)
        loadAgentConfigInternal()
        loadModels()
    }
    fun patchAgentConfig(changes: JsonObject) = launchBusy("config", R.string.feedback_config_saved) { repo.patchConfig(changes); loadAgentConfig() }
    fun setReasoningEffort(effort: String) {
        val normalized = effort.trim()
        if (normalized.isBlank()) return
        launchBusy("reasoning-effort", R.string.feedback_reasoning_effort_updated) {
            repo.patchConfig(
                kotlinx.serialization.json.buildJsonObject {
                    put("provider", kotlinx.serialization.json.buildJsonObject {
                        put("reasoning_effort", JsonPrimitive(normalized))
                    })
                },
            )
            loadAgentConfigInternal()
            loadStatusInternal()
        }
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch {
            repo.deleteAccount(id)
            pendingNextTurnGuidance.remove(id)
        }
    }

    fun exportAccount(id: String, destination: Uri, password: String) {
        val passwordChars = password.toCharArray()
        launchBusy(
            key = ACCOUNT_TRANSFER_EXPORT_KEY,
            successMessage = R.string.feedback_account_exported,
            failureMessage = R.string.feedback_account_export_failed,
        ) {
            try {
                require(passwordChars.size >= AccountTransferCodec.MIN_PASSWORD_LENGTH)
                val encrypted = repo.exportAccount(id, passwordChars)
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(destination, "w")?.use { output ->
                        output.write(encrypted)
                        output.flush()
                    } ?: error("unable to open export destination")
                }
            } finally {
                passwordChars.fill(Char.MIN_VALUE)
            }
        }
    }

    fun importAccount(source: Uri, password: String) {
        val passwordChars = password.toCharArray()
        launchBusy(
            key = ACCOUNT_TRANSFER_IMPORT_KEY,
            successMessage = R.string.feedback_account_imported,
            failureMessage = R.string.feedback_account_import_failed,
        ) {
            try {
                require(passwordChars.isNotEmpty())
                val encrypted = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openInputStream(source)?.use(::readAccountTransferBytes)
                        ?: error("unable to open account file")
                }
                val imported = repo.importAccount(encrypted, passwordChars)
                if (_state.value.preferences.currentAccountId == imported.id) refreshCurrentBinding(imported.id)
            } finally {
                passwordChars.fill(Char.MIN_VALUE)
            }
        }
    }

    /**
     * Returns whether switching to [id] needs an explicit confirmation because
     * the currently selected account still owns a bridge-managed run.  The
     * Android app is only a subscriber to that run; confirming the switch
     * detaches the local subscription and leaves the remote run untouched.
     */
    fun accountSwitchRequiresConfirmation(id: String): Boolean {
        val snapshot = _state.value
        if (id.isBlank() || snapshot.preferences.currentAccountId == id) return false
        if (snapshot.preferences.accounts.none { it.id == id }) return false
        if (snapshot.busy || snapshot.chatAttachmentUploading || snapshot.guidanceSubmitting) return false
        return snapshot.streaming ||
            snapshot.activeRunId.isNotBlank() ||
            snapshot.preferences.chatActiveRunId.isNotBlank()
    }

    fun switchAccount(id: String, force: Boolean = false): Boolean {
        val snapshot = _state.value
        if (id.isBlank() || snapshot.preferences.currentAccountId == id) return false
        if (snapshot.preferences.accounts.none { it.id == id }) return false
        if (snapshot.busy || snapshot.chatAttachmentUploading || snapshot.guidanceSubmitting) {
            emitMessage(R.string.feedback_account_switch_busy, UiMessageType.Info)
            return false
        }
        val activeRun = snapshot.streaming ||
            snapshot.activeRunId.isNotBlank() ||
            snapshot.preferences.chatActiveRunId.isNotBlank()
        if (activeRun && !force) {
            emitMessage(R.string.feedback_account_switch_confirm_required, UiMessageType.Info)
            return false
        }
        val outgoingAccountId = snapshot.preferences.currentAccountId
        val outgoingHistory = ApiClient.json.encodeToString(snapshot.chatEntries.recentHistory())
        val outgoingSessionId = snapshot.chatSessionId
        val outgoingActiveRunId = snapshot.activeRunId
        // A persisted run can survive a temporary disconnect with streaming=false
        // (for example while the process is being restored).  It is still a
        // bridge-owned run and must be described as detached after switching.
        val detachedRun = activeRun && outgoingActiveRunId.isNotBlank()
        val outgoingPersistence = if (outgoingAccountId.isNotBlank()) {
            ChatPersistenceSnapshot(
                accountId = outgoingAccountId,
                historyJson = outgoingHistory,
                sessionId = outgoingSessionId,
                activeRunId = outgoingActiveRunId,
            )
        } else {
            null
        }
        val switchGeneration = ++accountSwitchGeneration

        // Invalidate every callback before cancelling the old local subscription.
        // The bridge-owned run is deliberately not cancelled here.
        accountEpoch += 1L
        detachLocalAccountRuntime()
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    currentAccountId = id,
                    chatHistoryJson = "[]",
                    chatSessionId = "",
                    chatActiveRunId = "",
                ),
                configured = false,
                unlocked = false,
                connectionIssue = null,
                localPasswordConfigured = false,
                chatEntries = emptyList(),
                chatSessionId = "",
                retryDraft = null,
                chatClosed = false,
                conversationReopening = false,
                conversationRestoring = false,
                confirmedChatSessionId = "",
                streaming = false,
                conversations = null,
                historyQuery = "", historyDate = null, historyTag = null,
                historyIssue = null,
                tasks = null,
                cron = null,
                cronIssue = null,
                status = null,
                chatContext = null,
                expands = null,
                senses = null,
                expandsIssue = null,
                sensesIssue = null,
                uploadFiles = null,
                generatedFiles = null,
                knowledge = null,
                knowledgeIssue = null,
                models = null,
                modelCapabilities = null,
                agentConfig = null,
                avatarBytes = null,
                versions = null,
                versionIssue = null,
                connectionCheckMessage = null,
                pendingChatAttachments = emptyList(),
                activeRunId = "",
                chatStopping = false,
                error = "",
            )
        }
        // A rapid second tap should supersede the previous persistence job.  Do
        // not queue stale account writes behind one another: an old LAN target
        // must never be published after the user has already selected account B.
        accountSwitchJob?.cancel()
        val switchJob = viewModelScope.launch {
            if (switchGeneration != accountSwitchGeneration) return@launch
            // Publish the target locally first. The prefs collector performs a
            // best-effort binding verification in the background; an unreachable
            // target remains selected and can be switched away from immediately.
            try {
                prefs.switchCurrentAccount(
                    targetAccountId = id,
                    outgoingAccountId = outgoingPersistence?.accountId.orEmpty(),
                    historyJson = outgoingPersistence?.historyJson ?: "[]",
                    sessionId = outgoingPersistence?.sessionId.orEmpty(),
                    activeRunId = outgoingPersistence?.activeRunId.orEmpty(),
                )
            } catch (cancelled: CancellationException) {
                // A newer account tap deliberately cancels this persistence job;
                // do not report that expected cancellation as a failed switch.
                throw cancelled
            } catch (_: Throwable) {
                if (switchGeneration != accountSwitchGeneration) return@launch
                // DataStore failure must not leave the in-memory UI pointing at
                // an account that was never persisted. Restore the old snapshot,
                // invalidate target callbacks, and reattach the old account in
                // the background without cancelling its remote Run.
                accountEpoch += 1L
                observedAccountId = snapshot.preferences.currentAccountId
                _state.value = snapshot.copy(
                    conversationReopening = false, conversationRestoring = false,
                    error = getApplication<Application>().getString(R.string.feedback_account_switch_failed),
                )
                if (snapshot.unlocked) unlockManager.unlock() else unlockManager.lock()
                if (snapshot.preferences.currentAccountId.isNotBlank()) {
                    scheduleAccountReconnect(snapshot.preferences.currentAccountId, accountEpoch)
                }
                emitMessage(R.string.feedback_account_switch_failed, UiMessageType.Error)
                return@launch
            }
            if (switchGeneration != accountSwitchGeneration) return@launch
            if (detachedRun) {
                emitMessage(R.string.feedback_account_run_detached, UiMessageType.Info)
            }
        }
        accountSwitchJob = switchJob
        switchJob.invokeOnCompletion {
            if (accountSwitchJob === switchJob) accountSwitchJob = null
        }
        return true
    }

    fun setTheme(value: String) = viewModelScope.launch { prefs.setThemeMode(value) }
    fun setTone(value: String) = viewModelScope.launch { prefs.setToneAndDisableDynamicColor(value) }
    fun setLanguage(value: String) = viewModelScope.launch { prefs.setLanguage(value) }
    fun setNotifications(value: Boolean) = viewModelScope.launch { prefs.setNotifications(value) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { prefs.setDynamicColor(value) }
    fun setThemeBackground(uri: String, mimeType: String) {
        val previous = _state.value.preferences.themeBackgroundUri
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(themeBackgroundUri = uri, themeBackgroundMime = mimeType),
                themeBackgroundRevision = current.themeBackgroundRevision + 1L,
            )
        }
        viewModelScope.launch {
            if (previous.isNotBlank() && previous != uri) releaseThemeBackgroundPermission(previous)
            prefs.setThemeBackground(uri, mimeType)
            _messages.emit(UiMessage(getApplication<Application>().getString(R.string.feedback_background_updated), UiMessageType.Success))
        }
    }

    fun renameAccount(id: String, displayName: String) {
        val normalized = displayName.trim()
        if (normalized.isBlank()) return
        viewModelScope.launch {
            prefs.renameAccount(id, normalized)
            emitMessage(R.string.feedback_account_renamed, UiMessageType.Success)
        }
    }

    fun resetTheme() {
        val previous = _state.value.preferences.themeBackgroundUri
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    themeMode = "system",
                    tone = "Purple",
                    dynamicColor = false,
                    themeBackgroundUri = "",
                    themeBackgroundMime = "",
                ),
                themeBackgroundRevision = current.themeBackgroundRevision + 1L,
            )
        }
        viewModelScope.launch {
            releaseThemeBackgroundPermission(previous)
            prefs.resetTheme()
            _messages.emit(UiMessage(getApplication<Application>().getString(R.string.feedback_theme_restored), UiMessageType.Success))
        }
    }
    fun setDownloadDirectoryUri(value: String) = viewModelScope.launch { prefs.setDownloadDirectoryUri(value) }
    fun setBiometricEnabled(value: Boolean) = viewModelScope.launch { prefs.setBiometricEnabled(value) }

    private fun releaseThemeBackgroundPermission(uri: String) {
        if (uri.isBlank()) return
        runCatching {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
    fun changeAppPassword(oldPassword: String, newPassword: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val account = currentAccount()
            val changed = runCatching {
                account != null && newPassword.length >= 4 && repo.changeAppPassword(account.id, oldPassword, newPassword)
            }.getOrDefault(false)
            _messages.emit(
                UiMessage(
                    getApplication<Application>().getString(
                        if (changed) R.string.feedback_password_updated else R.string.feedback_password_failed,
                    ),
                    if (changed) UiMessageType.Success else UiMessageType.Error,
                ),
            )
            onResult(changed)
        }
    }

    fun reportBiometricRequired() = emitMessage(R.string.feedback_biometric_required, UiMessageType.Info)
    fun reportBiometricFailed() {
        val text = getApplication<Application>().getString(R.string.feedback_biometric_failed)
        _state.update { it.copy(error = text) }
        emitMessage(R.string.feedback_biometric_failed, UiMessageType.Error)
    }
    fun reportPasswordFailed() = emitMessage(R.string.feedback_password_failed, UiMessageType.Error)
    fun clearError() = _state.update { it.copy(error = "") }

    private suspend fun loadTasksInternal(request: AccountRequestContext = accountRequestContext()) = coroutineScope {
        val sessionId = _state.value.chatSessionId
        launch { loadCronInternal(request) }
        launch { loadSessionPlans(request, sessionId) }
        Unit
    }

    private var plansRequest = 0L

    private suspend fun loadSessionPlans(request: AccountRequestContext, sessionId: String) {
        if (sessionId.isBlank() || !isCurrentAccountRequest(request) || sessionId != _state.value.chatSessionId) return
        val sequence = ++plansRequest
        loadValue(
            requestContext = request,
            stillCurrent = { sequence == plansRequest && _state.value.chatSessionId == sessionId },
            block = { repo.taskPlans(sessionId, request.accountId) },
            reducer = { plans -> copy(tasks = plans) },
        )
    }

    private suspend fun loadCronInternal(request: AccountRequestContext) {
        loadReference(request, { repo.cron(request.accountId) }) { value, issue ->
            copy(cron = value ?: cron, cronIssue = issue)
        }
    }

    private suspend fun loadStatusInternal(requestContext: AccountRequestContext = accountRequestContext()) =
        loadStatusForAccount(requestContext.accountId, _state.value.chatSessionId, requestContext.epoch, reportFailure = true)

    private suspend fun loadAgentConfigInternal(requestContext: AccountRequestContext = accountRequestContext()) =
        loadAgentConfigForAccount(requestContext.accountId, requestContext.epoch, reconnect = false)

    private var historyRequest = 0L

    private suspend fun loadConversationsInternal(
        query: String = _state.value.historyQuery,
        date: String? = _state.value.historyDate,
        tag: Long? = _state.value.historyTag,
        append: Boolean = false,
        request: AccountRequestContext = accountRequestContext(),
    ) {
        if (request.accountId.isBlank() || !isCurrentAccountRequest(request)) return
        val key = "refresh:history"
        val previous = _state.value
        val page = previous.conversations as? JsonObject
        val cursor = if (append && query == previous.historyQuery) {
            (page?.get("next_cursor") as? JsonPrimitive)?.contentOrNull.orEmpty()
        } else ""
        if (append && (cursor.isBlank() || key in _pendingKeys.value)) return
        val sequence = ++historyRequest
        _pendingKeys.update { it + key }
        _state.update { it.copy(
            historyQuery = query, historyIssue = null, historyDate = date, historyTag = tag,
            conversations = if (query == previous.historyQuery && date == previous.historyDate && tag == previous.historyTag) it.conversations else null,
        ) }
        try {
            val result = repo.conversations(accountId = request.accountId, before = cursor, query = query, date = date, tag = tag) as? JsonObject
                ?: error("invalid history page")
            if (!isCurrentAccountRequest(request) || sequence != historyRequest) return
            val rows = (result["sessions"] as? JsonArray).orEmpty().filter { row ->
                val id = ((row as? JsonObject)?.get("session_id") as? JsonPrimitive)?.contentOrNull
                !id.isNullOrBlank() && !id.startsWith("kb_")
            }
            val merged = if (append) (page?.get("sessions") as? JsonArray).orEmpty() + rows else rows
            val unique = merged.distinctBy { (it as? JsonObject)?.get("session_id") }
            _state.update { it.copy(conversations = JsonObject(result + ("sessions" to JsonArray(unique)))) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (sequence == historyRequest && isCurrentAccountRequest(request)) {
                _state.update { it.copy(historyIssue = R.string.history_read_failed) }
            }
        } finally {
            if (sequence == historyRequest) _pendingKeys.update { it - key }
        }
    }

    private suspend fun loadModulesInternal(request: AccountRequestContext = accountRequestContext()) = coroutineScope {
        launch {
            loadReference(request, { repo.expandsData(request.accountId) }) { value, issue ->
                copy(expands = value ?: expands, expandsIssue = issue)
            }
        }
        launch {
            loadReference(request, { repo.senses(request.accountId) }) { value, issue ->
                copy(senses = value ?: senses, sensesIssue = issue)
            }
        }
        Unit
    }

    private suspend fun loadReference(
        request: AccountRequestContext,
        read: suspend () -> JsonElement,
        update: AppUiState.(JsonElement?, Int?) -> AppUiState,
    ) {
        val result = runCatching { read() }
        currentCoroutineContext().ensureActive()
        if (!isCurrentAccountRequest(request)) return
        val failure = result.exceptionOrNull()
        if (failure is CancellationException) throw failure
        val issue = when {
            failure == null -> null
            failure is BridgeBindingException -> failure.problem.messageRes()
            failure is BridgeHttpException && failure.code == "capability_not_granted" -> R.string.reference_not_exposed
            else -> R.string.reference_read_failed
        }
        _state.update { it.update(result.getOrNull(), issue) }
    }

    private suspend fun loadFileDirectory(scope: String, path: String, page: Int = 1, refresh: Boolean = false) {
        val requestContext = accountRequestContext()
        val normalizedScope = scope.lowercase()
        require(normalizedScope == "upload" || normalizedScope == "download") { "unsupported file scope" }
        runCatching {
            repo.files(normalizedScope, path, page, accountId = requestContext.accountId, refresh = refresh)
        }
            .onSuccess { value ->
                if (isCurrentAccountRequest(requestContext)) {
                    _state.update {
                        if (normalizedScope == "upload") it.copy(uploadFiles = value, error = "")
                        else it.copy(generatedFiles = value, error = "")
                    }
                }
            }
            .onFailure {
                if (isCurrentAccountRequest(requestContext)) {
                    _state.update { it.copy(error = getApplication<Application>().getString(R.string.error_generic)) }
                }
            }
    }

    private fun scheduleChatPersist(requestContext: AccountRequestContext? = null) {
        val accountId = requestContext?.accountId ?: _state.value.preferences.currentAccountId
        val persistenceContext = requestContext ?: AccountRequestContext(accountId, accountEpoch)
        if (!isCurrentAccountRequest(persistenceContext)) return
        persistChatJob?.cancel()
        persistChatJob = viewModelScope.launch {
            delay(180)
            if (isCurrentAccountRequest(persistenceContext)) {
                captureChatPersistenceSnapshot(accountId)?.let { persistChatSnapshot(it) }
            }
        }
    }

    private suspend fun persistChatNow(accountId: String = _state.value.preferences.currentAccountId) {
        val captured = captureChatPersistenceSnapshot(accountId) ?: return
        persistChatJob?.cancel()
        persistChatJob = null
        persistChatSnapshot(captured)
    }

    private fun captureChatPersistenceSnapshot(accountId: String): ChatPersistenceSnapshot? {
        val snapshot = _state.value
        if (accountId.isBlank() || snapshot.preferences.currentAccountId != accountId || snapshot.chatSessionId.isBlank()) return null
        return ChatPersistenceSnapshot(
            accountId = accountId,
            historyJson = ApiClient.json.encodeToString(snapshot.chatEntries.recentHistory()),
            sessionId = snapshot.chatSessionId,
            activeRunId = snapshot.activeRunId,
        )
    }

    private suspend fun persistChatSnapshot(snapshot: ChatPersistenceSnapshot) {
        prefs.saveChatState(
            snapshot.accountId,
            snapshot.historyJson,
            snapshot.sessionId,
            snapshot.activeRunId,
        )
    }

    private suspend fun loadValue(
        block: suspend () -> JsonElement,
        reducer: AppUiState.(JsonElement) -> AppUiState,
    ) = loadValue(accountRequestContext(), block, reducer)

    private suspend fun loadValue(
        requestContext: AccountRequestContext,
        block: suspend () -> JsonElement,
        reducer: AppUiState.(JsonElement) -> AppUiState,
        stillCurrent: () -> Boolean = { true },
        reportFailure: Boolean = true,
    ) {
        val result = runCatching { block() }
        currentCoroutineContext().ensureActive()
        if (!isCurrentAccountRequest(requestContext) || !stillCurrent()) return
        result.onSuccess { value ->
            _state.update { it.reducer(value) }
        }.onFailure {
            if (reportFailure) _state.update { it.copy(error = getApplication<Application>().getString(R.string.error_generic)) }
        }
    }

    private fun accountRequestContext(): AccountRequestContext = AccountRequestContext(
        accountId = _state.value.preferences.currentAccountId,
        epoch = accountEpoch,
    )

    private fun isCurrentAccountRequest(value: AccountRequestContext): Boolean =
        value.accountId == _state.value.preferences.currentAccountId && value.epoch == accountEpoch

    /**
     * Detaches only Android-local observers for the previously selected account.
     * The bridge-owned run is intentionally left untouched so it can be resumed
     * after that account becomes reachable again.
     */
    private fun detachLocalAccountRuntime() {
        reconnectingAccountId = ""
        persistChatJob?.cancel()
        persistChatJob = null
        accountRestoreJob?.cancel()
        accountRestoreJob = null
        chatJob?.cancel()
        chatJob = null
        chatJobAccountId = ""
        stopEventSocket()
        ChatKeepAliveService.stop(getApplication())
        unlockManager.lock()
    }

    private fun launchBusy(block: suspend () -> Unit) =
        launchBusyInternal(
            key = null,
            successMessage = null,
            failureMessage = R.string.error_generic,
            block = block,
        )

    private fun launchBusy(
        key: String,
        successMessage: Int? = null,
        failureMessage: Int = R.string.error_generic,
        block: suspend () -> Unit,
    ) = launchBusyInternal(
        key = key,
        successMessage = successMessage,
        failureMessage = failureMessage,
        block = block,
    )

    private var busyOperations = 0

    private fun launchBusyInternal(
        key: String?,
        successMessage: Int?,
        failureMessage: Int,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            if (key != null && key in _pendingKeys.value) return@launch
            if (_state.value.conversationReopening && (key == "conversation:mutation" || key == "model")) return@launch
            busyOperations++
            _state.update { it.copy(busy = true, error = "") }
            key?.let { pendingKey -> _pendingKeys.update { it + pendingKey } }
            try {
                block()
                successMessage?.let { message ->
                    _messages.emit(UiMessage(getApplication<Application>().getString(message), UiMessageType.Success))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val message = when (failure) {
                    is BridgeBindingException -> failure.problem.messageRes()
                    is BridgeHttpException -> when {
                        failure.code == "capability_not_granted" -> R.string.reference_not_exposed
                        failure.code == "artifact_not_granted" -> R.string.file_not_granted
                        failure.code == "file_exists" -> R.string.file_name_exists
                        failure.code in setOf("invalid_file_path", "invalid_file_name") -> R.string.file_invalid_name
                        failure.code == "artifact_gone" || failure.status == 404 && (key?.startsWith("file:") == true || key?.startsWith("download:") == true) -> R.string.knowledge_preview_missing
                        failure.code == "conversation_not_found" -> R.string.history_missing
                        failure.status == 409 && key == "conversation:mutation" -> R.string.history_in_use
                        else -> failureMessage
                    }
                    is AccountTransferCodec.UnsupportedFormat -> R.string.feedback_account_file_unsupported
                    else -> failureMessage
                }
                val errorText = getApplication<Application>().getString(message)
                _state.update { it.copy(error = errorText) }
                _messages.emit(UiMessage(errorText, UiMessageType.Error))
            } finally {
                key?.let { pendingKey -> _pendingKeys.update { it - pendingKey } }
                busyOperations--
                _state.update { it.copy(busy = busyOperations > 0) }
            }
        }
    }

    private fun taskActionSuccessMessage(action: String): Int? = when (action.lowercase()) {
        "approve" -> R.string.feedback_task_approved
        "pause" -> R.string.feedback_task_paused
        "resume" -> R.string.feedback_task_resumed
        "abort" -> R.string.feedback_task_aborted
        else -> null
    }

    private fun emitMessage(messageRes: Int, type: UiMessageType) {
        viewModelScope.launch {
            _messages.emit(UiMessage(getApplication<Application>().getString(messageRes), type))
        }
    }

    private fun readAccountTransferBytes(input: java.io.InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= AccountTransferCodec.MAX_FILE_BYTES) { "account file is too large" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private suspend fun currentAccount(): AccountConfig? = prefs.snapshot().let { values -> values.accounts.firstOrNull { it.id == values.currentAccountId } }

    private fun stopEventSocket() {
        socketStartGeneration += 1L
        eventSocket?.stop()
        eventSocket = null
        DeviceActionReporter.detach()
    }

    private suspend fun markBindingRejected(accountId: String, credentials: BridgeCredentials, problem: Problem) {
        val request = accountRequestContext()
        if (request.accountId != accountId ||
            repo.savedConnectionKey(accountId) != credentials.connectionKey ||
            !isCurrentAccountRequest(request)
        ) return
        val issue = problem.messageRes()
        val state = _state.value
        if (!state.configured && state.connectionIssue == issue) return
        _state.update { it.copy(configured = false, connectionIssue = issue) }
        emitMessage(issue, UiMessageType.Error)
    }

    private suspend fun startSocket(accountId: String, sessionId: String) {
        val socketEpoch = accountEpoch
        val generation = socketStartGeneration
        val account = _state.value.preferences.accounts.firstOrNull { it.id == accountId } ?: return
        fun selected(): Boolean =
            _state.value.preferences.currentAccountId == account.id &&
                _state.value.eventSocketTarget == (account.id to sessionId) &&
                accountEpoch == socketEpoch && socketStartGeneration == generation

        val bundle = try {
            repo.bundle(account.id).second
        } catch (failure: BridgeBindingException) {
            if (selected()) _state.update { it.copy(configured = false, connectionIssue = failure.problem.messageRes()) }
            return
        }
        if (!selected()) return
        var socketRef: EventSocket? = null
        fun current(): Boolean = eventSocket === socketRef && selected()
        val socket = EventSocket(
            scope = viewModelScope,
            client = bundle.client,
            request = bundle.eventRequest(sessionId),
            onEvent = { event -> if (current()) onEvent(event, account) },
            onOpen = {
                if (current()) DeviceActionReporter.flush(getApplication(), account.boundUser, account.peerId)
            },
            onHandshakeRejected = {
                viewModelScope.launch {
                    if (!current()) return@launch
                    try {
                        repo.verifySavedBinding(account.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: BridgeBindingException) {
                        if (current()) markBindingRejected(account.id, bundle.credentials, failure.problem)
                    } catch (_: java.io.IOException) {
                        // A temporary network or lease failure is retried by the socket.
                    }
                }
            },
            onBindingRevoked = {
                viewModelScope.launch {
                    if (current()) markBindingRejected(account.id, bundle.credentials, Problem.KeyRejected)
                }
            },
        )
        socketRef = socket
        eventSocket = socket
        DeviceActionReporter.attach(account.boundUser, account.peerId) { commandId, status, detail ->
            current() && socket.sendDeviceResult(commandId, status, detail)
        }
        socket.start()
    }

    private fun Problem.messageRes(): Int = when (this) {
        Problem.BindingRequired -> R.string.feedback_bridge_binding_required
        Problem.InvalidAddress -> R.string.feedback_bridge_invalid_address
        Problem.InvalidPeerId -> R.string.feedback_bridge_invalid_uuid
        Problem.KeyRequired -> R.string.feedback_bridge_key_required
        Problem.KeyRejected -> R.string.feedback_bridge_key_rejected
        Problem.WrongIdentity -> R.string.feedback_bridge_wrong_identity
        Problem.DeviceChannelRequired -> R.string.feedback_bridge_mobile_channel_required
        Problem.DifferentAccount -> R.string.feedback_bridge_binding_conflict
    }

    private fun onEvent(event: EventDto, account: AccountConfig) {
        if (event.type == "device.command") {
            val command = runCatching {
                ApiClient.json.decodeFromJsonElement(DeviceActionCommand.serializer(), event.data ?: return)
            }.getOrNull() ?: return
            if (command.user != account.boundUser || command.deviceId != account.peerId) return
            val result = DeviceActionCoordinator.accept(getApplication(), command)
            DeviceActionReporter.report(getApplication(), command, result)
            return
        }
        val data = event.data as? JsonObject ?: JsonObject(emptyMap())
        if (event.type.startsWith("task_plan") && data.notificationText("session_id") == _state.value.chatSessionId) {
            refreshTabletPlans()
        }
        if (!_state.value.preferences.notifications || event.type == "connected") return
        val context = getApplication<Application>()
        val itemTitle = data.notificationText("title", "name", "task_id", "plan_id")
            .ifBlank { context.getString(R.string.app_name) }
        when {
            event.type == "conversation.completed" -> {
                val sessionId = data.notificationText("session_id")
                if (!sessionId.startsWith("app-")) return
                postNotification(
                    key = "conversation:$sessionId",
                    channel = KemoApp.CHAT_CHANNEL,
                    title = context.getString(R.string.notification_chat_complete_title),
                    text = context.getString(R.string.notification_chat_complete_body, data.notificationText("title").ifBlank { sessionId }),
                    openTasks = false,
                )
            }
            event.type.startsWith("cron") -> {
                val state = data.notificationText("last_state", "status").lowercase()
                postNotification(
                    key = "cron:${data.notificationText("task_id", "id")}:${data.notificationText("latest_run_at", "updated_at")}",
                    channel = KemoApp.TASK_CHANNEL,
                    title = context.getString(if (state == "failed") R.string.notification_cron_failed_title else R.string.notification_cron_complete_title),
                    text = "$itemTitle · ${context.getString(R.string.notification_open_app)}",
                    openTasks = true,
                )
            }
            event.type.startsWith("task_plan") -> {
                val eventSession = data.notificationText("session_id")
                if (eventSession.isBlank() || eventSession != _state.value.chatSessionId) return
                val titleRes = when {
                    event.type.endsWith("failed") -> R.string.notification_task_failed_title
                    event.type.endsWith("awaiting_approval") -> R.string.notification_task_approval_title
                    else -> R.string.notification_task_complete_title
                }
                postNotification(
                    key = "${event.type}:${data.notificationText("plan_id", "id")}:${data.notificationText("updated_at")}",
                    channel = KemoApp.TASK_CHANNEL,
                    title = context.getString(titleRes),
                    text = "$itemTitle · ${context.getString(R.string.notification_open_app)}",
                    openTasks = true,
                )
            }
            event.type == "system.warning" -> postNotification(
                key = "system:${event.ts}",
                channel = KemoApp.SYSTEM_CHANNEL,
                title = context.getString(R.string.notification_system),
                text = context.getString(R.string.notification_default),
                openTasks = false,
            )
        }
    }

    private fun JsonObject.notificationText(vararg keys: String): String {
        keys.forEach { key ->
            (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)?.let { return it }
        }
        return ""
    }

    private fun postNotification(key: String, channel: String, title: String, text: String, openTasks: Boolean) {
        val context = getApplication<Application>()
        if (!context.getSharedPreferences("kemo_notification_state", Context.MODE_PRIVATE)
                .getBoolean("enabled", true) || !_state.value.preferences.notifications) return
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val now = System.currentTimeMillis()
        synchronized(recentNotifications) {
            recentNotifications.entries.removeAll { now - it.value > 60_000L }
            if (now - (recentNotifications[key] ?: 0L) < 30_000L) return
            recentNotifications[key] = now
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openTasks) data = android.net.Uri.parse("kemo://task/${UUID.randomUUID()}")
        }
        val requestCode = key.hashCode()
        val pending = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        stopEventSocket()
        // The bridge now owns the server run. Once the UI process is removed,
        // this local foreground service no longer needs to pin Android in
        // memory; reopening the App will attach to the durable run snapshot.
        ChatKeepAliveService.stop(getApplication())
        super.onCleared()
    }

    companion object {
        const val ACCOUNT_TRANSFER_IMPORT_KEY = "account-transfer:import"
        const val ACCOUNT_TRANSFER_EXPORT_KEY = "account-transfer:export"
        private const val FOREGROUND_RECONNECT_COOLDOWN_MS = 5_000L
        private const val MANAGED_RUN_RECONNECT_DELAY_MS = 1_500L
        private const val STREAM_RENDER_INTERVAL_MS = 64L
    }
}

