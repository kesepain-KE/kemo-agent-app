package com.kesepain.kemoapp.data.repo

import android.content.Context
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import androidx.core.content.FileProvider
import com.kesepain.kemoapp.data.local.AccountConfig
import com.kesepain.kemoapp.data.local.AccountTransferCodec
import com.kesepain.kemoapp.data.local.AccountTransferPayload
import com.kesepain.kemoapp.data.local.Prefs
import com.kesepain.kemoapp.data.local.SecureStore
import com.kesepain.kemoapp.data.remote.ApiBundle
import com.kesepain.kemoapp.data.remote.ApiClient
import com.kesepain.kemoapp.data.remote.BridgeBindingException
import com.kesepain.kemoapp.data.remote.BridgeBindingException.Problem
import com.kesepain.kemoapp.data.remote.BridgeCredentials
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.remote.bindingFailure
import com.kesepain.kemoapp.data.remote.bridgeBaseUrl
import com.kesepain.kemoapp.data.remote.bridgePeerId
import com.kesepain.kemoapp.data.remote.canUpdateBinding
import com.kesepain.kemoapp.data.remote.ChatRequestDto
import com.kesepain.kemoapp.data.stream.ChatStreamParser
import com.kesepain.kemoapp.data.stream.StreamEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl
import okio.BufferedSink
import okio.source
import java.io.File
import java.io.IOException
import java.util.UUID

data class ManagedRunReplayEvent(val eventId: Long, val event: StreamEvent)

data class ManagedRunSnapshot(
    val runId: String,
    val sessionId: String,
    val status: String,
    val terminal: Boolean,
    val recoverable: Boolean,
    val lastEventId: Long,
    val createdAt: Long,
    val prompt: String,
    val uploadedFiles: List<String>,
    val events: List<ManagedRunReplayEvent>,
    val replayedThrough: Long,
    val error: String = "",
)

internal class ManagedRunCursor {
    var after: Long = 0
        private set

    fun accept(eventId: Long): Boolean {
        if (eventId <= 0) return true // Older streams do not number events.
        if (eventId <= after) return false
        after = eventId
        return true
    }

    fun replay(snapshot: ManagedRunSnapshot): List<StreamEvent> {
        val events = snapshot.events.mapNotNull { if (accept(it.eventId)) it.event else null }
        after = maxOf(after, snapshot.replayedThrough)
        return events
    }
}

internal fun parseManagedRunSnapshot(value: JsonElement): ManagedRunSnapshot {
    val root = value as? JsonObject ?: error("invalid run snapshot")
    fun text(name: String): String = (root[name] as? JsonPrimitive)?.contentOrNull.orEmpty()
    fun long(name: String): Long = (root[name] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
    fun bool(name: String): Boolean = (root[name] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() == true
    val parser = ChatStreamParser()
    var replayedThrough = 0L
    val events = (root["events"] as? JsonArray).orEmpty().mapNotNull { raw ->
        val item = raw as? JsonObject ?: return@mapNotNull null
        val eventId = (item["event_id"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
        replayedThrough = maxOf(replayedThrough, eventId)
        val data = (item["data"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
        parser.parsePayload(data)?.let { ManagedRunReplayEvent(eventId, it) }
    }.sortedBy { it.eventId }
    return ManagedRunSnapshot(
        runId = text("run_id"),
        sessionId = text("session_id"),
        status = text("status"),
        terminal = bool("terminal"),
        recoverable = bool("recoverable"),
        lastEventId = long("last_event_id"),
        createdAt = long("created_at"),
        prompt = text("prompt"),
        uploadedFiles = (root["uploaded_files"] as? JsonArray).orEmpty().mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull
        },
        events = events,
        replayedThrough = replayedThrough,
        error = text("error"),
    )
}

internal class ManagedRunBindingInterrupted(cause: BridgeBindingException) : IOException(cause)

internal fun resolveBindingAccount(
    accounts: List<AccountConfig>,
    editingAccount: AccountConfig?,
    baseUrl: HttpUrl,
    peerId: String,
    boundUser: String,
    displayName: String,
): AccountConfig {
    val existing = accounts.firstOrNull { it.peerId == peerId && it.canUpdateBinding(baseUrl, peerId) }
    val edited = editingAccount?.takeIf { it.canUpdateBinding(baseUrl, peerId) }
    if (edited != null && existing != null && edited.id != existing.id) bindingFailure(Problem.DifferentAccount)
    val matched = edited ?: existing
    if (matched != null && matched.boundUser != boundUser) bindingFailure(Problem.DifferentAccount)
    return AccountConfig(
        id = matched?.id ?: sha256("$baseUrl|$peerId").take(20),
        baseUrl = baseUrl.toString().trimEnd('/'),
        boundUser = boundUser,
        displayName = displayName.trim(),
        peerId = peerId,
    )
}

private fun sha256(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

class KemoRepository(private val context: Context) {
    private val prefs = Prefs(context)
    private val secure = SecureStore(context)

    var onBindingRejected: ((accountId: String, credentials: BridgeCredentials, problem: Problem) -> Unit)? = null

    suspend fun bindAccount(
        displayName: String,
        address: String,
        bindingId: String,
        connectionKey: String,
        editingAccountId: String? = null,
    ): AccountConfig = bindOrCheck(displayName, address, bindingId, connectionKey, editingAccountId, save = true)

    suspend fun checkConnection(
        address: String, bindingId: String, connectionKey: String, editingAccountId: String?,
    ) {
        bindOrCheck("", address, bindingId, connectionKey, editingAccountId, save = false)
    }

    private suspend fun bindOrCheck(
        displayName: String, address: String, bindingId: String, connectionKey: String,
        editingAccountId: String?, save: Boolean,
    ): AccountConfig = withContext(Dispatchers.IO) {
        val baseUrl = bridgeBaseUrl(address)
        val peerId = bridgePeerId(bindingId)
        val accounts = prefs.snapshot().accounts
        val editingAccount = editingAccountId?.let { id ->
            accounts.firstOrNull { it.id == id } ?: error("account not found")
        }
        val key = connectionKey.trim().ifBlank {
            if (editingAccount?.peerId == peerId && editingAccount.canUpdateBinding(baseUrl, peerId)) {
                savedConnectionKey(editingAccount.id)
            } else ""
        }
        if (key.isBlank() || key.length > 200 || key.any { it !in '!'..'~' }) {
            bindingFailure(Problem.KeyRequired)
        }
        val bundle = ApiClient.create(baseUrl, BridgeCredentials(peerId, key))
        val boundUser = bundle.validateBinding()
        val account = resolveBindingAccount(accounts, editingAccount, baseUrl, peerId, boundUser, displayName)
        if (save) prefs.saveBinding(account, secure.encrypt(key))
        else checkUpstream(bundle)
        account
    }

    suspend fun savedConnectionKey(accountId: String): String = secure.get(accountId, SecureStore.CONNECTION_KEY)

    suspend fun bundle(accountId: String? = null): Pair<AccountConfig, ApiBundle> {
        val snapshot = prefs.snapshot()
        val targetAccountId = accountId ?: snapshot.currentAccountId
        val account = snapshot.accounts.firstOrNull { it.id == targetAccountId } ?: bindingFailure(Problem.BindingRequired)
        val key = savedConnectionKey(account.id)
        if (account.peerId.isBlank() || key.isBlank()) bindingFailure(Problem.BindingRequired)
        val credentials = BridgeCredentials(account.peerId, key)
        return account to ApiClient.create(bridgeBaseUrl(account.baseUrl), credentials) { problem ->
            onBindingRejected?.invoke(account.id, credentials, problem)
        }
    }

    suspend fun verifySavedBinding(accountId: String) {
        val (account, bundle) = bundle(accountId)
        if (bundle.validateBinding() != account.boundUser) bindingFailure(Problem.WrongIdentity)
    }

    suspend fun checkSavedConnection(accountId: String) {
        val (account, bundle) = bundle(accountId)
        if (bundle.validateBinding() != account.boundUser) bindingFailure(Problem.WrongIdentity)
        checkUpstream(bundle)
    }

    private suspend fun checkUpstream(bundle: ApiBundle) {
        val result = readJson(bundle.rest.health()) as? JsonObject
        when ((result?.get("upstream") as? JsonPrimitive)?.contentOrNull) {
            "online" -> Unit
            "offline" -> throw FrameworkOffline()
            else -> throw ConnectionCheckUnavailable()
        }
    }

    suspend fun exportAccount(accountId: String, password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        val account = prefs.snapshot().accounts.firstOrNull { it.id == accountId }
            ?: error("account not found")
        val key = savedConnectionKey(accountId)
        if (account.peerId.isBlank() || key.isBlank()) bindingFailure(Problem.BindingRequired)
        AccountTransferCodec.encrypt(
            AccountTransferPayload(
                displayName = account.displayName,
                baseUrl = account.baseUrl,
                peerId = account.peerId,
                connectionKey = key,
            ),
            password,
        )
    }

    suspend fun importAccount(fileBytes: ByteArray, password: CharArray): AccountConfig {
        val payload = withContext(Dispatchers.IO) { AccountTransferCodec.decrypt(fileBytes, password) }
        return bindAccount(payload.displayName, payload.baseUrl, payload.peerId, payload.connectionKey)
    }

    suspend fun appPasswordConfigured(accountId: String): Boolean =
        secure.get(accountId, SecureStore.APP_PASSWORD_HASH).isNotBlank()

    suspend fun verifyAppPassword(accountId: String, value: String): Boolean =
        secure.get(accountId, SecureStore.APP_PASSWORD_HASH) == sha256(value)

    suspend fun deleteAccount(accountId: String) = prefs.removeAccount(accountId)


    suspend fun conversations(
        limit: Int = 50, accountId: String? = null, before: String = "", query: String = "",
        date: String? = null, tag: Long? = null,
    ): JsonElement = call(accountId) { it.conversations(limit, before, query, date, tag) }

    internal inner class Mobile(val account: String) {
        suspend fun health() = call(account) { it.health() }
        suspend fun tags(offset: Int) = call(account) { it.tags(offset) }
        suspend fun sections(columns: String, session: String? = null) = call(account) {
            it.sections(columns, session?.takeIf(String::isNotBlank))
        }
        suspend fun usage(period: String, dimension: String, page: Int, filters: Map<String, String>) =
            call(account) { it.report(filters + mapOf("period" to period, "dimension" to dimension, "page" to page.toString())) }
        suspend fun memory(query: String) = call(account) {
            if (query.isEmpty()) it.memory() else it.searchMemory(jsonBody("query" to query))
        }
        suspend fun memoryItem(tier: String, file: String) = call(account) { it.memoryItem(tier, file) }
        suspend fun sources(ref: String, archive: String?, offset: Int) = call(account) { it.sources(ref, archive, offset) }
        suspend fun board(session: String) = call(account) { it.board(session) }
        suspend fun summary(session: String) = call(account) { it.summary(session) }
        suspend fun decisions(session: String) = call(account) { it.decisions(session) }
        suspend fun answer(session: String, decision: String, option: String, text: String): JsonElement {
            require(option.isNotBlank() xor text.isNotBlank())
            return call(account) {
                it.answer(session, decision, if (option.isNotBlank()) jsonBody("option_id" to option) else jsonBody("text" to text.trim()))
            }
        }
        suspend fun earlier(session: String, before: Long) = call(account) { it.conversationMessages(session, before = before) }
        suspend fun process(session: String, turn: String, after: Long) =
            call(account) { it.conversationMessages(session, view = "process", turn = turn, after = after) }
        suspend fun tool(session: String, turn: String, seq: Long) =
            call(account) { it.conversationMessages(session, view = "tool", turn = turn, tool = seq) }
    }

    suspend fun activeConversation(clientId: String, accountId: String? = null): JsonElement =
        call(accountId) { it.activeConversation(clientId) }
    suspend fun deleteAllConversations(accountId: String): JsonElement = call(accountId) { it.deleteAllConversations() }
    suspend fun renameConversation(id: String, title: String, accountId: String): JsonElement =
        call(accountId) { it.renameConversation(id, jsonBody("title" to title)) }
    suspend fun conversationMessages(id: String, accountId: String? = null): JsonElement =
        call(accountId) { it.conversationMessages(id) }
    suspend fun deleteConversation(id: String, clientId: String = "", accountId: String? = null): JsonElement =
        call(accountId) { it.deleteConversation(id, clientId) }
    suspend fun closeConversation(id: String, clientId: String = ""): JsonElement =
        call { it.closeConversation(id, clientId) }
    suspend fun reopenConversation(id: String, clientId: String, accountId: String): JsonElement =
        call(accountId) { it.reopenConversation(id, clientId) }
    suspend fun compressConversation(id: String): JsonElement = call { it.compressConversation(id) }
    suspend fun withdrawIntegration(id: String, turn: String, expectedCount: Int, prompt: String, accountId: String, files: Map<String, String>): JsonElement {
        val body = ApiClient.json.encodeToString(
            buildJsonObject {
                put("expected_integration_id", turn)
                if (files.isNotEmpty()) {
                    put("uploaded_files", JsonArray(files.keys.map(::JsonPrimitive)))
                    put("upload_checksums", JsonObject(files.mapValues { JsonPrimitive(it.value) }))
                }
                put("expected_integration_count", expectedCount)
                put("prompt", prompt)
            },
        ).toRequestBody(ApiClient.jsonMediaType)
        return call(accountId) { it.withdrawIntegration(id, body) }
    }
    suspend fun submitGuidance(
        runId: String,
        sessionId: String,
        guidance: String,
        guidanceId: String,
        uploadedFiles: List<String>,
        accountId: String,
    ): JsonElement {
        val body = ApiClient.json.encodeToString(
            buildJsonObject {
                put("run_id", runId)
            put("session_id", sessionId)
                put("guidance", guidance)
                put("guidance_id", guidanceId)
                put("uploaded_files", kotlinx.serialization.json.buildJsonArray {
                    uploadedFiles.forEach { add(JsonPrimitive(it)) }
                })
            },
        ).toRequestBody(ApiClient.jsonMediaType)
        return call(accountId) { it.submitGuidance(body) }
    }
    suspend fun cancelRun(runId: String, sessionId: String, accountId: String): JsonElement =
        call(accountId) { it.cancelRun(runId, sessionId) }

    suspend fun activeRuns(clientId: String, sessionId: String = "", accountId: String? = null): JsonElement =
        call(accountId) { it.activeRuns(clientId, sessionId) }

    suspend fun runSnapshot(runId: String, sessionId: String, after: Long, accountId: String): ManagedRunSnapshot =
        parseManagedRunSnapshot(call(accountId) { it.runSnapshot(runId, sessionId, after) })
    suspend fun taskPlans(sessionId: String, accountId: String): JsonElement = call(accountId) { it.taskPlans(sessionId) }
    suspend fun cron(accountId: String? = null): JsonElement = call(accountId) { it.cron() }
    suspend fun cronDetail(id: String, accountId: String): JsonElement = call(accountId) { it.cronDetail(id) }
    suspend fun status(sessionId: String = "", clientId: String = "", accountId: String? = null): JsonElement =
        call(accountId) { it.status(sessionId, clientId) }
    suspend fun expands(accountId: String? = null): JsonElement = call(accountId) { it.expands() }
    suspend fun expandsData(accountId: String? = null): JsonElement = call(accountId) { it.expandsData() }
    suspend fun senses(accountId: String? = null): JsonElement = call(accountId) { it.senses() }
    suspend fun files(
        scope: String,
        path: String = "",
        page: Int = 1,
        accountId: String? = null,
        refresh: Boolean = false,
    ): JsonElement = call(accountId) { it.files(scope, path, page, refresh = refresh) }
    suspend fun uploadFile(uri: Uri, accountId: String): JsonElement = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment.orEmpty().substringAfterLast('/').substringAfterLast('\\')
        var length = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) displayName = cursor.getString(nameIndex).orEmpty()
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) length = cursor.getLong(sizeIndex)
            }
        }
        val safeName = displayName.substringAfterLast('/').substringAfterLast('\\').trim().ifBlank { "upload.bin" }.take(240)
        require(length < 0 || length <= MAX_UPLOAD_BYTES) { "文件超过最大限制 80 MB" }
        val mediaType = resolver.getType(uri)?.toMediaTypeOrNull()
        val body = object : RequestBody() {
            override fun contentType() = mediaType
            override fun contentLength(): Long = length
            override fun writeTo(sink: BufferedSink) {
                val input = resolver.openInputStream(uri) ?: error("无法读取所选文件")
                input.use { sink.writeAll(it.source()) }
            }
        }
        val part = MultipartBody.Part.createFormData("file", safeName, body)
        val (account, bundle) = bundle(accountId)
        val result = readJson(bundle.rest.uploadFile(part)).jsonObject
        val path = (result["relative_path"] as? JsonPrimitive)?.contentOrNull
            ?: scopedFilePath(FileArea.Upload, account.boundUser, (result["path"] as? JsonPrimitive)?.contentOrNull.orEmpty())
        require(path.isNotBlank() && '/' !in path && '\\' !in path)
        JsonObject(result + ("relative_path" to JsonPrimitive(path)))
    }

    suspend fun cacheChatMedia(
        path: String,
        name: String,
        scope: String = "download",
        accountId: String,
    ): String = withContext(Dispatchers.IO) {
        val file = RemoteFile(if (scope == "upload") FileArea.Upload else FileArea.Generated, path, name)
        val directory = File(context.cacheDir, "chat-media").apply { mkdirs() }
        val suffix = name.substringAfterLast('.', "").filter { it.isLetterOrDigit() }.take(12)
        val target = File.createTempFile("media-", ".$suffix", directory)
        try {
            readFile(file, accountId, preview = false) { body ->
                target.outputStream().use { writeBounded(body, it, MAX_MEDIA_BYTES) }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target).toString()
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
    }

    suspend fun knowledge(accountId: String): JsonElement = call(accountId) { it.knowledge() }
    suspend fun skills(accountId: String): JsonElement = call(accountId) { it.skills() }
    suspend fun tokenUsage(group: String, accountId: String): JsonElement = call(accountId) { it.tokenUsage(group) }
    suspend fun artifacts(accountId: String): JsonElement = call(accountId) { it.artifacts() }
    suspend fun revokeArtifact(id: String, accountId: String): JsonElement = call(accountId) { it.revokeArtifact(id) }

    suspend fun previewFile(file: RemoteFile, accountId: String): FilePreviewPayload {
        var target: File? = null
        try {
            return withContext(Dispatchers.IO) {
                readFile(file, accountId, preview = true) { body ->
                    val mime = body.contentType()?.toString()?.substringBefore(';').orEmpty()
                    val limit = when {
                        mime.startsWith("video/") || mime.startsWith("audio/") -> MAX_MEDIA_BYTES
                        mime.startsWith("text/") -> 4L * 1024L * 1024L
                        else -> 64L * 1024L * 1024L
                    }
                    val cache = File.createTempFile("kemo-preview-", ".tmp", context.cacheDir)
                    target = cache
                    cache.outputStream().use { writeBounded(body, it, limit) }
                    FilePreviewPayload(cache, mime, if (mime.startsWith("text/")) cache.readText() else "")
                }
            }
        } catch (failure: Throwable) {
            target?.delete()
            throw failure
        }
    }

    suspend fun changeFile(file: RemoteFile, change: FileChange, name: String, accountId: String): JsonElement {
        require(file.area.writable)
        val body = jsonBody("action" to change.wireName, "name" to name)
        return call(accountId) {
            if (file.area.knowledge) it.changeKnowledge(file.path, body)
            else it.changeFile(file.area.scope, file.path, body)
        }
    }

    private suspend fun <T> readFile(
        file: RemoteFile, accountId: String, preview: Boolean, consume: (ResponseBody) -> T,
    ): T {
        val (account, bundle) = bundle(accountId)
        val path = scopedFilePath(file.area, account.boundUser, file.path)
        val url = bundle.baseUrl.newBuilder()
        if (file.grantId.isNotBlank()) {
            url.addPathSegments("v1/artifacts").addPathSegment(file.grantId).addPathSegment("content")
        } else if (!preview && file.area == FileArea.Generated) {
            val grant = (readJson(bundle.rest.fileGrant(path)).jsonObject["grant_id"] as? JsonPrimitive)?.contentOrNull
            require(!grant.isNullOrBlank()) { "missing artifact grant" }
            url.addPathSegments("v1/artifacts").addPathSegment(grant).addPathSegment("content")
        } else {
            val group = if (file.area.knowledge) "knowledge" else "files"
            val operation = if (preview) "preview" else if (file.area.knowledge) "download" else "content"
            url.addPathSegments("v1/$group").addPathSegment(file.area.scope).addPathSegment(operation)
                .addQueryParameter("path", path)
        }
        val request = Request.Builder().url(url.build()).header("Accept", "*/*").build()
        val client = bundle.client.newBuilder().readTimeout(65, java.util.concurrent.TimeUnit.SECONDS).build()
        return executeCancellable(client.newCall(request)) { response ->
            if (!response.isSuccessful) {
                throw BridgeHttpException(response.code, bridgeCode(response.peekBody(2048).string()))
            }
            consume(response.body ?: error("empty file response"))
        }
    }

    private fun writeBounded(body: ResponseBody, output: java.io.OutputStream, limit: Long) {
        if (body.contentLength() > limit) throw FilePreviewTooLarge()
        body.byteStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw FilePreviewTooLarge()
                output.write(buffer, 0, count)
            }
        }
    }

    private fun jsonBody(vararg fields: Pair<String, String>): RequestBody =
        ApiClient.json.encodeToString(JsonObject(fields.associate { (key, value) -> key to JsonPrimitive(value) }))
            .toRequestBody(ApiClient.jsonMediaType)

    suspend fun models(refresh: Boolean = false): JsonElement = call { it.models(refresh) }
    suspend fun modelCapabilities(model: String, refresh: Boolean = false): JsonElement = call { it.modelCapabilities(model, refresh) }
    suspend fun config(accountId: String? = null): JsonElement = call(accountId) { it.config() }
    suspend fun frameworkVersion(accountId: String): JsonElement = call(accountId) { it.frameworkVersion() }

    suspend fun avatar(accountId: String? = null): ByteArray? = withContext(Dispatchers.IO) {
        val (_, bundle) = bundle(accountId)
        val response = bundle.rest.avatar()
        if (response.code() == 204) return@withContext null
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            error("avatar request failed (${response.code()})")
        }
        response.body()?.bytes()
    }

    suspend fun taskAction(id: String, action: String, sessionId: String, accountId: String): JsonElement =
        call(accountId) { it.taskAction(id, action, sessionId) }
    suspend fun createCron(rawJson: String): JsonElement = call { it.createCron(rawJson.toRequestBody(ApiClient.jsonMediaType)) }
    suspend fun updateCron(id: String, rawJson: String): JsonElement = call { it.updateCron(id, rawJson.toRequestBody(ApiClient.jsonMediaType)) }
    suspend fun deleteCron(id: String): JsonElement = call { it.deleteCron(id) }
    suspend fun downloadFile(file: RemoteFile, accountId: String): String = withContext(Dispatchers.IO) {
        val configuredTree = prefs.snapshot().downloadDirectoryUri.takeIf(String::isNotBlank)
        readFile(file, accountId, preview = false) { body -> storeDownload(file, body, configuredTree) }
    }

    private fun storeDownload(file: RemoteFile, body: ResponseBody, configuredTree: String?): String {
        val fileName = file.name.substringAfterLast('/').substringAfterLast('\\').ifBlank { "download.bin" }
        val mimeType = body.contentType()?.toString()?.substringBefore(';') ?: "application/octet-stream"
        if (configuredTree != null) {
            val tree = DocumentFile.fromTreeUri(context, Uri.parse(configuredTree)) ?: error("下载目录不可访问")
            var candidate = fileName
            var index = 2
            while (tree.findFile(candidate) != null) {
                val dot = fileName.lastIndexOf('.')
                val stem = if (dot > 0) fileName.substring(0, dot) else fileName
                val suffix = if (dot > 0) fileName.substring(dot) else ""
                candidate = "$stem ($index)$suffix"
                index += 1
            }
            val target = tree.createFile(mimeType, candidate) ?: error("无法在所选目录创建文件")
            try {
                context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                } ?: error("无法写入下载文件")
            } catch (failure: Throwable) {
                target.delete()
                throw failure
            }
            return target.uri.toString()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val target = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建系统下载文件")
            try {
                context.contentResolver.openOutputStream(target, "w")?.use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                } ?: error("无法写入系统下载目录")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                context.contentResolver.update(target, values, null, null)
                return target.toString()
            } catch (failure: Throwable) {
                context.contentResolver.delete(target, null, null)
                throw failure
            }
        }
        val directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        directory.mkdirs()
        var target = File(directory, fileName)
        var index = 2
        while (!target.createNewFile()) target = File(directory, "(${index++}) $fileName")
        try {
            body.byteStream().use { input -> target.outputStream().use(input::copyTo) }
            return target.absolutePath
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
    }

    suspend fun setModel(model: String): JsonElement {
        val body = ApiClient.json.encodeToString(buildJsonObject { put("model", model) }).toRequestBody(ApiClient.jsonMediaType)
        return call { it.setModel(body) }
    }

    suspend fun patchConfig(changes: JsonObject): JsonElement {
        val body = ApiClient.json.encodeToString(buildJsonObject { put("changes", changes) }).toRequestBody(ApiClient.jsonMediaType)
        return call { it.patchConfig(body) }
    }

    suspend fun streamChat(
        prompt: String,
        sessionId: String,
        runId: String,
        clientId: String,
        uploadedFiles: List<String>,
        reasoningEffort: String,
        accountId: String? = null,
        onEvent: (StreamEvent) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val (account, bundle) = bundle(accountId)
        val parser = ChatStreamParser()
        val body = ChatRequestDto(
            sessionId = sessionId,
            prompt = prompt,
            runId = runId,
            clientId = clientId,
            uploadedFiles = uploadedFiles,
            reasoningEffort = reasoningEffort,
        )
        // An SSE response can legitimately wait longer than OkHttp's 10-second default
        // read timeout before the first token arrives. Use an unbounded read timeout for
        // this single streaming call while keeping normal REST calls protected by the
        // default client timeout.
        val streamClient = bundle.client.newBuilder()
            .readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
            .build()
        val cursor = ManagedRunCursor()
        var terminal = false
        var initialFailure: Throwable? = null
        fun dispatch(event: StreamEvent) {
            onEvent(event)
            if (event is StreamEvent.Done || event is StreamEvent.Error) terminal = true
        }
        fun dispatchNew(eventId: Long, event: StreamEvent) {
            if (cursor.accept(eventId)) dispatch(event)
        }
        try {
            executeCancellable(streamClient.newCall(ApiClient.chatRequest(bundle, body))) { response ->
                if (!response.isSuccessful) {
                    throw BridgeHttpException(response.code)
                }
                consumeSse(response, parser, ::dispatchNew)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (rejected: BridgeBindingException) {
            throw rejected
        } catch (failure: Exception) {
            if (failure is BridgeHttpException && failure.status in listOf(400, 401, 403, 422)) throw failure
            initialFailure = failure
        }

        // The bridge owns the upstream run independently. A mobile socket loss
        // therefore means "reattach", never "mark the assistant response as
        // failed". Snapshot replay closes any event gap before the new stream.
        while (!terminal) {
            currentCoroutineContext().ensureActive()
            val after = cursor.after
            val snapshot = try {
                runSnapshot(runId, sessionId, after, account.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (rejected: BridgeBindingException) {
                throw ManagedRunBindingInterrupted(rejected)
            } catch (failure: Exception) {
                if (failure is BridgeHttpException && failure.status == 404) throw (initialFailure ?: failure)
                delay(MANAGED_RUN_RECONNECT_DELAY_MS)
                continue
            }
            initialFailure = null
            cursor.replay(snapshot).forEach(::dispatch)
            if (terminal) break
            if (snapshot.terminal) {
                // The snapshot can be capped before the committed terminal frame.
                if (cursor.after > after && cursor.after < snapshot.lastEventId) continue
                dispatch(StreamEvent.Done(null, snapshot.status))
                break
            }
            try {
                resumeRun(runId, sessionId, cursor.after, account.id, ::dispatchNew)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (rejected: BridgeBindingException) {
                throw ManagedRunBindingInterrupted(rejected)
            } catch (_: Exception) {
                delay(MANAGED_RUN_RECONNECT_DELAY_MS)
            }
        }
    }

    suspend fun resumeRun(
        runId: String,
        sessionId: String,
        after: Long,
        accountId: String,
        onEvent: (eventId: Long, event: StreamEvent) -> Unit,
    ): Unit = withContext(Dispatchers.IO) {
        val (_, bundle) = bundle(accountId)
        val parser = ChatStreamParser()
        val url = bundle.baseUrl.newBuilder()
            .addPathSegments("v1/runs")
            .addPathSegment(runId)
            .addPathSegment("stream")
            .addQueryParameter("session_id", sessionId)
            .addQueryParameter("after", after.coerceAtLeast(0).toString())
            .build()
        val request = Request.Builder().url(url).get().header("Accept", "text/event-stream").build()
        val streamClient = bundle.client.newBuilder()
            .readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
            .build()
        executeCancellable(streamClient.newCall(request)) { response ->
            if (!response.isSuccessful) {
                throw BridgeHttpException(response.code)
            }
            consumeSse(response, parser, onEvent)
        }
    }

    /**
     * Keeps cancellation attached until the response body has been fully consumed.
     * Returning a raw [okhttp3.Response] would dispose the cancellation hook before
     * [consumeSse] starts its unbounded read, leaving an old account stream alive
     * after a local account switch.
     */
    private suspend fun <T> executeCancellable(
        call: okhttp3.Call,
        consume: (okhttp3.Response) -> T,
    ): T = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        try {
            val result = call.execute().use(consume)
            if (continuation.isActive) continuation.resumeWith(Result.success(result))
        } catch (failure: Throwable) {
            if (continuation.isActive) continuation.resumeWith(Result.failure(failure))
        }
    }

    private fun consumeSse(
        response: okhttp3.Response,
        parser: ChatStreamParser,
        onEvent: (eventId: Long, event: StreamEvent) -> Unit,
    ) {
        val source = response.body?.source() ?: error("empty chat stream")
        val dataLines = mutableListOf<String>()
        var eventId = 0L
        var terminal = false
        fun dispatchFrame() {
            if (dataLines.isNotEmpty()) {
                parser.parsePayload(dataLines.joinToString("\n"))?.let { event ->
                    onEvent(eventId, event)
                    terminal = event is StreamEvent.Done || event is StreamEvent.Error
                }
            }
            dataLines.clear()
            eventId = 0L
        }
        while (!terminal && !source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            when {
                line.isBlank() -> dispatchFrame()
                line.startsWith("id:") -> eventId = line.removePrefix("id:").trim().toLongOrNull() ?: 0L
                line.startsWith("data:") -> dataLines += line.removePrefix("data:").trimStart()
            }
        }
        dispatchFrame()
    }

    suspend fun changeAppPassword(accountId: String, oldPassword: String, newPassword: String): Boolean {
        if (appPasswordConfigured(accountId) && !verifyAppPassword(accountId, oldPassword)) return false
        secure.put(accountId, SecureStore.APP_PASSWORD_HASH, sha256(newPassword))
        return true
    }

    suspend fun updateWidgetSummary() {
        val snapshot = prefs.snapshot()
        val accountId = snapshot.currentAccountId
        val sessionId = snapshot.chatSessionId
        val data = if (accountId.isBlank() || sessionId.isBlank()) JsonArray(emptyList()) else {
            try {
                taskPlans(sessionId, accountId)
            } catch (_: BridgeBindingException) {
                JsonArray(emptyList())
            }
        }
        val items = flattenObjects(data)
        val pending = items.count { (it["status"] as? JsonPrimitive)?.contentOrNull in setOf("pending", "approved", "awaiting_approval") }
        val latest = items.firstNotNullOfOrNull {
            (it["title"] as? JsonPrimitive)?.contentOrNull ?: (it["name"] as? JsonPrimitive)?.contentOrNull
        }.orEmpty()
        prefs.setWidgetSummary(accountId, sessionId, pending, latest)
    }

    private suspend fun call(
        accountId: String? = null,
        block: suspend (com.kesepain.kemoapp.data.remote.RestApi) -> retrofit2.Response<okhttp3.ResponseBody>,
    ): JsonElement {
        val (_, bundle) = bundle(accountId)
        return readJson(block(bundle.rest))
    }

    private fun readJson(response: retrofit2.Response<ResponseBody>): JsonElement {
        if (!response.isSuccessful) {
            val code = response.errorBody()?.use { bridgeCode(it.string()) }
            throw BridgeHttpException(response.code(), code)
        }
        val text = response.body()?.string().orEmpty()
        return if (text.isBlank()) JsonObject(emptyMap()) else ApiClient.json.parseToJsonElement(text)
    }

    private fun bridgeCode(text: String): String? = runCatching {
        val fields = ApiClient.json.parseToJsonElement(text).jsonObject
        ((fields["error"] ?: fields["detail"]) as? JsonPrimitive)?.contentOrNull
    }.getOrNull()

    companion object {
        private const val MAX_UPLOAD_BYTES = 80L * 1024L * 1024L
        private const val MAX_MEDIA_BYTES = 300L * 1024L * 1024L
        private const val MANAGED_RUN_RECONNECT_DELAY_MS = 1_500L
        fun flattenObjects(value: JsonElement): List<JsonObject> {
            val result = mutableListOf<JsonObject>()
            fun walk(item: JsonElement) {
                when (item) {
                    is JsonObject -> { result += item; item.values.forEach(::walk) }
                    is kotlinx.serialization.json.JsonArray -> item.forEach(::walk)
                    else -> Unit
                }
            }
            walk(value)
            return result
        }
    }
}
