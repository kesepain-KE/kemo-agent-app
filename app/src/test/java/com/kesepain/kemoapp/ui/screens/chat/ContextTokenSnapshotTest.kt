package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.data.remote.ApiClient
import com.kesepain.kemoapp.data.stream.ChatStreamParser
import com.kesepain.kemoapp.data.stream.withRunEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextTokenSnapshotTest {
    @Test
    fun scopedModelWindowOverridesInputBudgetWithoutMixingSessions() {
        val status = ApiClient.json.parseToJsonElement(
            """{"resolved_session_id":"one","runtime":{"included_sections":["summary"],"context":{
              "available":true,"context_snapshot":{"available":true,"total_tokens":140,"capacity_tokens":200,
              "input_limit_tokens":180,"input_limit_source":"max_input_tokens",
              "context_window_tokens":400,"context_window_source":"model"}}}}""",
        )
        assertEquals(35.0, contextTokenSnapshot(status, "one").percent, 0.001)
        assertFalse(contextTokenSnapshot(status, "two").available)
        assertFalse(contextTokenSnapshot(status, "").available)
    }

    @Test
    fun newSnapshotOverridesStaleCompatibilityWindow() {
        val value = ApiClient.json.parseToJsonElement(
            """{
              "overview": {
                "context_snapshot": {
                  "available": true,
                  "system_prompt_tokens": 100,
                  "tool_schema_tokens": 20,
                  "conversation_tokens": 300,
                  "summary_tokens": 40,
                  "other_tokens": 5,
                  "total_tokens": 465,
                  "capacity_tokens": 1000,
                  "percent": 46.5,
                  "source": "runtime_recalculated",
                  "measurement": "estimated"
                },
                "context_window": {"tokens": {"context_tokens": 72000, "percent": 0}}
              }
            }""",
        )

        val snapshot = contextTokenSnapshot(value, "chat")
        assertTrue(snapshot.available)
        assertTrue(snapshot.estimated)
        assertEquals(465L, snapshot.totalTokens)
        assertEquals(340L, snapshot.historyTokens)
        assertEquals(5L, snapshot.otherTokens)
        assertEquals(46.5, snapshot.percent, 0.001)
    }

    @Test
    fun legacyWindowPrefersTotalTokensAndDerivesPercent() {
        val value = ApiClient.json.parseToJsonElement(
            """{"overview":{"context_window":{"tokens":{
              "system_prompt_tokens":100,"context_tokens":900,"total_tokens":1000,"capacity_tokens":2000
            }}}}""",
        )
        val snapshot = contextTokenSnapshot(value, "chat")
        assertEquals(1000L, snapshot.totalTokens)
        assertEquals(50.0, snapshot.percent, 0.001)
    }

    @Test
    fun authoritativeUnavailableSnapshotDoesNotReuseStaleWindowAvailability() {
        val value = ApiClient.json.parseToJsonElement(
            """{"overview":{"context_snapshot":{"available":false,"source":"unavailable"},
              "context_window":{"tokens":{"total_tokens":9000}}}}""",
        )
        assertFalse(contextTokenSnapshot(value, "chat").available)
    }

    @Test
    fun cacheHitRateUsesTheSelectedConversationRatherThanRuntimeTotals() {
        val value = ApiClient.json.parseToJsonElement(
            """{"overview":{"context":{"usage":{"cache_hit_rate":0.9746}}},
                "runtime":{"tokens":{"cache_rate":40.5}}}""",
        )
        assertEquals(0.9746, contextTokenSnapshot(value, "chat").cacheHitRate ?: Double.NaN, 0.000001)
    }

    @Test
    fun cacheHitRateDistinguishesAMissingRateFromZero() {
        fun snapshot(rate: String) = contextTokenSnapshot(ApiClient.json.parseToJsonElement(
            """{"overview":{"context":{"usage":{"cache_hit_rate":$rate}}},
                "runtime":{"tokens":{"cache_rate":40.5}}}""",
        ), "chat")

        assertNull(snapshot("null").cacheHitRate)
        assertNull(snapshot("97.46").cacheHitRate)
        assertEquals(0.0, snapshot("0").cacheHitRate ?: Double.NaN, 0.0)
    }

    @Test
    fun contextAndCumulativeUsageFollowLiveEventsWithoutReusingAnotherSession() {
        val parser = ChatStreamParser()
        val status = ApiClient.json.parseToJsonElement(
            """{"resolved_session_id":"chat","overview":{"context":{"limit":1000,"usage":{"cache_hit_rate":0.9}},
               "session_context_stats":{"cards_active":1,"last_seq":3,"integration_count":1,"session_tool_calls":2},
               "context_snapshot":{"available":true,"total_tokens":50,"capacity_tokens":1000}}}""",
        )
        val events = listOf(
            """{"type":"context_window","metadata":{"context_snapshot":{"available":true,"measurement":"local_estimate",
                "system_prompt_tokens":30,"tool_schema_tokens":20,"conversation_tokens":40,"summary_tokens":10,
                "other_tokens":40,"total_tokens":140,"capacity_tokens":200,"input_limit_tokens":180,
                "input_limit_source":"max_input_tokens","compression_threshold":144,"cards_active":4,"last_seq":8}}}""",
            """{"type":"usage","usage":{"prompt_tokens":100,"cached_prompt_tokens":4},"metadata":{"session_cache_hit_rate":0.57}}""",
            """{"type":"usage","usage":{"prompt_tokens":100,"cached_prompt_tokens":76},"metadata":{"session_cache_hit_rate":0.72}}""",
        ).map { requireNotNull(parser.parsePayload(it)) }
        val live = null.withRunEvents("chat", events)
        val current = contextTokenSnapshot(status, "chat", live)
        assertEquals(180L, current.capacityTokens)
        assertEquals(140.0 / 180.0 * 100, current.percent, 0.001)
        assertEquals(40L, current.otherTokens)
        assertEquals(180L, current.inputLimitTokens)
        assertEquals("max_input_tokens", current.inputLimitSource)
        assertEquals(144L, current.compressionThreshold)
        assertEquals(4L, current.activeCards)
        assertEquals(8L, current.historyLastSeq)
        assertEquals(1L, current.integrationCount)
        assertEquals(2L, current.toolCalls)
        assertEquals(0.72, current.cacheHitRate ?: Double.NaN, 0.000001)
        assertFalse(contextTokenSnapshot(status, "other", live).available)
        assertNull(contextTokenSnapshot(status, "other", live).cacheHitRate)
        val cleared = live.withRunEvents("chat", listOf(requireNotNull(parser.parsePayload(
            """{"type":"usage","metadata":{"session_cache_hit_rate":null}}""",
        ))))
        assertNull(contextTokenSnapshot(status, "chat", cleared).cacheHitRate)
        assertNull(live.withRunEvents("other", emptyList()))
    }

    @Test
    fun computesCacheRateOnlyWhenBothSessionCountersArePresentAndDoesNotInventMissingBreakdown() {
        val status = ApiClient.json.parseToJsonElement(
            """{"overview":{"session_id":"chat","context":{"limit":100,"usage":{"cached_prompt_tokens":75,"cache_miss_tokens":25}},
               "context_snapshot":{"available":true,"total_tokens":110,"system_prompt_tokens":0}}}""",
        )
        val snapshot = contextTokenSnapshot(status, "chat")
        assertEquals(110.0, snapshot.percent, 0.001)
        assertEquals(0L, snapshot.systemPromptTokens)
        assertNull(snapshot.toolSchemaTokens)
        assertEquals(0.75, snapshot.cacheHitRate ?: Double.NaN, 0.000001)
        assertNull(contextTokenSnapshot(status, "").cacheHitRate)
    }
}
