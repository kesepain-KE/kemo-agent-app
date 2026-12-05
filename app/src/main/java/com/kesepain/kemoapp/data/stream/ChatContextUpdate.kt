package com.kesepain.kemoapp.data.stream

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class ChatContextUpdate(
    val sessionId: String,
    val snapshot: JsonObject? = null,
    val cacheHitRate: JsonPrimitive? = null,
)

internal fun ChatContextUpdate?.withRunEvents(sessionId: String, events: List<StreamEvent>): ChatContextUpdate? {
    if (sessionId.isBlank()) return null
    var current = this?.takeIf { it.sessionId == sessionId }
    for (event in events) when (event) {
        is StreamEvent.ContextWindow -> current = (current ?: ChatContextUpdate(sessionId)).copy(snapshot = event.snapshot)
        is StreamEvent.Usage -> if (event.sessionCacheHitRate != null) {
            current = (current ?: ChatContextUpdate(sessionId)).copy(cacheHitRate = event.sessionCacheHitRate)
        }
        else -> Unit
    }
    return current
}
