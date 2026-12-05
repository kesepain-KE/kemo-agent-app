package com.kesepain.kemoapp.chat

import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.data.local.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatSocketBindingTest {
    @Test
    fun subscribesOnlyToAConfirmedOpenConversationOfAnUnlockedAndVerifiedAccount() {
        val state = AppUiState(
            preferences = AppPreferences(currentAccountId = "account-a"),
            configured = true,
            unlocked = true,
            chatSessionId = "app-session",
        )
        assertNull(state.eventSocketTarget)

        val confirmed = state.copy(confirmedChatSessionId = state.chatSessionId)
        assertEquals("account-a" to "app-session", confirmed.eventSocketTarget)
        assertNull(confirmed.copy(chatSessionId = "app-new").eventSocketTarget)
        assertNull(confirmed.copy(chatClosed = true).eventSocketTarget)
        assertNull(confirmed.copy(unlocked = false).eventSocketTarget)
        assertNull(confirmed.copy(configured = false).eventSocketTarget)
    }
}
