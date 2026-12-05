package com.kesepain.kemoapp.data.remote

import com.kesepain.kemoapp.data.local.AccountConfig
import java.io.IOException
import java.util.UUID
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

class BridgeBindingException(val problem: Problem) : IOException() {
    enum class Problem {
        BindingRequired, InvalidAddress, InvalidPeerId, KeyRequired, KeyRejected, WrongIdentity,
        DeviceChannelRequired, DifferentAccount,
    }
}

internal fun bindingFailure(problem: BridgeBindingException.Problem): Nothing =
    throw BridgeBindingException(problem)

class BridgeHttpException(val status: Int, val code: String? = null) : IOException("request failed ($status)")

class BridgeCredentials(val peerId: String, val connectionKey: String) {
    fun applyTo(builder: Request.Builder): Request.Builder = builder
        .header("Authorization", "Bearer $connectionKey")
        .header(PEER_ID_HEADER, peerId)
}

internal const val PEER_ID_HEADER = "X-Kemo-Peer-Id"
internal const val CHANNEL_HEADER = "X-Kemo-Channel"
internal const val BOUND_USER_HEADER = "X-Kemo-Bound-User"

internal fun bridgeBaseUrl(value: String): HttpUrl {
    val url = value.trim().toHttpUrlOrNull()
        ?: bindingFailure(BridgeBindingException.Problem.InvalidAddress)
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.query != null || url.fragment != null) {
        bindingFailure(BridgeBindingException.Problem.InvalidAddress)
    }
    return url.newBuilder().encodedPath(url.encodedPath.trimEnd('/') + "/").build()
}

internal fun bridgePeerId(value: String): String {
    val trimmed = value.trim()
    val id = runCatching { UUID.fromString(trimmed).toString() }.getOrNull()
    if (id == null || !id.equals(trimmed, ignoreCase = true)) {
        bindingFailure(BridgeBindingException.Problem.InvalidPeerId)
    }
    return id
}

internal fun verifyDeviceIdentity(headers: Headers, peerId: String): String {
    if (headers[CHANNEL_HEADER] != "device") {
        bindingFailure(BridgeBindingException.Problem.DeviceChannelRequired)
    }
    val user = headers[BOUND_USER_HEADER].orEmpty().trim()
    if (headers[PEER_ID_HEADER] != peerId || user.isBlank()) {
        bindingFailure(BridgeBindingException.Problem.WrongIdentity)
    }
    return user
}

internal fun bindingRejection(status: Int, error: String?, channel: String?): BridgeBindingException.Problem? =
    when {
        status == 401 && error == "auth_failed" -> BridgeBindingException.Problem.KeyRejected
        status == 403 && error in setOf("peer_not_registered", "identity_mismatch") ->
            BridgeBindingException.Problem.WrongIdentity
        status == 403 && error == "capability_not_granted" && channel == "agent" ->
            BridgeBindingException.Problem.DeviceChannelRequired
        else -> null
    }

internal fun AccountConfig.canUpdateBinding(baseUrl: HttpUrl, peerId: String): Boolean =
    (this.peerId.isBlank() || this.peerId == peerId) &&
        runCatching { bridgeBaseUrl(this.baseUrl) == baseUrl }.getOrDefault(false)
