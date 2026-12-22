package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatMediaUi
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.AssistantPart
import com.kesepain.kemoapp.data.stream.AssistantPartKind
import com.kesepain.kemoapp.data.stream.GuidanceStatus
import com.kesepain.kemoapp.data.stream.ToolCallUi
import com.kesepain.kemoapp.data.stream.orderedAssistantParts
import com.kesepain.kemoapp.ui.components.splitStreamingMarkdown
import com.kesepain.kemoapp.ui.components.scanDisplayMathLine

internal sealed interface ChatRenderItem {
    val key: String
    val contentType: String

    sealed interface Assistant : ChatRenderItem {
        val entryId: String
        val first: Boolean
        val last: Boolean
    }

    data class TurnHeader(val entry: ChatEntry, val expanded: Boolean) : ChatRenderItem {
        override val key = "turn:${entry.id}"
        override val contentType = "turn"
    }

    data class MoreSteps(val entry: ChatEntry) : ChatRenderItem {
        override val key = "steps:${entry.id}"
        override val contentType = "steps"
    }

    data class AssistantStart(val segment: Assistant, val processExpanded: Boolean?) : ChatRenderItem {
        override val key = "assistant:${segment.entryId}:start"
        override val contentType = "assistant-start"
    }

    data class User(val entry: ChatEntry) : ChatRenderItem {
        override val key = "user:${entry.id}"
        override val contentType = "user"
    }

    data class Guidance(val entry: ChatEntry) : ChatRenderItem {
        override val key = "guidance:${entry.id}"
        override val contentType = "guidance"
    }

    data class AssistantGuidance(
        override val entryId: String,
        val entry: ChatEntry,
        override val first: Boolean,
        override val last: Boolean,
    ) : Assistant {
        override val key = "assistant:$entryId:guidance:${entry.id}"
        override val contentType = "guidance"
    }

    data class AssistantMeta(
        val entry: ChatEntry,
        override val first: Boolean,
        override val last: Boolean,
        val reasoning: String,
        val tools: List<ToolCallUi>,
        val partKey: String,
        val reasoningLive: Boolean = false,
    ) : Assistant {
        override val entryId = entry.id
        override val key = "assistant:$entryId:part:$partKey:meta"
        override val contentType = "assistant-meta"
    }

    data class AssistantRetry(
        override val entryId: String,
        val attempt: Int,
        override val first: Boolean,
        override val last: Boolean,
    ) : Assistant {
        override val key = "assistant:$entryId:retry:$attempt"
        override val contentType = "assistant-retry"
    }

    data class AssistantMarkdown(
        override val entryId: String,
        val fullText: String,
        val block: String,
        val blockIndex: Int,
        val liveTail: Boolean,
        override val first: Boolean,
        override val last: Boolean,
        val partKey: String,
    ) : Assistant {
        override val key = "assistant:$entryId:part:$partKey:block:$blockIndex"
        override val contentType = if (liveTail) "assistant-live-text" else "assistant-markdown"
    }

    data class AssistantPlaceholder(
        override val entryId: String,
        override val first: Boolean,
        override val last: Boolean,
    ) : Assistant {
        override val key = "assistant:$entryId:placeholder"
        override val contentType = "assistant-placeholder"
    }

    data class AssistantMedia(
        override val entryId: String,
        val media: ChatMediaUi,
        override val first: Boolean,
        override val last: Boolean,
    ) : Assistant {
        override val key = "assistant:$entryId:media:${media.assetId}:${media.path}"
        override val contentType = "assistant-media"
    }

    data class AssistantFooter(
        val entry: ChatEntry,
        override val first: Boolean,
        override val last: Boolean,
    ) : Assistant {
        override val entryId = entry.id
        override val key = "assistant:${entry.id}:footer"
        override val contentType = "assistant-footer"
    }
}

internal fun buildChatRenderItems(
    entries: List<ChatEntry>,
    streaming: Boolean,
    phone: Boolean = false,
    activeRunId: String = "",
    expandedTurns: Set<String> = emptySet(),
    processes: Map<String, ProcessPage> = emptyMap(),
): List<ChatRenderItem> = buildList {
    val liveId = if (streaming) {
        activeRunId.ifBlank { entries.lastOrNull { it.role == ChatRole.ASSISTANT }?.id.orEmpty() }
    } else ""
    val guidance = entries.filter {
        it.processOwnerId.isNotEmpty() && it.guidanceStatus != GuidanceStatus.QUEUED
    }.associateBy { it.id }
    val embedded = if (guidance.isEmpty()) emptySet() else entries.asSequence()
        .filter { it.role == ChatRole.ASSISTANT && it.id != liveId }
        .flatMap { assistant ->
            assistant.assistantParts.asSequence().filter { it.kind == AssistantPartKind.GUIDANCE &&
                guidance[it.itemId]?.processOwnerId == assistant.id }.map { it.itemId }
        }.toSet()
    for (entry in entries) when (entry.role) {
        ChatRole.USER -> add(ChatRenderItem.User(entry))
        ChatRole.GUIDANCE -> if (entry.id !in embedded) add(ChatRenderItem.Guidance(entry))
        ChatRole.ASSISTANT -> {
            val expanded = entry.id in expandedTurns
            if (entry.hasProcess && phone) {
                add(ChatRenderItem.TurnHeader(entry, expanded))
                if (expanded) {
                    val page = processes[entry.id]
                    if (page != null) addAll(page.items)
                    if (page?.more != false) add(ChatRenderItem.MoreSteps(entry))
                }
                addAll(buildOrderedAssistantItems(entry, false, true, guidance, false))
            } else addAll(buildOrderedAssistantItems(entry, entry.id == liveId, expanded, guidance, phone))
        }
    }
}

private fun buildOrderedAssistantItems(
    entry: ChatEntry,
    live: Boolean,
    expanded: Boolean,
    guidance: Map<String, ChatEntry>,
    showAvatar: Boolean,
): List<ChatRenderItem> {
    val parts = entry.orderedAssistantParts()
    val final = entry.assistantFinal.takeUnless { live }
    val canFold = showAvatar && final != null && parts.withIndex().any { (index, part) ->
        index !in final.parts && when (part.kind) {
            AssistantPartKind.TOOL -> true
            AssistantPartKind.GUIDANCE -> guidance[part.itemId]?.processOwnerId == entry.id
            AssistantPartKind.RETRY -> false
            else -> part.content(entry).isNotBlank()
        }
    }
    val segments = mutableListOf<(Boolean, Boolean) -> ChatRenderItem.Assistant>()
    fun addText(value: String, partKey: String, liveTail: Boolean) {
        fun addBlock(block: String, index: Int, tail: Boolean) {
            segments += { first, last ->
                ChatRenderItem.AssistantMarkdown(entry.id, value, block, index, tail, first, last, partKey)
            }
        }
        if (liveTail) {
            val split = splitStreamingMarkdown(value)
            split.completedBlocks.forEachIndexed { index, block -> addBlock(block, index, false) }
            if (split.liveTail.isNotBlank()) addBlock(split.liveTail, split.completedBlocks.size, true)
        } else {
            splitStaticMarkdownBlocks(value).forEachIndexed { index, block -> addBlock(block, index, false) }
        }
    }

    if (!canFold || expanded) {
        val tools = entry.tools.associateBy { it.key }
        val chunks = assistantDisplayChunks(entry, parts, final?.parts.orEmpty())
        val lastReceived = parts.indexOfLast { it.kind != AssistantPartKind.GUIDANCE }
        var attempt = 0
        chunks.forEach { chunk ->
            val part = chunk.part
            val active = live && chunk.receivedAt == lastReceived
            when (part.kind) {
                AssistantPartKind.TEXT -> addText(chunk.text.toString(), "text-${part.start}", active)
                AssistantPartKind.REASONING -> {
                    segments += { first, lastItem ->
                        ChatRenderItem.AssistantMeta(entry, first, lastItem, chunk.text.toString(),
                            emptyList(), "reasoning-${part.start}", reasoningLive = active)
                    }
                }
                AssistantPartKind.TOOL -> tools[part.itemId]?.let { tool ->
                    segments += { first, lastItem ->
                        ChatRenderItem.AssistantMeta(entry, first, lastItem, "", listOf(tool), "tool-${tool.key}")
                    }
                }
                AssistantPartKind.RETRY -> {
                    val number = ++attempt
                    segments += { first, lastItem -> ChatRenderItem.AssistantRetry(entry.id, number, first, lastItem) }
                }
                AssistantPartKind.GUIDANCE -> if (!live) {
                    guidance[part.itemId]?.takeIf { it.processOwnerId == entry.id }?.let { value ->
                        segments += { first, lastItem -> ChatRenderItem.AssistantGuidance(entry.id, value, first, lastItem) }
                    }
                }
            }
        }
    }
    final?.let {
        val start = it.parts.minOrNull()?.let(parts::getOrNull)?.start
        addText(it.text, if (start != null) "text-$start" else "final", false)
    }
    entry.media.forEach { media ->
        segments += { first, last -> ChatRenderItem.AssistantMedia(entry.id, media, first, last) }
    }
    if (!live && (final != null || entry.text.isNotBlank() || entry.usage != null)) {
        segments += { first, last -> ChatRenderItem.AssistantFooter(entry, first, last) }
    }
    if (segments.isEmpty() && live) {
        segments += { first, last -> ChatRenderItem.AssistantPlaceholder(entry.id, first, last) }
    }
    return segments.mapIndexed { index, factory ->
        val segment = factory(index == 0, index == segments.lastIndex)
        if (showAvatar && index == 0) ChatRenderItem.AssistantStart(segment, expanded.takeIf { canFold }) else segment
    }
}

private class AssistantDisplayChunk(val part: AssistantPart, value: String, var receivedAt: Int) {
    val text = StringBuilder(value)

    fun append(value: String, index: Int) {
        text.append(value)
        receivedAt = index
    }
}

private fun assistantDisplayChunks(
    entry: ChatEntry,
    parts: List<AssistantPart>,
    finalParts: Set<Int>,
): List<AssistantDisplayChunk> {
    val items = mutableListOf<AssistantDisplayChunk>()
    val reasoning = mutableMapOf<Triple<String, String, String>, AssistantDisplayChunk>()
    val text = mutableMapOf<Triple<String, String, String>, AssistantDisplayChunk>()
    var anonymousReasoning: AssistantDisplayChunk? = null
    for ((index, part) in parts.withIndex()) {
        if (index in finalParts) continue
        val value = part.content(entry)
        val identity = if (part.responseId.isNotEmpty() && part.itemId.isNotEmpty()) {
            Triple(part.requestId, part.responseId, part.itemId)
        } else null
        when (part.kind) {
            AssistantPartKind.TEXT -> {
                if (value.isNotBlank()) anonymousReasoning = null
                val owner = text[identity]
                if (owner != null) owner.append(value, index)
                else {
                    val item = AssistantDisplayChunk(part, value, index)
                    items += item
                    if (identity != null) text[identity] = item
                }
            }
            AssistantPartKind.REASONING -> {
                val owner = if (identity == null) anonymousReasoning else reasoning[identity]
                if (owner != null) owner.append(value, index)
                else {
                    val item = AssistantDisplayChunk(part, value, index)
                    items += item
                    if (identity == null) anonymousReasoning = item
                    else {
                        anonymousReasoning = null
                        reasoning[identity] = item
                    }
                }
            }
            AssistantPartKind.TOOL -> {
                text.clear()
                items += AssistantDisplayChunk(part, "", index)
            }
            AssistantPartKind.GUIDANCE -> items += AssistantDisplayChunk(part, "", index)
            AssistantPartKind.RETRY -> {
                text.clear()
                reasoning.clear()
                anonymousReasoning = null
                items += AssistantDisplayChunk(part, "", index)
            }
        }
    }
    // Provider identity controls where a delta lands; only visible prose (or a retry) splits the display card.
    var group: AssistantDisplayChunk? = null
    return buildList {
        for (item in items) when (item.part.kind) {
            AssistantPartKind.TEXT -> if (item.text.isNotBlank()) {
                group = null
                add(item)
            }
            AssistantPartKind.REASONING -> if (item.text.isNotBlank()) {
                val previous = group
                if (previous == null) {
                    group = item
                    add(item)
                } else {
                    previous.text.append("\n\n").append(item.text)
                    previous.receivedAt = maxOf(previous.receivedAt, item.receivedAt)
                }
            }
            AssistantPartKind.TOOL -> add(item)
            AssistantPartKind.GUIDANCE -> add(item)
            AssistantPartKind.RETRY -> {
                group = null
                add(item)
            }
        }
    }
}

internal fun foldedReadingAnchor(
    previous: List<ChatRenderItem>,
    current: List<ChatRenderItem>,
    firstKey: Any?,
): Int? {
    val before = previous.firstOrNull { it.key == firstKey } ?: return null
    val stillVisible = current.indexOfFirst { it.key == firstKey }
    if (stillVisible >= 0) {
        val after = current[stillVisible]
        return stillVisible.takeIf {
            before is ChatRenderItem.AssistantStart && after is ChatRenderItem.AssistantStart &&
                before.processExpanded != after.processExpanded && before.segment.key != after.segment.key
        }
    }
    val removed = before as? ChatRenderItem.Assistant ?: return null
    return current.indexOfFirst {
        it is ChatRenderItem.AssistantStart && it.segment.entryId == removed.entryId
    }.takeIf { it >= 0 }
}

internal fun splitStaticMarkdownBlocks(value: String): List<String> {
    if (value.isBlank()) return emptyList()
    val blocks = mutableListOf<String>()
    val current = StringBuilder()
    var insideFence = false
    var fenceMarker = ""
    var mathDelimiter = ""

    fun flush() {
        current.toString().trim().takeIf(String::isNotEmpty)?.let(blocks::add)
        current.clear()
    }

    value.lineSequence().forEach { line ->
        val trimmed = line.trimStart()
        val fence = when {
            trimmed.startsWith("```") -> "```"
            trimmed.startsWith("~~~") -> "~~~"
            else -> ""
        }
        val standalone = !insideFence && mathDelimiter.isEmpty() && (
            trimmed.matches(Regex("#{1,6}\\s+.*")) ||
                trimmed.matches(Regex("([-*_])(?:\\s*\\1){2,}\\s*"))
            )

        if (standalone && current.isNotBlank()) flush()
        if (!insideFence && mathDelimiter.isEmpty() && line.isBlank()) {
            flush()
            return@forEach
        }

        if (current.isNotEmpty()) current.append('\n')
        current.append(line)

        if (mathDelimiter.isEmpty() && fence.isNotEmpty()) {
            if (!insideFence) {
                insideFence = true
                fenceMarker = fence
            } else if (fence == fenceMarker) {
                insideFence = false
                fenceMarker = ""
                flush()
            }
        } else if (!insideFence) {
            if (standalone) {
                flush()
            } else {
                val math = scanDisplayMathLine(line, mathDelimiter)
                mathDelimiter = math.delimiter
                if (math.closed && mathDelimiter.isEmpty()) flush()
            }
        }
    }
    flush()
    return blocks
}
