package com.kesepain.kemoapp.data.stream

import kotlinx.serialization.Serializable

@Serializable
enum class AssistantPartKind { TEXT, REASONING, TOOL, RETRY, GUIDANCE }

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
        if (kind != AssistantPartKind.TEXT && kind != AssistantPartKind.REASONING) return ""
        val source = if (kind == AssistantPartKind.REASONING) entry.reasoning else entry.text
        return if (start in 0..end && end <= source.length) source.substring(start, end) else ""
    }
}

internal fun ChatEntry.recordAssistantGuidance(id: String): ChatEntry =
    copy(assistantParts = orderedAssistantParts() + AssistantPart(AssistantPartKind.GUIDANCE, itemId = id))

@Serializable
data class AssistantFinal(val text: String, val parts: Set<Int> = emptySet())

internal fun ChatEntry.orderedAssistantParts(): List<AssistantPart> = assistantParts.ifEmpty {
    buildList {
        if (reasoning.isNotBlank()) add(AssistantPart(AssistantPartKind.REASONING, end = reasoning.length))
        tools.forEach { add(AssistantPart(AssistantPartKind.TOOL, itemId = it.key)) }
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

internal fun ChatEntry.recordAssistantTool(tool: ToolCallUi, resultAt: Long? = null): ChatEntry {
    val index = tools.indexOfLast {
        if (it.executionId.isNotBlank() && tool.executionId.isNotBlank()) it.executionId == tool.executionId
        else it.callId == tool.callId
    }
    if (index >= 0) {
        val old = tools[index]
        val updated = tool.copy(
            name = tool.name.ifBlank { old.name },
            arguments = tool.arguments.ifBlank { old.arguments },
            startedAtMs = old.startedAtMs.takeIf { it > 0 } ?: tool.startedAtMs,
            elapsedMs = tool.elapsedMs.takeIf { it > 0 } ?: old.startedAtMs.takeIf { it > 0 }
                ?.let { start -> resultAt?.minus(start)?.coerceAtLeast(0) } ?: old.elapsedMs,
            executionId = tool.executionId.ifBlank { old.executionId },
        )
        val parts = if (old.key == updated.key) assistantParts else orderedAssistantParts().map {
            if (it.kind == AssistantPartKind.TOOL && it.itemId == old.key) it.copy(itemId = updated.key) else it
        }
        return copy(tools = tools.toMutableList().apply { this[index] = updated }, assistantParts = parts)
    }
    val parts = orderedAssistantParts().toMutableList()
    val attemptStart = parts.indexOfLast { it.kind == AssistantPartKind.RETRY } + 1
    val firstText = if (resultAt != null) (attemptStart until parts.size).firstOrNull { i ->
        parts[i].kind == AssistantPartKind.TEXT && parts[i].content(this).isNotBlank()
    } else null
    parts.add(firstText ?: parts.size, AssistantPart(AssistantPartKind.TOOL, itemId = tool.key))
    return copy(tools = tools + tool, assistantParts = parts)
}

internal fun ChatEntry.sealAssistantAttempt(): ChatEntry {
    val parts = orderedAssistantParts()
    if (parts.isEmpty() || parts.last().kind == AssistantPartKind.RETRY) return this
    return copy(assistantParts = parts + AssistantPart(AssistantPartKind.RETRY))
}

internal fun ChatEntry.confirmAssistantFinal(value: String, itemIds: Set<String>): ChatEntry {
    if (value.isBlank() || itemIds.isEmpty()) return this
    val parts = orderedAssistantParts()
    val attempt = parts.indexOfLast { it.kind == AssistantPartKind.RETRY }
    val textParts = parts.withIndex().filter { it.index > attempt && it.value.kind == AssistantPartKind.TEXT }
    if (textParts.isEmpty()) {
        val entry = appendAssistantPart(AssistantPartKind.TEXT, value)
        return entry.copy(assistantFinal = AssistantFinal(value, setOf(entry.assistantParts.lastIndex)))
    }
    val candidates = textParts.filter { it.value.itemId in itemIds }
    // A reused item ID needs a response match. A unique final tail can be
    // replaced by the committed text even when the streamed preview differs.
    val groups = candidates.groupBy { it.value.requestId to it.value.responseId }.values
    val match = groups.singleOrNull { group ->
        group.groupBy { it.value.itemId }.values.joinToString("\n") { chunks ->
            chunks.joinToString("") { it.value.content(this) }
        }.trim() == value.trim()
    } ?: groups.singleOrNull()?.takeIf { it.last().index == textParts.last().index }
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
    is StreamEvent.ToolEnd -> recordAssistantTool(event.call, resultAt = now)
    StreamEvent.RetryBoundary -> sealAssistantAttempt()
    is StreamEvent.ContextWindow -> this
    is StreamEvent.Media -> copy(media = (media + event.value).distinctBy { it.assetId to it.path })
    is StreamEvent.Usage -> event.value?.let { copy(usage = it) } ?: this
    is StreamEvent.Error -> copy(assistantFinal = null)
    is StreamEvent.Done -> copy(
        integrationId = event.integrationId.ifBlank { integrationId },
        usage = event.value ?: usage,
        tools = tools.map { tool ->
            if (tool.status != ToolStatus.RUNNING) tool else when {
                tool.callId in event.liveTools -> tool.copy(status = ToolStatus.STILL_RUNNING)
                event.status == "cancelled" -> tool.copy(status = ToolStatus.CANCELLED)
                event.status == "limited" -> tool.copy(status = ToolStatus.FAILED)
                else -> tool
            }
        },
    ).let { entry ->
        when (event.status) {
            "completed" -> entry.confirmAssistantFinal(event.finalText, event.finalItemIds)
            "" -> entry
            else -> entry.copy(assistantFinal = null)
        }
    }
}

internal fun ToolCallUi.sealUnconfirmed(finishedAt: Long): ToolCallUi = if (status == ToolStatus.RUNNING) {
    copy(
        status = ToolStatus.STILL_RUNNING,
        elapsedMs = elapsedMs.takeIf { it > 0 } ?: startedAtMs.takeIf { it > 0 }
            ?.let { (finishedAt - it).coerceAtLeast(0) } ?: 0,
    )
} else this
