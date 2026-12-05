package com.kesepain.kemoapp.data.stream

import com.kesepain.kemoapp.data.remote.ApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatHistoryTest {
    @Test
    fun cardHistoryGroupsEachIntegrationAndOnlyClassifiesClosedSuccessfulFinals() {
        val payload = ApiClient.json.parseToJsonElement(
            """{
              "engine":"cardstream",
              "integrations":[
                {"integration_id":"one","status":"completed","response_closed":true,"usage":{"total_tokens":25},
                 "initial_card":{"card_id":"u1","integration_id":"one","seq":1,"message":{"role":"user","content":"第一问"}}},
                {"integration_id":"two","status":"cancelled","response_closed":true},
                {"integration_id":"three","status":"completed","response_closed":false}
              ],
              "cards":[
                {"card_id":"u1","integration_id":"one","seq":1,"message":{"role":"user","content":"第一问"}},
                {"card_id":"a1","integration_id":"one","seq":2,"raw_level":"interim","message":{
                  "role":"assistant","content":"先查证。","reasoning":"找资料"}},
                {"card_id":"t1","integration_id":"one","seq":3,"tool":{"execution_id":"run-tool","name":"lookup","status":"running"}},
                {"card_id":"t2","integration_id":"one","seq":4,"tool":{"execution_id":"run-tool","name":"lookup","status":"success",
                  "result_text":"已查证","artifacts":[{"asset_id":"media","path":"answer.png","type":"image"}]}},
                {"card_id":"a2","integration_id":"one","seq":5,"raw_level":"final","message":{"role":"assistant","content":"结论。"}},
                {"card_id":"u2","integration_id":"two","seq":6,"message":{"role":"user","content":"第二问"}},
                {"card_id":"a3","integration_id":"two","seq":7,"raw_level":"final","message":{"role":"assistant","content":"停止前的内容"}},
                {"card_id":"u3","integration_id":"three","seq":8,"message":{"role":"user","content":"第三问"}},
                {"card_id":"a4","integration_id":"three","seq":9,"raw_level":"final","message":{"role":"assistant","content":"未封口的内容"}},
                {"card_id":"u4","integration_id":"legacy","seq":10,"message":{"role":"user","content":"旧会话"}},
                {"card_id":"a5","integration_id":"legacy","seq":11,"raw_level":"final","message":{"role":"assistant","content":"无状态的内容"}}
              ]
            }""",
        )

        val entries = parseHistoryMessages(payload, "session")
        assertEquals(listOf("第一问", "第二问", "第三问", "旧会话"), entries.filter { it.role == ChatRole.USER }.map { it.text })
        val assistants = entries.filter { it.role == ChatRole.ASSISTANT }
        val completed = assistants.first()
        assertEquals("history-session-one", completed.id)
        assertEquals(AssistantFinal("结论。", setOf(3)), completed.assistantFinal)
        assertEquals(listOf(AssistantPartKind.REASONING, AssistantPartKind.TEXT, AssistantPartKind.TOOL, AssistantPartKind.TEXT),
            completed.assistantParts.map { it.kind })
        assertEquals("已查证", completed.tools.single().resultPreview)
        assertEquals("media", completed.media.single().assetId)
        assertEquals(25L, completed.usage?.totalTokens)
        assertEquals(listOf("停止前的内容", "未封口的内容", "无状态的内容"), assistants.drop(1).map { it.text })
        assistants.drop(1).forEach { assertNull(it.assistantFinal) }
    }

    @Test
    fun legacyHistoryKeepsItsReasoningAndToolsWithoutGuessingAFinalAnswer() {
        val payload = ApiClient.json.parseToJsonElement(
            """{"messages":[{"role":"user","content":"问题"},{"role":"assistant","content":"旧答案"}],
              "round_traces":[{"round":1,"reasoning":"旧思考","tools":[{"call_id":"old-tool","status":"completed"}]}],
              "round_metrics":[{"round":1,"usage":{"total_tokens":41}}]}""",
        )
        val entry = parseHistoryMessages(payload, "old").last()

        assertEquals("旧答案", entry.text)
        assertEquals("旧思考", entry.reasoning)
        assertEquals("old-tool", entry.tools.single().callId)
        assertEquals(41L, entry.usage?.totalTokens)
        assertNull(entry.assistantFinal)
    }
}
