package com.kesepain.kemoapp.data.remote

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

class ApiBundle(
    val client: OkHttpClient,
    val rest: RestApi,
    val baseUrl: HttpUrl,
    val credentials: BridgeCredentials,
) {
    suspend fun validateBinding(): String {
        val response = rest.version()
        response.body()?.close()
        response.errorBody()?.close()
        if (!response.isSuccessful) throw BridgeHttpException(response.code())
        return verifyDeviceIdentity(response.headers(), credentials.peerId)
    }

    fun eventRequest(sessionId: String): Request {
        val url = baseUrl.newBuilder()
            .addPathSegments("v1/ws")
            .addQueryParameter("session_id", sessionId)
            .build()
        return credentials.applyTo(Request.Builder().url(url)).build()
    }
}

object ApiClient {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val transport = OkHttpClient.Builder()
        .followRedirects(false)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    fun create(
        baseUrl: HttpUrl,
        credentials: BridgeCredentials,
        onBindingRejected: (BridgeBindingException.Problem) -> Unit = {},
    ): ApiBundle {
        val client = transport.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request()
                val builder = credentials.applyTo(request.newBuilder())
                if (request.header("Accept").isNullOrBlank()) builder.header("Accept", "application/json")
                val response = chain.proceed(builder.build())
                val problem = if (response.code == 401 || response.code == 403) {
                    val error = runCatching {
                        (json.parseToJsonElement(response.peekBody(2048).string()) as? JsonObject)
                            ?.get("error") as? JsonPrimitive
                    }.getOrNull()?.contentOrNull
                    bindingRejection(response.code, error, response.header(CHANNEL_HEADER))
                } else null
                if (problem != null) {
                    response.close()
                    onBindingRejected(problem)
                    bindingFailure(problem)
                }
                response
            }
            .build()
        val rest = Retrofit.Builder().baseUrl(baseUrl).client(client)
            .addConverterFactory(retrofit2.converter.scalars.ScalarsConverterFactory.create())
            .build().create(RestApi::class.java)
        return ApiBundle(client, rest, baseUrl, credentials)
    }

    fun chatRequest(bundle: ApiBundle, body: ChatRequestDto): Request = Request.Builder()
        .url(bundle.baseUrl.newBuilder().addPathSegments("v1/chat").build())
        .post(json.encodeToString(body).toRequestBody(jsonMediaType))
        .header("Accept", "text/event-stream")
        .build()
}
