package com.kesepain.kemoapp.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AccountChatStateTest {
    @Test
    fun accountStatesRemainIsolated() {
        val states = mapOf(
            "account-a" to AccountChatState("[\"a\"]", "app-a", "run-a"),
            "account-b" to AccountChatState("[\"b\"]", "app-b", "run-b"),
        )

        assertEquals("app-a", resolveAccountChatState("account-a", states, "", "[]", "").sessionId)
        assertEquals("app-b", resolveAccountChatState("account-b", states, "", "[]", "").sessionId)
        assertEquals("run-a", resolveAccountChatState("account-a", states, "", "[]", "").activeRunId)
        assertEquals("run-b", resolveAccountChatState("account-b", states, "", "[]", "").activeRunId)
    }

    @Test
    fun activeRunIdIsRestoredWithTheOwningAccountState() {
        val states = mapOf(
            "account-a" to AccountChatState(
                historyJson = "[\"unfinished\"]",
                sessionId = "session-a",
                activeRunId = "run-a",
            ),
        )

        val restored = resolveAccountChatState("account-a", states, "", "[]", "")

        assertEquals("[\"unfinished\"]", restored.historyJson)
        assertEquals("session-a", restored.sessionId)
        assertEquals("run-a", restored.activeRunId)
    }

    @Test
    fun activeRunIdSurvivesThePerAccountDatastoreEncoding() {
        val json = Json { ignoreUnknownKeys = true }
        val encoded = json.encodeToString(
            mapOf(
                "account-a" to AccountChatState("[\"unfinished\"]", "session-a", "run-a"),
                "account-b" to AccountChatState("[\"idle\"]", "session-b", ""),
            ),
        )

        val decoded = json.decodeFromString<Map<String, AccountChatState>>(encoded)

        assertEquals("run-a", decoded.getValue("account-a").activeRunId)
        assertEquals("", decoded.getValue("account-b").activeRunId)
    }

    @Test
    fun legacyStateBelongsOnlyToItsRecordedAccount() {
        val ownerState = resolveAccountChatState(
            accountId = "account-a",
            states = emptyMap(),
            legacyOwner = "account-a",
            legacyHistory = "[\"legacy\"]",
            legacySessionId = "app-legacy",
        )
        val otherState = resolveAccountChatState(
            accountId = "account-b",
            states = emptyMap(),
            legacyOwner = "account-a",
            legacyHistory = "[\"legacy\"]",
            legacySessionId = "app-legacy",
        )

        assertEquals("app-legacy", ownerState.sessionId)
        assertEquals("", ownerState.activeRunId)
        assertEquals(AccountChatState(), otherState)
    }

    @Test
    fun legacyStateCannotLeakAnActiveRunToAnotherAccount() {
        val ownerState = resolveAccountChatState(
            accountId = "account-a",
            states = emptyMap(),
            legacyOwner = "account-a",
            legacyHistory = "[\"legacy\"]",
            legacySessionId = "app-legacy",
        )
        val otherState = resolveAccountChatState(
            accountId = "account-b",
            states = emptyMap(),
            legacyOwner = "account-a",
            legacyHistory = "[\"legacy\"]",
            legacySessionId = "app-legacy",
        )

        assertEquals("", ownerState.activeRunId)
        assertEquals("", otherState.activeRunId)
        assertEquals("[]", otherState.historyJson)
    }
}
