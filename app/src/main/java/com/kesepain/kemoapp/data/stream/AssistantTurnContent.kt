package com.kesepain.kemoapp.data.stream

import kotlinx.serialization.Serializable

@Serializable
enum class AssistantPartKind { TEXT, REASONING, TOOL }

// Text spans point into ChatEntry.text/reasoning so the persisted snapshot does not carry a second transcript.
@Serializable
data class AssistantPart(
    val kind: AssistantPartKind,
    val start: Int = 0,
    val end: Int = 0,
    val itemId: String = "",
    val responseId: String = "",
    val requestId: String = "",
) {
    internal fun content(entry: ChatEntry): String {
        val source = if (kind == AssistantPartKind.REASONING) entry.reasoning else entry.text
        return if (start in 0..end && end <= source.length) source.substring(start, end) else ""
    }
}

@Serializable
data class AssistantFinal(val text: String, val parts: Set<Int> = emptySet())

internal fun ChatEntry.orderedAssistantParts(): List<AssistantPart> = assistantParts.ifEmpty {
    buildList {
        if (reasoning.isNotBlank()) add(AssistantPart(AssistantPartKind.REASONING, end = reasoning.length))
        tools.forEach { add(AssistantPart(AssistantPartKind.TOOL, itemId = it.callId)) }
        if (text.isNotBlank()) add(AssistantPart(AssistantPartKind.TEXT, end = text.length))
    }
}

internal fun ChatEntry.appendAssistantPart(
    kind: AssistantPartKind,
    value: String,
    itemId: String = "",
    responseId: String = "",
    requestId: String = "",
): ChatEntry {
    if (value.isEmpty()) return this
    val reasoningPart = kind == AssistantPartKind.REASONING
    val previous = if (reasoningPart) reasoning else text
    val part = AssistantPart(kind, previous.length, previous.length + value.length, itemId, responseId, requestId)
    val parts = orderedAssistantParts().toMutableList()
    val last = parts.lastOrNull()
    if (last != null && last.kind == kind && last.end == part.start &&
        last.itemId == itemId && last.responseId == responseId && last.requestId == requestId
    ) {
        parts[parts.lastIndex] = last.copy(end = part.end)
    } else {
        parts += part
    }
    return if (reasoningPart) copy(reasoning = previous + value, assistantParts = parts)
    else copy(text = previous + value, assistantParts = parts)
}

internal fun ChatEntry.recordAssistantTool(tool: ToolCallUi): ChatEntry {
    val index = tools.indexOfFirst { it.callId == tool.callId }
    return if (index >= 0) {
        copy(tools = tools.toMutableList().apply { this[index] = tool })
    } else {
        copy(
            tools = tools + tool,
            assistantParts = orderedAssistantParts() + AssistantPart(AssistantPartKind.TOOL, itemId = tool.callId),
        )
    }
}

internal fun ChatEntry.confirmAssistantFinal(value: String, itemIds: Set<String>): ChatEntry {
    if (value.isBlank() || itemIds.isEmpty()) return this
    val parts = orderedAssistantParts()
    val textParts = parts.withIndex().filter { it.value.kind == AssistantPartKind.TEXT }
    if (textParts.isEmpty()) {
        val entry = appendAssistantPart(AssistantPartKind.TEXT, value)
        return entry.copy(assistantFinal = AssistantFinal(value, setOf(entry.assistantParts.lastIndex)))
    }
    val candidates = textParts.filter { it.value.itemId in itemIds }
    // Providers can reuse an item ID across responses. Only remove a streamed
    // copy from the process when it agrees with the committed reply.
    val match = candidates.groupBy { it.value.requestId to it.value.responseId }.values.singleOrNull { group ->
        group.groupBy { it.value.itemId }.values.joinToString("\n") { chunks ->
            chunks.joinToString("") { it.value.content(this) }
        }.trim() == value.trim()
    }
    val finalParts = match?.map { it.index }?.toSet() ?: if (candidates.isEmpty()) {
        textParts.lastOrNull()?.takeIf { it.value.itemId.isBlank() && it.value.content(this).trim() == value.trim() }
            ?.let { setOf(it.index) }.orEmpty()
    } else {
        emptySet()
    }
    return copy(assistantParts = parts, assistantFinal = AssistantFinal(value, finalParts))
}

internal fun ChatEntry.applyAssistantEvent(event: StreamEvent, now: Long): ChatEntry = when (event) {
    is StreamEvent.Reasoning -> appendAssistantPart(
        AssistantPartKind.REASONING, event.text, event.itemId, event.responseId, event.requestId,
    )
    is StreamEvent.Text -> appendAssistantPart(
        AssistantPartKind.TEXT, event.text, event.itemId, event.responseId, event.requestId,
    )
    is StreamEvent.ToolStart -> recordAssistantTool(event.call.copy(startedAtMs = now))
    is StreamEvent.ToolEnd -> copy(tools = tools.map { tool ->
        if (tool.callId != event.callId) tool else tool.copy(
            status = event.status,
            resultPreview = event.resultPreview,
            elapsedMs = event.elapsedMs.takeIf { it > 0 } ?: (now - tool.startedAtMs).coerceAtLeast(0),
        )
    })
    is StreamEvent.Media -> copy(media = (media + event.value).distinctBy { it.assetId to it.path })
    is StreamEvent.Usage -> copy(usage = event.value)
    is StreamEvent.Error -> copy(assistantFinal = null)
    is StreamEvent.Done -> copy(usage = event.value ?: usage).let { entry ->
        when (event.status) {
            "completed" -> entry.confirmAssistantFinal(event.finalText, event.finalItemIds)
            "" -> entry
            else -> entry.copy(assistantFinal = null)
        }
    }
}
