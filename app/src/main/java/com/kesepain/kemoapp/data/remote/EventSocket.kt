package com.kesepain.kemoapp.data.remote

import com.kesepain.kemoapp.device.DeviceCapabilityRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class EventSocket(
    private val scope: CoroutineScope,
    private val client: OkHttpClient,
    private val request: Request,
    private val onEvent: (EventDto) -> Unit,
    private val onOpen: () -> Unit,
    private val onHandshakeRejected: () -> Unit,
    private val onBindingRevoked: () -> Unit,
) {
    private var socket: WebSocket? = null
    private var retryJob: Job? = null
    private var attempt = 0
    @Volatile private var stopped = false
    @Volatile private var connected = false

    fun start() = connect()

    fun stop() {
        stopped = true
        connected = false
        retryJob?.cancel()
        socket?.cancel()
    }

    fun sendDeviceResult(commandId: String, status: String, detail: Map<String, String> = emptyMap()): Boolean {
        if (!connected) return false
        val payload = buildJsonObject {
            put("type", "device.command.result")
            put("data", buildJsonObject {
                put("command_id", commandId)
                put("status", status)
                put("detail", JsonObject(detail.mapValues { (_, value) -> JsonPrimitive(value) }))
            })
        }
        return socket?.send(ApiClient.json.encodeToString(payload)) == true
    }

    private fun connect() {
        if (stopped) return
        val next = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (stopped) {
                    webSocket.cancel()
                    return
                }
                socket = webSocket
                attempt = 0
                connected = true
                webSocket.send(ApiClient.json.encodeToString(DeviceCapabilityRegistry.payload()))
                onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (stopped) return
                runCatching { ApiClient.json.decodeFromString<EventDto>(text) }.onSuccess {
                    if (it.type == "ping") webSocket.send("{\"type\":\"pong\"}") else onEvent(it)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                if (stopped) return
                if (t is BridgeBindingException) {
                    stop()
                    return
                }
                // A rejected upgrade may also mean that the conversation lease was not accepted.
                if (attempt == 0 && (response?.code == 401 || response?.code == 403)) onHandshakeRejected()
                reconnect()
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                webSocket.close(code, null)
                if (!stopped && code == 4401) {
                    stopped = true
                    onBindingRevoked()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = reconnect()
        })
        socket = next
        if (stopped) next.cancel()
    }

    private fun reconnect() {
        if (stopped || retryJob?.isActive == true) return
        val delayMs = (1000L shl attempt.coerceAtMost(5)).coerceAtMost(30_000L)
        attempt++
        retryJob = scope.launch {
            delay(delayMs)
            retryJob = null
            connect()
        }
    }
}
