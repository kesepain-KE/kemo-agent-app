package com.kesepain.kemoapp.data.remote

import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okio.buffer
import okio.source
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BridgeBindingTest {
    private val peerId = "7e45c24c-9b3b-4cc3-8e30-e57b4a820f6d"
    private val key = "kb_dev_test_fixture"
    private val credentials = BridgeCredentials(peerId, key)

    @Test
    fun verifiesVersionAndSharesBindingHeadersAcrossHttpSseAndWebSocket() = runBlocking {
        val observed = LinkedBlockingQueue<SeenRequest>()
        withBridge({ request ->
            observed += request
            when (request.path.substringBefore('?')) {
                "/prefix/v1/version" -> version()
                "/prefix/v1/ws" -> Reply(403)
                else -> Reply(200)
            }
        }) { url ->
            val bundle = ApiClient.create(url, credentials)
            assertEquals("alice", bundle.validateBinding())
            assertSeen(observed.poll(), "/prefix/v1/version", "application/json")

            bundle.rest.taskPlans("chat/1").body()?.close()
            assertSeen(observed.poll(), "/prefix/v1/task_plans?session_id=chat%2F1", "application/json")

            val chat = ChatRequestDto(sessionId = "chat/1", prompt = "hello", runId = "run-1", clientId = "test")
            bundle.client.newCall(ApiClient.chatRequest(bundle, chat)).execute().use { response ->
                assertEquals(200, response.code)
            }
            assertSeen(observed.poll(), "/prefix/v1/chat", "text/event-stream")

            val ws = bundle.client.newWebSocket(bundle.eventRequest("chat/1"), object : WebSocketListener() {
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = Unit
            })
            try {
                assertSeen(observed.poll(5, TimeUnit.SECONDS), "/prefix/v1/ws?session_id=chat%2F1", "application/json")
            } finally {
                ws.cancel()
            }
        }
    }

    @Test
    fun rejectsOtherChannelsMissingIdentityAndMismatchedUuid() = runBlocking {
        withBridge({ version(channel = "agent") }) { url ->
            assertEquals(BridgeBindingException.Problem.DeviceChannelRequired, verifyFailure(url))
        }
        withBridge({
            Reply(403, """{"error":"capability_not_granted"}""", mapOf(CHANNEL_HEADER to "agent"))
        }) { url ->
            assertEquals(BridgeBindingException.Problem.DeviceChannelRequired, verifyFailure(url))
        }
        withBridge({ Reply(200, "{}") }) { url ->
            assertEquals(BridgeBindingException.Problem.DeviceChannelRequired, verifyFailure(url))
        }
        withBridge({ version(peer = "other-id") }) { url ->
            assertEquals(BridgeBindingException.Problem.WrongIdentity, verifyFailure(url))
        }
        withBridge({ version(user = "") }) { url ->
            assertEquals(BridgeBindingException.Problem.WrongIdentity, verifyFailure(url))
        }
    }

    @Test
    fun onlyConfirmedIdentityFailuresInvalidateTheBinding() = runBlocking {
        val issues = mutableListOf<BridgeBindingException.Problem>()
        for ((status, code, problem) in listOf(
            Triple(401, "auth_failed", BridgeBindingException.Problem.KeyRejected),
            Triple(403, "peer_not_registered", BridgeBindingException.Problem.WrongIdentity),
            Triple(403, "identity_mismatch", BridgeBindingException.Problem.WrongIdentity),
            Triple(403, "capability_not_granted", null),
            Triple(403, "artifact_not_granted", null),
        )) {
            withBridge({ Reply(status, """{"error":"$code"}""") }) { url ->
                val bundle = ApiClient.create(url, credentials) { issues += it }
                val failure = runCatching { bundle.validateBinding() }.exceptionOrNull()
                if (problem == null) {
                    assertEquals(status, (failure as BridgeHttpException).status)
                    assertEquals(emptyList<BridgeBindingException.Problem>(), issues)
                } else {
                    assertEquals(problem, (failure as BridgeBindingException).problem)
                    assertEquals(listOf(problem), issues)
                    issues.clear()
                }
            }
        }
    }

    @Test
    fun doesNotForwardTheBindingThroughRedirects() = runBlocking {
        val followed = LinkedBlockingQueue<Boolean>()
        withBridge({ request ->
            if (request.path == "/prefix/v1/version") {
                Reply(307, headers = mapOf("Location" to "/other-destination"))
            } else {
                followed += true
                version()
            }
        }) { url ->
            val failure = runCatching { ApiClient.create(url, credentials).validateBinding() }.exceptionOrNull()
            assertEquals(307, (failure as BridgeHttpException).status)
            assertFalse(followed.isNotEmpty())
        }
    }

    @Test
    fun normalizesOnlyValidAddressesAndFullUuids() {
        assertEquals(peerId, bridgePeerId(" ${peerId.uppercase()} "))
        assertEquals("https://bridge.example/prefix/", bridgeBaseUrl("https://bridge.example/prefix///").toString())
        assertThrows(BridgeBindingException::class.java) { bridgePeerId("1-2-3-4-5") }
        assertThrows(BridgeBindingException::class.java) { bridgeBaseUrl("https://name@bridge.example") }
        assertThrows(BridgeBindingException::class.java) { bridgeBaseUrl("https://bridge.example?key=ignored") }
    }

    private suspend fun verifyFailure(url: HttpUrl): BridgeBindingException.Problem {
        val failure = runCatching { ApiClient.create(url, credentials).validateBinding() }.exceptionOrNull()
        return (failure as BridgeBindingException).problem
    }

    private fun assertSeen(seen: SeenRequest?, path: String, accept: String) {
        requireNotNull(seen)
        assertEquals(path, seen.path)
        assertEquals("Bearer $key", seen.header("Authorization"))
        assertEquals(peerId, seen.header(PEER_ID_HEADER))
        assertEquals(accept, seen.header("Accept"))
        assertNull(seen.header("X-Kemo-Session"))
        assertNull(seen.header("X-Kemo-Device-Id"))
    }

    private fun version(channel: String = "device", peer: String = peerId, user: String = "alice"): Reply =
        Reply(
            status = 200,
            body = """{"service":"kemo_bridge","version":"2.1.0"}""",
            headers = buildMap {
                put(CHANNEL_HEADER, channel)
                put(PEER_ID_HEADER, peer)
                if (user.isNotEmpty()) put(BOUND_USER_HEADER, user)
            },
        )

    private suspend fun withBridge(handler: (SeenRequest) -> Reply, test: suspend (HttpUrl) -> Unit) {
        val server = ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: SocketException) { break }
                socket.use {
                    socket.soTimeout = 5_000
                    val source = socket.getInputStream().source().buffer()
                    val path = source.readUtf8LineStrict().split(' ')[1]
                    val headers = buildMap {
                        while (true) {
                            val line = source.readUtf8LineStrict()
                            if (line.isEmpty()) break
                            put(line.substringBefore(':').lowercase(), line.substringAfter(':').trim())
                        }
                    }
                    source.skip(headers["content-length"]?.toLong() ?: 0L)
                    val reply = handler(SeenRequest(path, headers))
                    val bytes = reply.body.toByteArray(Charsets.UTF_8)
                    val head = buildString {
                        append("HTTP/1.1 ${reply.status} Test Bridge\r\n")
                        append("Connection: close\r\nContent-Type: application/json\r\n")
                        append("Content-Length: ${bytes.size}\r\n")
                        reply.headers.forEach { (name, value) -> append("$name: $value\r\n") }
                        append("\r\n")
                    }
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.ISO_8859_1))
                        write(bytes)
                        flush()
                    }
                }
            }
        }
        try {
            test(bridgeBaseUrl("http://127.0.0.1:${server.localPort}/prefix/"))
        } finally {
            server.close()
            worker.join(1_000)
        }
    }

    private class SeenRequest(val path: String, private val headers: Map<String, String>) {
        fun header(name: String) = headers[name.lowercase()]
    }

    private class Reply(val status: Int, val body: String = "{}", val headers: Map<String, String> = emptyMap())
}
