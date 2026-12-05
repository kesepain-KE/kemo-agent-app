package com.kesepain.kemoapp.data.repo

import com.kesepain.kemoapp.data.local.AccountConfig
import com.kesepain.kemoapp.data.remote.BridgeBindingException
import com.kesepain.kemoapp.data.remote.bridgeBaseUrl
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BindingAccountTest {
    private val address = bridgeBaseUrl("https://bridge.example")
    private val peer = "7e45c24c-9b3b-4cc3-8e30-e57b4a820f6d"
    private val original = Json.decodeFromString<AccountConfig>(
        """{"id":"existing-account","baseUrl":"https://bridge.example/","username":"alice","displayName":"Desk"}""",
    )

    @Test
    fun bindingOriginalUserKeepsTheAccountIdUsedByHistoryAndUnlock() {
        assertEquals("", original.peerId)
        val bound = resolveBindingAccount(listOf(original), original, address, peer, "alice", "Desk")
        assertEquals(original.id, bound.id)
        assertEquals(peer, bound.peerId)
        assertEquals("alice", bound.boundUser)
        assertEquals("Desk", bound.label)
    }

    @Test
    fun changingOrImportingTheKeyKeepsTheSameBindingAccount() {
        val bound = original.copy(peerId = peer)
        val saved = resolveBindingAccount(listOf(bound), null, address, peer, "alice", "Renamed")
        assertEquals(bound.id, saved.id)
        assertEquals("Renamed", saved.label)
    }

    @Test
    fun differentAddressOrUuidKeepsTheOriginalAccountSeparate() {
        val bound = original.copy(peerId = peer)
        val otherAddress = bridgeBaseUrl("https://other.example")
        val otherPeer = "d697500b-f802-4ab8-b6bb-bdd2dd532a9e"
        val otherInstance = resolveBindingAccount(listOf(bound), bound, otherAddress, peer, "alice", "Other")
        val otherBinding = resolveBindingAccount(listOf(bound), bound, address, otherPeer, "alice", "Other")
        assertNotEquals(bound.id, otherInstance.id)
        assertNotEquals(bound.id, otherBinding.id)
        assertNotEquals(otherInstance.id, otherBinding.id)
    }

    @Test
    fun changingTheBoundUserOrReusingAnotherSavedBindingCannotReplaceTheAccount() {
        val bound = original.copy(id = "already-bound", peerId = peer)
        assertThrows(BridgeBindingException::class.java) {
            resolveBindingAccount(listOf(original), original, address, peer, "bob", "Different user")
        }
        assertThrows(BridgeBindingException::class.java) {
            resolveBindingAccount(listOf(original, bound), original, address, peer, "alice", "Duplicate")
        }
    }
}
