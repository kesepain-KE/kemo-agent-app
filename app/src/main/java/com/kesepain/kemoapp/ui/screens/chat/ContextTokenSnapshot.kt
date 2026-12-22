package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.data.stream.ChatContextUpdate
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

internal data class ContextTokenSnapshotUi(
    val available: Boolean,
    val systemPromptTokens: Long?,
    val toolSchemaTokens: Long?,
    val conversationTokens: Long?,
    val summaryTokens: Long?,
    val otherTokens: Long?,
    val totalTokens: Long?,
    val capacityTokens: Long?,
    val modelWindow: Boolean,
    val inputLimitTokens: Long?,
    val inputLimitSource: String,
    val capabilityUnknown: Boolean,
    val compressionThreshold: Long?,
    val activeCards: Long?,
    val historyLastSeq: Long?,
    val integrationCount: Long?,
    val toolCalls: Long?,
    val percent: Double,
    val cacheHitRate: Double?,
    val measurement: String,
) {
    val estimated: Boolean get() = measurement == "estimated" || measurement == "local_estimate"
    val historyTokens: Long? get() = if (conversationTokens != null && summaryTokens != null) conversationTokens + summaryTokens else null
}

internal fun contextTokenSnapshot(
    status: JsonElement?,
    sessionId: String,
    update: ChatContextUpdate? = null,
): ContextTokenSnapshotUi {
    val root = status as? JsonObject
    val rawOverview = root.obj("overview")
    val reportedSession = rawOverview.text("session_id").ifBlank { root.obj("runtime").text("session_id") }
    val statusMatches = sessionId.isNotBlank() &&
        (reportedSession.isBlank() || reportedSession == sessionId) &&
        root.obj("runtime").text("session_id").let { it.isBlank() || it == sessionId } &&
        ((root?.get("resolved_session_id") as? JsonPrimitive)?.contentOrNull.orEmpty()).let { it.isBlank() || it == sessionId }
    val overview = rawOverview.takeIf { statusMatches }
    val window = overview.obj("context_window")
    val conversation = window.obj("conversation")
    val session = overview.obj("session_context_stats")
    val live = update?.takeIf { sessionId.isNotBlank() && it.sessionId == sessionId }
    val usage = overview.obj("context").obj("usage")
    val storedRate = usage.decimal("cache_hit_rate")?.takeIf { it in 0.0..1.0 } ?: run {
        val hits = usage.long("cached_prompt_tokens") ?: usage.long("cached_input_tokens")
        val misses = usage.long("cache_miss_tokens")
        if (hits != null && misses != null && (hits > 0 || misses > 0)) hits / (hits.toDouble() + misses) else null
    }
    val cacheHitRate = if (live?.cacheHitRate != null) {
        live.cacheHitRate.doubleOrNull?.takeIf { it in 0.0..1.0 }
    } else storedRate
    val runtime = root.obj("runtime")
    val scoped = runtime.obj("context").takeIf {
        statusMatches && root?.get("resolved_session_id") == JsonPrimitive(sessionId) &&
            (runtime["included_sections"] as? kotlinx.serialization.json.JsonArray)?.contains(JsonPrimitive("summary")) == true
    }
    val hasSnapshot = live?.snapshot != null || scoped != null || overview?.containsKey("context_snapshot") == true
    val primary = live?.snapshot ?: when {
        scoped != null -> scoped.obj("context_snapshot")
        hasSnapshot -> overview.obj("context_snapshot")
        else -> window.obj("tokens")
    }
    val source = primary.text("source")
    val total = primary.long("total_tokens")
    val declaredWindow = primary.long("context_window_tokens")?.takeIf { it > 0 && primary.text("context_window_source") == "model" }
    val capacity = declaredWindow ?: primary.long("input_limit_tokens")?.takeIf { it > 0 && primary.text("input_limit_source") == "max_input_tokens" }
        ?: primary.long("capacity_tokens")?.takeIf { it > 0 }
        ?: overview.obj("context").long("limit")?.takeIf { it > 0 }
    val primaryAvailable = if (hasSnapshot) primary.bool("available") == true else !source.equals("unavailable", ignoreCase = true)
    val available = primaryAvailable && total != null && capacity != null

    return ContextTokenSnapshotUi(
        available = available,
        systemPromptTokens = primary.long("system_prompt_tokens"),
        toolSchemaTokens = primary.long("tool_schema_tokens"),
        conversationTokens = primary.long("conversation_tokens"),
        summaryTokens = primary.long("summary_tokens"),
        otherTokens = primary.long("other_tokens"),
        totalTokens = total,
        capacityTokens = capacity,
        modelWindow = declaredWindow != null,
        inputLimitTokens = primary.long("input_limit_tokens")?.takeIf { it > 0 && available },
        inputLimitSource = primary.text("input_limit_source"),
        capabilityUnknown = primary.bool("capability_unknown") == true,
        compressionThreshold = primary.long("compression_threshold")?.takeIf { available },
        activeCards = primary.long("cards_active") ?: session.long("cards_active") ?: conversation.long("cards_active"),
        historyLastSeq = primary.long("last_seq") ?: session.long("last_seq") ?: conversation.long("last_seq"),
        integrationCount = scoped?.long("integration_count") ?: session.long("integration_count") ?: conversation.long("integration_count"),
        toolCalls = session.long("session_tool_calls") ?: conversation.long("session_tool_calls") ?: conversation.long("total_tool_calls"),
        percent = if (primaryAvailable && total != null && capacity != null) total / capacity.toDouble() * 100.0 else 0.0,
        cacheHitRate = cacheHitRate,
        measurement = primary.text("measurement"),
    )
}

private fun JsonObject?.obj(key: String): JsonObject = this?.get(key) as? JsonObject ?: JsonObject(emptyMap())
private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 }
private fun JsonObject.decimal(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
