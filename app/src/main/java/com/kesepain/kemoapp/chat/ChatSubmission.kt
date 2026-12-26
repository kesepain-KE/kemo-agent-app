package com.kesepain.kemoapp.chat

import com.kesepain.kemoapp.AppUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Called on Main. Only the final, synchronous handoff may consume the draft and uploads. */
internal suspend fun MutableStateFlow<AppUiState>.acceptChat(
    prompt: String,
    pending: StateFlow<Set<String>>,
    isCurrent: () -> Boolean,
    reopen: suspend (String) -> JsonElement,
    onFailure: (Exception) -> Unit,
    accept: (AppUiState) -> Unit,
): Boolean {
    val initial = value
    val sessionId = initial.chatSessionId
    if (!initial.configured || !initial.unlocked || initial.preferences.currentAccountId.isBlank() ||
        initial.chatBusy(pending.value) || initial.conversationRestoring || initial.chatAttachmentUploading ||
        initial.guidanceSubmitting || initial.chatStopping || prompt.isBlank() && initial.pendingChatAttachments.isEmpty() ||
        initial.streaming && (initial.chatClosed || initial.activeRunId.isBlank())
    ) return false
    if (!initial.chatClosed) {
        accept(initial)
        return true
    }
    if (sessionId.isBlank() || sessionId.startsWith("kb_")) return false
    fun ownsRequest() = isCurrent() && value.chatSessionId == sessionId && value.conversationReopening
    if (!compareAndSet(initial, initial.copy(conversationReopening = true, error = ""))) return false
    try {
        val response = reopen(sessionId)
        currentCoroutineContext().ensureActive()
        if (!ownsRequest()) return false
        val session = (response as? JsonObject)?.get("session") as? JsonObject
        check(session?.get("session_id") == JsonPrimitive(sessionId) && session["state"] == JsonPrimitive("open"))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        if (ownsRequest()) onFailure(failure)
        return false
    } finally {
        if (ownsRequest()) update { it.copy(conversationReopening = false) }
    }
    val current = value
    if (!current.configured || !current.unlocked || current.streaming || current.chatBusy(pending.value) ||
        current.chatAttachmentUploading || current.pendingChatAttachments != initial.pendingChatAttachments
    ) return false
    accept(current)
    return true
}
