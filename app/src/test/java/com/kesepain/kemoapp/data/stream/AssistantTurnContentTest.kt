package com.kesepain.kemoapp.data.stream

import com.kesepain.kemoapp.data.remote.ApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTurnContentTest {
    private val parser = ChatStreamParser()

    @Test
    fun committedReplyUsesAllFinalItemsWithoutRemovingTheEarlierResponse() {
        val entry = reduce(
            """{"type":"reasoning_delta","item_id":"think","response_id":"first","request_id":"r1","content":"查找依据"}""",
            """{"type":"text_delta","item_id":"output","response_id":"first","request_id":"r1","content":"我先检查。"}""",
            """{"type":"tool_call_start","tool_call_id":"call","tool_name":"lookup"}""",
            """{"type":"tool_call_result","tool_call_id":"call","result":{"ok":true}}""",
            """{"type":"text_delta","item_id":"output","response_id":"last","request_id":"r2","content":"第一"}""",
            """{"type":"text_delta","item_id":"output","response_id":"last","request_id":"r2","content":"段。"}""",
            """{"type":"text_delta","item_id":"output-2","response_id":"last","request_id":"r2","content":"第二段。"}""",
            """{"type":"done","usage":{"total_tokens":12},"metadata":{"status":"completed","committed":true,"text":"第一段。\n第二段。","final_item_ids":["output","output-2"]}}""",
        )

        assertEquals(AssistantFinal("第一段。\n第二段。", setOf(3, 4)), entry.assistantFinal)
        assertEquals("我先检查。", entry.assistantParts[1].content(entry))
        assertEquals("first", entry.assistantParts[1].responseId)
        assertEquals("r2", entry.assistantParts.last().requestId)
        assertEquals("查找依据", entry.assistantParts[0].content(entry))
        assertEquals(ToolStatus.SUCCESS, entry.tools.single().status)
        assertEquals(12L, entry.usage?.totalTokens)
        assertEquals(entry, ApiClient.json.decodeFromString<ChatEntry>(ApiClient.json.encodeToString(ChatEntry.serializer(), entry)))
    }

    @Test
    fun missingDeltasStillShowTheCommittedReply() {
        val entry = reduce(
            """{"type":"reasoning_delta","content":"思考中"}""",
            """{"data":{"type":"done","metadata":{"status":"completed","committed":true,"final_item_ids":["final"],"text":"完成。"}}}""",
        )

        assertEquals("完成。", entry.assistantFinal?.text)
        assertEquals(setOf(1), entry.assistantFinal?.parts)
        assertEquals("思考中", entry.reasoning)
    }

    @Test
    fun failureCancellationAndMissingFinalEvidenceKeepTheProcess() {
        val terminals = listOf(
            """{"type":"error","error":{"message":"failed"}}""",
            """{"type":"done","metadata":{"status":"cancelled","committed":true,"text":"临时正文","final_item_ids":["part"]}}""",
            """{"type":"done","metadata":{"status":"completed","cancelled":true,"committed":true,"text":"临时正文","final_item_ids":["part"]}}""",
            """{"type":"done","metadata":{"status":"completed","committed":false,"text":"临时正文","final_item_ids":["part"]}}""",
            """{"type":"done","metadata":{"status":"completed","committed":true,"text":"临时正文"}}""",
            """{"type":"done","metadata":{"status":"completed","committed":true,"text":42,"final_item_ids":["part"]}}""",
            "[DONE]",
        )
        terminals.forEach { terminal ->
            val entry = reduce(
                """{"type":"reasoning_delta","content":"已有思考"}""",
                """{"type":"text_delta","item_id":"part","content":"临时正文"}""",
                terminal,
            )
            assertNull(terminal, entry.assistantFinal)
            assertEquals("临时正文", entry.text)
            assertEquals("已有思考", entry.reasoning)
        }
    }

    @Test
    fun provisionalErrorDoesNotEndTheRun() {
        assertNull(parser.parsePayload("""{"type":"error","metadata":{"retryable":true,"committed":false}}"""))
        assertTrue(parser.parsePayload("""{"type":"error","metadata":{"retryable":false,"committed":false}}""") is StreamEvent.Error)
    }

    @Test
    fun oldSavedEntryDoesNotNeedMigration() {
        val entry = ApiClient.json.decodeFromString<ChatEntry>(
            """{"id":"old","role":"ASSISTANT","text":"未区分的旧正文","reasoning":"旧思考"}""",
        )
        assertNull(entry.assistantFinal)
        assertEquals(listOf("旧思考", "未区分的旧正文"), entry.orderedAssistantParts().map { it.content(entry) })
    }

    private fun reduce(vararg events: String): ChatEntry =
        events.fold(ChatEntry("run", ChatRole.ASSISTANT)) { entry, value ->
            entry.applyAssistantEvent(requireNotNull(parser.parsePayload(value)), now = 100)
        }
}
