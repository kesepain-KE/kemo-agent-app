package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.consumeRetryDraft
import com.kesepain.kemoapp.data.stream.*
import com.kesepain.kemoapp.ui.components.ScheduledTaskContent
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class MobileHistoryTest {
    private val turns = Json.parseToJsonElement(
        """{"session_id":"app-a","integrations":[{"integration_number":7,"integration_id":"turn","status":"completed",
            "response_closed":true,"has_process":true,"final_seq":9}],"cards":[
            {"card_id":"a","integration_id":"turn","seq":1,"raw_level":"initial","message":{"role":"user","content":"hello","attachments":[]}},
            {"card_id":"b","integration_id":"turn","seq":9,"raw_level":"final","message":{"role":"assistant","content":"answer"}}
        ],"pagination":{"cursor_unit":"integration","has_more_before":true,"next_before":7}}""",
    ).jsonObject

    private fun process(cards: String, seq: Int, more: Boolean) = Json.parseToJsonElement(
        """{"session_id":"app-a","integrations":[{"integration_id":"turn"}],"cards":[$cards],
            "pagination":{"cursor_unit":"raw_seq","last_seq":$seq,"has_more_after":$more}}""",
    ).jsonObject

    @Test
    fun foldedTurnLoadsStepsOnceInOrderAndUsesReceiptSequence() {
        val entries = parseHistoryMessages(turns, "app-a")
        assertEquals(7L, entries.first().earlierCursor)
        val answer = entries.last()
        assertEquals("answer", answer.assistantFinal?.text)
        val thought = """{"card_id":"t","seq":2,"integration_id":"turn","message":{"role":"assistant","reasoning":"thinking"}}"""
        val tool = """{"card_id":"m","seq":3,"integration_id":"turn","tool":{"name":"file","status":"success","call_id":"a","detail_seq":6}}"""
        val first = parseProcessPage("app-a", "turn", null, process(thought, 2, true))
        val last = parseProcessPage("app-a", "turn", first, process("$thought,$tool", 3, false))
        assertEquals(2, last.cards.size)
        assertEquals(3L, last.cursor)
        assertFalse(last.more)
        val cache = mapOf(answer.id to last)
        val closed = buildChatRenderItems(entries, false, true, processes = cache)
        assertTrue(closed[1] is ChatRenderItem.TurnHeader)
        assertTrue(closed.none { it is ChatRenderItem.AssistantMeta })
        val open = buildChatRenderItems(entries, false, true, expandedTurns = setOf(answer.id), processes = cache)
        val steps = open.filterIsInstance<ChatRenderItem.AssistantMeta>()
        assertEquals("thinking", steps.first().reasoning)
        assertEquals(6L, steps.flatMap { it.tools }.single().detailSeq)
        assertTrue(open.indexOf(steps.last()) < open.indexOfFirst { it is ChatRenderItem.AssistantMarkdown })
        assertEquals("answer", open.filterIsInstance<ChatRenderItem.AssistantMarkdown>().single().block)
        assertEquals(open.size, open.distinctBy { it.key }.size)
        assertThrows(IllegalArgumentException::class.java) { parseHistoryMessages(turns, "app-b") }
        assertThrows(IllegalArgumentException::class.java) { parseProcessPage("app-a", "other", null, process(tool, 3, false)) }
        assertThrows(IllegalArgumentException::class.java) { parseProcessPage("app-a", "turn", first, process(thought, 2, true)) }
    }

    @Test
    fun failedRegenerationDraftIsSingleUseAndCannotReplaceOtherUploads() {
        val files = listOf(ChatAttachmentUi("photo.jpg", "upload/photo.jpg"))
        val draft = ChatEntry("turn", ChatRole.USER, "original", attachments = files)
        val state = AppUiState(retryDraft = draft)
        assertNull(state.consumeRetryDraft(draft.copy(), true))
        assertNull(state.copy(streaming = true).consumeRetryDraft(draft, true))
        val edited = state.copy(pendingChatAttachments = listOf(ChatAttachmentUi("file", "other")))
        assertNull(edited.consumeRetryDraft(draft, true))
        assertEquals(edited.pendingChatAttachments, edited.consumeRetryDraft(draft, false)?.pendingChatAttachments)
        val restored = requireNotNull(state.consumeRetryDraft(draft, true))
        assertEquals(files, restored.pendingChatAttachments)
        assertNull(restored.retryDraft)
        assertNull(restored.consumeRetryDraft(draft, true))
        assertFalse(restored.streaming)
    }

    @Test
    fun withdrawalNeedsMatchingUploadReceiptsEvenForIdenticalPrompts() {
        val sha = "a".repeat(64)
        val expected = listOf(ChatAttachmentUi("note.txt", "note.txt", checksum = sha))
        fun uploads(scope: String = "file_upload", available: Boolean = true) = Json.parseToJsonElement(
            turns.toString().replace(""""attachments":[]""",
                """"attachments":[{"scope":"$scope","available":$available,"relative_path":"note.txt","checksum_sha256":"$sha"}]"""),
        ).jsonObject
        assertEquals(mapOf("note.txt" to sha), withdrawalUploads(uploads(), "turn", expected))
        assertNull(withdrawalUploads(uploads(), "other", expected))
        assertNull(withdrawalUploads(uploads(), "turn", emptyList()))
        assertNull(withdrawalUploads(uploads("external"), "turn", expected))
        assertNull(withdrawalUploads(uploads(available = false), "turn", expected))
        assertNull(withdrawalUploads(uploads(), "turn", listOf(expected.single().copy(checksum = "b".repeat(64)))))
    }

    @Test
    fun recentCacheKeepsWholeTurnsAndRecoveryCursor() {
        val entries = (1L..60L).flatMap { number ->
            listOf(ChatEntry("u$number", ChatRole.USER, integrationNumber = number), ChatEntry("a$number", ChatRole.ASSISTANT))
        }
        val recent = entries.recentHistory()
        assertEquals(100, recent.size)
        assertEquals(11L, recent.first().earlierCursor)
        assertEquals("a60", recent.last().id)
    }

    @Test
    fun cronAttemptsKeepGroupsAndNeverExposeSystemPrompts() {
        val detail = Json.parseToJsonElement(
            """{"cron_task":{"task_id":"id","prompt":"private","user_defined":false,"occurrences":[
                {"attempts":[{"status":"failed","duration_ms":0},{"status":"success","duration_ms":20}]},
                {"attempts":[{"status":"success"}]}]}}""",
        )
        val task = ScheduledTaskContent.fromDetail(detail, "id")
        assertEquals("", task.prompt)
        val runs = requireNotNull(task.occurrences)
        assertEquals(listOf(2, 1), runs.map { it.size })
        assertEquals(0L, runs.first().first().duration)
        assertNull(runs.last().single().duration)
    }
}
