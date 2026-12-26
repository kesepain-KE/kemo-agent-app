package com.kesepain.kemoapp.chat

import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.data.local.AppPreferences
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.stream.ChatAttachmentUi
import com.kesepain.kemoapp.ui.theme.KemoMotion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ConversationUxTest {
    private val uploads = listOf(ChatAttachmentUi("photo.jpg", "upload/photo.jpg"))
    private val original = AppUiState(
        preferences = AppPreferences(currentAccountId = "a"),
        configured = true, unlocked = true, chatClosed = true,
        chatSessionId = "old", confirmedChatSessionId = "old", pendingChatAttachments = uploads,
    )
    private val state = MutableStateFlow(original)
    private val pending = MutableStateFlow(emptySet<String>())
    private val calls = mutableListOf<String>()
    private var epoch = 1
    private var failure: Exception? = null
    private val receipt = Json.parseToJsonElement("""{"session":{"session_id":"old","state":"open"}}""")

    private suspend fun send(result: suspend () -> JsonElement = { receipt }): Boolean {
        val request = epoch
        return state.acceptChat(
            "draft", pending, { request == epoch && state.value.preferences.currentAccountId == "a" },
            reopen = { id ->
                calls += "reopen:$id"
                assertTrue(state.value.conversationReopening)
                assertTrue(state.value.chatClosed)
                assertFalse(state.value.streaming)
                assertEquals(uploads, state.value.pendingChatAttachments)
                result()
            },
            onFailure = { failure = it },
        ) { snapshot ->
            assertEquals(uploads, snapshot.pendingChatAttachments)
            calls += "start:${snapshot.chatSessionId}"
        }
    }

    @Test
    fun archivedSendWaitsForReceiptAndRejectsRepeatedTap() = runBlocking {
        val reply = CompletableDeferred<JsonElement>()
        val first = async(start = CoroutineStart.UNDISPATCHED) { send { reply.await() } }
        assertFalse(send())
        assertEquals(listOf("reopen:old"), calls)
        assertNull(state.value.eventSocketTarget)
        reply.complete(receipt)
        assertTrue(first.await())
        assertFalse(state.value.conversationReopening)
        assertEquals(listOf("reopen:old", "start:old"), calls)
    }

    @Test
    fun openSendIgnoresBackgroundBusyButNotRealChatBlockers() = runBlocking {
        val open = original.copy(chatClosed = false, busy = true)
        pending.value = setOf("refresh:files:upload", "refresh:modules", "refresh:tasks", "refresh:status")
        for (blocked in listOf(open.copy(configured = false), open.copy(conversationRestoring = true),
            open.copy(chatStopping = true), open.copy(guidanceSubmitting = true), open.copy(chatAttachmentUploading = true))) {
            state.value = blocked
            assertFalse(send())
        }
        state.value = open
        for (key in listOf("model", "conversation:mutation")) {
            pending.value += key
            assertFalse(send())
            pending.value -= key
        }
        assertTrue(send())
        assertEquals(listOf("start:old"), calls)
    }

    @Test
    fun missingOrInUseDoesNotRetryOrConsumeDraft() = runBlocking {
        for (status in listOf(404, 409, 503)) {
            calls.clear()
            val error = BridgeHttpException(status, "bridge_error")
            assertFalse(send { throw error })
            assertSame(error, failure)
            assertEquals(original, state.value)
            assertEquals(listOf("reopen:old"), calls)
        }
    }

    @Test
    fun incompleteClosedOrMismatchedReceiptIsNotSuccess() = runBlocking {
        for (body in listOf("""{}""", """{"session":{"session_id":"old"}}""",
            """{"session":{"session_id":"old","state":"closed"}}""",
            """{"session":{"session_id":"new","state":"open"}}""")) {
            assertFalse(send { Json.parseToJsonElement(body) })
            assertNotNull(failure)
            assertEquals(original, state.value)
        }
        assertFalse(calls.any { it.startsWith("start:") })
    }

    @Test
    fun lateReceiptAndLateErrorCannotAffectNewSelectionOrEpoch() = runBlocking {
        for (replacement in listOf(original.copy(chatSessionId = "next"),
            original.copy(preferences = AppPreferences(currentAccountId = "b")), original)) {
            for (success in listOf(true, false)) {
                state.value = original
                val next = replacement.copy(conversationReopening = true, error = "new")
                assertFalse(send {
                    state.value = next
                    if (replacement == original) epoch++
                    if (!success) throw BridgeHttpException(409)
                    receipt
                })
                assertEquals(next, state.value)
                assertNull(failure)
            }
        }
        assertFalse(calls.any { it.startsWith("start:") })
    }

    @Test
    fun cancellationReleasesOnlyPendingState() = runBlocking {
        val task = async(start = CoroutineStart.UNDISPATCHED) { send { CompletableDeferred<JsonElement>().await() } }
        task.cancelAndJoin()
        assertEquals(original, state.value)
        assertNull(failure)
    }

    private fun source(path: String): String = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
        .map { it.resolve("app/src/main/java/com/kesepain/kemoapp/$path.kt") }.first { it.isFile }.readText()

    @Test
    fun onlyExplicitSubmissionCanReopenAndConsumeDraft() {
        val vm = source("MainViewModel")
        assertEquals(1, vm.split("repo.reopenConversation(").size - 1)
        val send = vm.substringAfter("suspend fun sendChat(").substringBefore("private fun submitGuidance")
        assertTrue(send.contains("repo.reopenConversation(id, conversationClientId(), request.accountId)"))
        assertTrue(send.contains("404 -> R.string.history_missing"))
        assertTrue(send.contains("409 -> R.string.history_in_use"))
        assertTrue(send.contains("UiMessageType.Error"))
        assertTrue(send.contains("else startChat(prompt, reasoningEffort, snapshot.pendingChatAttachments)"))
        val screen = source("ui/screens/chat/ChatScreen")
        assertTrue(screen.contains("if (onSend(draft.trim(), reasoningEffort) && input.text == draft)"))
        assertTrue(screen.contains("ChatCommand.Compress -> commandsAvailable && !chatClosed"))
        assertTrue(source("ui/navigation/KemoNav").contains("busy = state.chatBusy(pendingKeys)"))
        assertTrue(source("data/remote/RestApi").contains("""@POST("v1/conversations/{id}/reopen")"""))
    }

    @Test
    fun startupAndRefreshAreDataDrivenAndAccountScoped() {
        assertFalse(AppUiState().preferencesLoaded)
        val activity = source("MainActivity")
        assertTrue(activity.contains("val ready = state.preferencesLoaded && localeApplied"))
        assertTrue(activity.contains("if (ready) when"))
        assertFalse(activity.contains("delay(650)"))
        val vm = source("MainViewModel")
        assertTrue(vm.substringAfter("prefs.flow.collectLatest").contains("preferencesLoaded = true"))
        val dashboard = vm.substringAfter("fun loadDashboard()").substringBefore("fun loadTasks()")
        for (part in listOf("Tasks", "Status", "Modules", "AgentConfig")) {
            assertTrue(dashboard.contains("launch { load${part}Internal(request) }"))
        }
        val reconnect = vm.substringAfter("private fun scheduleAccountReconnect(").substringBefore("private fun <T>")
        assertTrue(reconnect.indexOf("repo.verifySavedBinding") in 0 until reconnect.indexOf("configured = true"))
        assertTrue(reconnect.indexOf("restoreAccountChat") in 0 until reconnect.indexOf("loadStatusForAccount"))
        assertTrue(vm.contains("value.accountId == _state.value.preferences.currentAccountId && value.epoch == accountEpoch"))
        assertTrue(vm.contains("isCurrentAccountRequest(requestContext) && _state.value.chatSessionId == sessionId"))
        assertTrue(vm.contains("sequence == plansRequest && _state.value.chatSessionId == sessionId"))
        assertTrue(vm.contains("sequence != statusRequest || !current()"))
        assertTrue(vm.contains("stillCurrent = { sequence == configRequest }"))
        assertTrue(vm.contains("!isCurrentAccountRequest(requestContext) || !stillCurrent()"))
        assertTrue(vm.contains("if (!stillRestoring()) return"))
    }

    @Test
    fun composerPendingSpinnerUsesForegroundForBothButtonStyles() {
        val pending = source("ui/screens/chat/ChatScreen")
            .substringAfter("private fun ComposerAction(")
            .substringAfter("if (pending) {")
            .substringBefore("} else")
        assertTrue(pending.contains("CircularProgressIndicator("))
        assertTrue(pending.contains("color = foreground"))
        assertFalse(pending.contains("colors.primary"))
    }

    @Test
    fun disabledAnimationsSnapAndNormalTimingIsNotDoubleScaled() {
        for (ms in listOf(KemoMotion.Press, KemoMotion.Icon, KemoMotion.Card, KemoMotion.Panel)) {
            assertEquals(0, KemoMotion.duration(ms, false))
            assertEquals(ms, KemoMotion.duration(ms, true))
        }
    }
}
