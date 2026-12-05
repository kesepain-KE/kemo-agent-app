package com.kesepain.kemoapp.data.repo

import com.kesepain.kemoapp.data.remote.ApiClient
import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.StreamEvent
import com.kesepain.kemoapp.data.stream.applyAssistantEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagedRunSnapshotTest {
    @Test
    fun parsesReplayCursorAndVisibleEvents() {
        val value = ApiClient.json.parseToJsonElement(
            """{
              "run_id":"run-1",
              "session_id":"app-1",
              "status":"running",
              "terminal":false,
              "recoverable":true,
              "created_at":123,
              "last_event_id":3,
              "events":[
                {"event_id":1,"data":"{\"type\":\"text_delta\",\"text\":\"你\"}"},
                {"event_id":2,"data":"{\"type\":\"long_task_update\"}"},
                {"event_id":3,"data":"{\"type\":\"text_delta\",\"text\":\"好\"}"}
              ]
            }""",
        )

        val snapshot = parseManagedRunSnapshot(value)

        assertEquals("run-1", snapshot.runId)
        assertEquals("app-1", snapshot.sessionId)
        assertEquals(123L, snapshot.createdAt)
        assertEquals(3L, snapshot.lastEventId)
        assertFalse(snapshot.terminal)
        assertTrue(snapshot.recoverable)
        assertEquals(2, snapshot.events.size)
        assertEquals("你", (snapshot.events[0].event as StreamEvent.Text).text)
        assertEquals("好", (snapshot.events[1].event as StreamEvent.Text).text)
    }

    @Test
    fun reconnectSkipsAlreadyDispatchedFramesWithoutSkippingPastTheReplayPage() {
        val snapshot = parseManagedRunSnapshot(
            ApiClient.json.parseToJsonElement(
                """{"last_event_id":5,"terminal":true,"status":"completed","events":[
                  {"event_id":1,"data":"{\"type\":\"text_delta\",\"item_id\":\"reply\",\"text\":\"你\"}"},
                  {"event_id":2,"data":"{\"type\":\"text_delta\",\"item_id\":\"reply\",\"text\":\"好\"}"},
                  {"event_id":3,"data":"{\"type\":\"unknown\"}"}
                ]}""",
            ),
        )
        val cursor = ManagedRunCursor()
        assertTrue(cursor.accept(1))
        assertEquals(1L, cursor.after)
        val partial = ChatEntry("run", ChatRole.ASSISTANT).applyAssistantEvent(StreamEvent.Text("你", "reply"), 0)
        val entry = cursor.replay(snapshot).fold(partial) { current, event -> current.applyAssistantEvent(event, 0) }
        assertEquals("你好", entry.text)
        assertEquals(3L, cursor.after)
        assertTrue(cursor.replay(snapshot).isEmpty())
        assertFalse(cursor.accept(3))
        assertTrue(cursor.accept(4))
    }
}
