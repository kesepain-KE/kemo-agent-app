package com.kesepain.kemoapp.data.stream

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

internal fun parseHistoryMessages(payload: JsonElement, sessionId: String): List<ChatEntry> {
    val root = payload as? JsonObject
    val reported = (root?.get("session_id") as? JsonPrimitive)?.contentOrNull
    require(reported.isNullOrBlank() || reported == sessionId)
    val messages = when (payload) {
        is JsonArray -> payload
        is JsonObject -> payload["messages"] as? JsonArray ?: payload["items"] as? JsonArray ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }
    fun contentText(value: JsonElement?): String = when (value) {
        is JsonPrimitive -> value.contentOrNull.orEmpty()
        is JsonArray -> value.joinToString("") { block ->
            val item = block as? JsonObject
            item?.string("text").orEmpty().ifBlank { item?.string("content").orEmpty() }
        }
        else -> ""
    }
    fun attachment(value: JsonElement): ChatAttachmentUi? {
        val item = value as? JsonObject ?: return null
        val path = item.string("relative_path").ifBlank { item.string("path") }
        val name = item.string("name").ifBlank { path.substringAfterLast('/').substringAfterLast('\\') }
        if (path.isBlank() || name.isBlank()) return null
        return ChatAttachmentUi(
            name = name,
            path = path,
            mimeType = item.string("mime_type").ifBlank { "application/octet-stream" },
            mediaKind = item.string("media_kind").ifBlank { "file" },
            size = item.number("size"),
            checksum = item.string("checksum_sha256"),
        )
    }
    fun artifacts(value: JsonElement?): List<ChatMediaUi> = (value as? JsonArray).orEmpty().mapNotNull { element ->
        val item = element as? JsonObject ?: return@mapNotNull null
        val assetId = item.string("asset_id")
        val path = item.string("path")
        val name = item.string("name").ifBlank { path.substringAfterLast('/').substringAfterLast('\\') }
        if (assetId.isBlank() || path.isBlank() || name.isBlank()) return@mapNotNull null
        ChatMediaUi(
            assetId = assetId,
            type = item.string("type").ifBlank { "file" },
            name = name,
            path = path,
            mimeType = item.string("mime_type").ifBlank { "application/octet-stream" },
            size = item.number("size"),
            checksumSha256 = item.string("checksum_sha256"),
            durationMs = item.number("duration_ms"),
        )
    }
    if (root?.get("cards") is JsonArray && (root.string("engine") == "cardstream" || root["integrations"] is JsonArray)) {
        val entries = parseCardHistory(root, sessionId, ::contentText, ::attachment, ::artifacts)
        val pagination = root["pagination"] as? JsonObject
        if (pagination?.string("cursor_unit") == "integration" && pagination["has_more_before"] == JsonPrimitive(true) && entries.isNotEmpty()) {
            return listOf(entries.first().copy(earlierCursor = pagination.number("next_before"))) + entries.drop(1)
        }
        return entries
    }
    val metrics = (root?.get("round_metrics") as? JsonArray).orEmpty()
        .mapNotNull { it as? JsonObject }
        .associateBy { it.number("round").toInt() }
    val traces = (root?.get("round_traces") as? JsonArray).orEmpty()
        .mapNotNull { it as? JsonObject }
        .associateBy { it.number("round").toInt() }
    var round = ((root?.get("pagination") as? JsonObject)?.number("first_round") ?: 1L).toInt().coerceAtLeast(1) - 1
    return buildList {
        messages.forEachIndexed { index, element ->
            val item = element as? JsonObject ?: return@forEachIndexed
            val role = item.string("role").lowercase()
            val text = contentText(item["content"] ?: item["text"] ?: item["message"])
            if (role == "user") {
                round += 1
                val inputAttachments = (item["attachments"] as? JsonArray).orEmpty().mapNotNull(::attachment)
                if (text.isNotBlank() || inputAttachments.isNotEmpty()) {
                    add(ChatEntry("history-$sessionId-$index", ChatRole.USER, text = text, attachments = inputAttachments))
                }
                return@forEachIndexed
            }
            if (role != "assistant") return@forEachIndexed
            val trace = traces[round]
            val tools = (trace?.get("tools") as? JsonArray).orEmpty().mapNotNull { toolValue ->
                val tool = toolValue as? JsonObject ?: return@mapNotNull null
                val callId = tool.string("call_id").ifBlank { "history-tool-$round-${tool.hashCode()}" }
                val status = when (tool.string("status").lowercase()) {
                    "running" -> ToolStatus.RUNNING
                    "completed", "success", "duplicate_reused" -> ToolStatus.SUCCESS
                    else -> ToolStatus.FAILED
                }
                ToolCallUi(
                    callId = callId,
                    name = tool.string("name"),
                    arguments = tool.string("arguments_text"),
                    status = status,
                    resultPreview = tool.string("result_text"),
                    elapsedMs = tool.number("elapsed_ms"),
                )
            }
            val metric = metrics[round]
            val usageObject = metric?.get("usage") as? JsonObject
            val promptTokens = usageObject?.number("prompt_tokens") ?: 0L
            val totalTokens = usageObject?.number("total_tokens")?.takeIf { it > 0 }
                ?: promptTokens + (usageObject?.number("completion_tokens") ?: 0L)
            val cachedTokens = usageObject?.number("cached_prompt_tokens") ?: 0L
            val usage = metric?.let {
                ChatUsageUi(
                    totalTokens = totalTokens,
                    cacheHitRate = if (promptTokens > 0) cachedTokens.toDouble() / promptTokens else 0.0,
                    elapsedMs = it.number("elapsed_ms"),
                )
            }
            val media = (
                artifacts(metric?.get("artifacts")) +
                    (trace?.get("tools") as? JsonArray).orEmpty().flatMap { tool -> artifacts((tool as? JsonObject)?.get("artifacts")) }
                ).distinctBy { "${it.assetId}:${it.path}" }
            if (text.isNotBlank() || trace?.string("reasoning").orEmpty().isNotBlank() || tools.isNotEmpty() || media.isNotEmpty()) {
                add(
                    ChatEntry(
                        id = "history-$sessionId-$index",
                        role = ChatRole.ASSISTANT,
                        text = text,
                        reasoning = trace?.string("reasoning").orEmpty(),
                        tools = tools,
                        usage = usage,
                        media = media,
                    ),
                )
            }
            val details = metric?.get("guidance_details") as? JsonArray
            if (!details.isNullOrEmpty()) {
                details.forEachIndexed { guidanceIndex, detailValue ->
                    val detail = detailValue as? JsonObject ?: return@forEachIndexed
                    val guidanceAttachments = (detail["uploaded_files"] as? JsonArray).orEmpty().mapNotNull(::attachment)
                    add(
                        ChatEntry(
                            id = detail.string("id").ifBlank { "history-guidance-$round-$guidanceIndex" },
                            role = ChatRole.GUIDANCE,
                            text = detail.string("display_text").ifBlank { detail.string("text") },
                            attachments = guidanceAttachments,
                            guidanceStatus = GuidanceStatus.COMPLETED,
                        ),
                    )
                }
            } else {
                (metric?.get("guidance") as? JsonArray).orEmpty().forEachIndexed { guidanceIndex, guidance ->
                    val value = (guidance as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (value.isNotBlank()) add(ChatEntry("history-guidance-$round-$guidanceIndex", ChatRole.GUIDANCE, text = value, guidanceStatus = GuidanceStatus.COMPLETED))
                }
            }
        }
    }
}

private fun parseCardHistory(
    root: JsonObject,
    sessionId: String,
    contentText: (JsonElement?) -> String,
    attachment: (JsonElement) -> ChatAttachmentUi?,
    artifacts: (JsonElement?) -> List<ChatMediaUi>,
): List<ChatEntry> = buildList {
    val metrics = root.objects("integrations").associateBy { it.string("integration_id") }
    val cards = (metrics.values.mapNotNull { it["initial_card"] as? JsonObject } + root.objects("cards"))
        .associateBy { it.string("card_id") }
        .values.sortedBy { it.number("seq") }
    val groups = cards.groupBy { it.string("integration_id") }
    for ((id, group) in groups) {
        val metric = metrics[id]
        if ((metric?.get("withdrawn") as? JsonPrimitive)?.booleanOrNull == true) continue
        val status = metric?.string("status").orEmpty()
        val closed = (metric?.get("response_closed") as? JsonPrimitive)?.booleanOrNull == true
        val guidance = metric?.objects("guidance_details").orEmpty().associateBy { it.string("id") }
        val userEntries = mutableListOf<ChatEntry>()
        val guidanceEntries = mutableListOf<ChatEntry>()
        val finals = mutableSetOf<Int>()
        var assistant = ChatEntry("history-$sessionId-$id", ChatRole.ASSISTANT, integrationId = id,
            hasProcess = metric?.get("has_process") == JsonPrimitive(true))
        for (card in group) {
            val cardId = "history-$sessionId-${card.string("card_id")}"
            val tool = card["tool"] as? JsonObject
            if (tool != null) {
                val call = tool.toHistoryTool(cardId).copy(turn = id, session = sessionId, detailSeq = tool.number("detail_seq"))
                assistant = assistant.recordAssistantTool(call)
                assistant = assistant.copy(media = assistant.media + artifacts(tool["artifacts"]))
                continue
            }
            val message = card["message"] as? JsonObject ?: continue
            val level = card.string("raw_level").ifBlank { message.string("level") }
            val text = contentText(message["content"])
            when (message.string("role")) {
                "user" -> {
                    val attachments = (message["attachments"] as? JsonArray).orEmpty().mapNotNull(attachment)
                    if (text.isBlank() && attachments.isEmpty()) continue
                    if (level == "guidance") {
                        val detail = guidance[message.string("guidance_id")]
                        guidanceEntries += ChatEntry(
                            cardId, ChatRole.GUIDANCE, text = text, attachments = attachments,
                            processOwnerId = assistant.id,
                            guidanceStatus = when {
                                (detail?.get("ok") as? JsonPrimitive)?.booleanOrNull == false ||
                                    detail?.string("status") == "not_applied" -> GuidanceStatus.ERROR
                                !closed -> GuidanceStatus.ACCEPTED
                                card.number("seq") <= (metric?.number("acknowledged_seq") ?: 0L) -> GuidanceStatus.COMPLETED
                                else -> GuidanceStatus.ERROR
                            },
                        )
                        assistant = assistant.recordAssistantGuidance(cardId)
                    } else {
                        userEntries += ChatEntry(cardId, ChatRole.USER, text = text, attachments = attachments, integrationId = id,
                            integrationNumber = metric?.number("integration_number") ?: 0L)
                    }
                }
                "assistant" -> {
                    val reasoning = message.objects("reasoning_items")
                    if (reasoning.isEmpty()) {
                        assistant = assistant.appendAssistantPart(AssistantPartKind.REASONING, message.string("reasoning"), cardId)
                    } else {
                        for (part in reasoning) {
                            assistant = assistant.appendAssistantPart(
                                AssistantPartKind.REASONING, part.string("content"),
                                part.string("item_id"), part.string("response_id"), part.string("request_id"),
                            )
                        }
                    }
                    if (text.isNotBlank()) {
                        assistant = assistant.appendAssistantPart(AssistantPartKind.TEXT, text, cardId)
                        if (level == "final") finals += assistant.assistantParts.lastIndex
                    }
                    if (message["retry_snapshot"] == JsonPrimitive(true)) assistant = assistant.sealAssistantAttempt()
                }
            }
        }
        val final = if (status == "completed" && closed && finals.isNotEmpty()) {
            AssistantFinal(finals.joinToString("\n\n") { assistant.assistantParts[it].content(assistant) }, finals)
        } else null
        assistant = assistant.copy(
            assistantFinal = final,
            usage = metric?.historyUsage(),
            media = (assistant.media + artifacts(metric?.get("artifacts"))).distinctBy { it.assetId to it.path },
        )
        addAll(userEntries)
        if (assistant.assistantParts.isNotEmpty() || assistant.media.isNotEmpty() || assistant.hasProcess) add(assistant)
        addAll(guidanceEntries)
    }
}

private fun JsonObject.toHistoryTool(id: String): ToolCallUi = ToolCallUi(
    callId = string("call_id").ifBlank { string("execution_id").ifBlank { id } },
    name = string("name"),
    arguments = string("arguments_text"),
    status = when (string("status").lowercase()) {
        "running" -> ToolStatus.RUNNING
        "completed", "success", "duplicate_reused" -> ToolStatus.SUCCESS
        "cancelled" -> ToolStatus.CANCELLED
        "timed_out_running", "stop_exit_unconfirmed", "cancelling" -> ToolStatus.STILL_RUNNING
        "handed_off" -> ToolStatus.HANDED_OFF
        else -> ToolStatus.FAILED
    },
    resultPreview = string("result_text"),
    elapsedMs = number("elapsed_ms"),
    executionId = string("execution_id"),
)

private fun JsonObject.historyUsage(): ChatUsageUi {
    val usage = this["usage"] as? JsonObject
    val prompt = usage?.number("prompt_tokens") ?: 0L
    val total = usage?.number("total_tokens")?.takeIf { it > 0 }
        ?: prompt + (usage?.number("completion_tokens") ?: 0L)
    val cached = usage?.number("cached_prompt_tokens") ?: 0L
    return ChatUsageUi(total, if (prompt > 0) cached.toDouble() / prompt else 0.0, number("elapsed_ms"))
}

private fun JsonObject.objects(key: String): List<JsonObject> =
    (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

private fun JsonObject.number(key: String): Long = (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
private fun JsonObject.string(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

internal fun List<ChatEntry>.recentHistory(): List<ChatEntry> {
    if (size <= 100) return this
    val start = (size - 100 until size).firstOrNull { this[it].role == ChatRole.USER && this[it].integrationNumber > 0 }
        ?: return takeLast(100)
    return listOf(this[start].copy(earlierCursor = this[start].integrationNumber)) + drop(start + 1)
}

internal fun withdrawalUploads(history: JsonObject, turn: String, expected: List<ChatAttachmentUi>): Map<String, String>? {
    val input = history.objects("cards").singleOrNull { card ->
        card.string("integration_id") == turn && card.string("raw_level") == "initial" &&
            (card["message"] as? JsonObject)?.string("role") == "user"
    }?.get("message") as? JsonObject ?: return null
    val attachments = input["attachments"] as? JsonArray ?: return null
    if (attachments.size != expected.size || attachments.size > 20) return null
    val files = linkedMapOf<String, String>()
    for ((index, value) in attachments.withIndex()) {
        val item = value as? JsonObject ?: return null
        val path = item.string("relative_path")
        val checksum = item.string("checksum_sha256")
        val original = expected[index]
        if (item.string("scope") != "file_upload" || item["available"] != JsonPrimitive(true) ||
            path.isBlank() || path != original.path || path in files ||
            !checksum.matches(Regex("[0-9a-fA-F]{64}")) ||
            (original.checksum.isNotBlank() && !checksum.equals(original.checksum, ignoreCase = true))
        ) return null
        files[path] = checksum
    }
    return files
}
