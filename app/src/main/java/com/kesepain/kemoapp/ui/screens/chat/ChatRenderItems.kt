package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatMediaUi
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.AssistantPartKind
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

    data class AssistantMeta(
        val entry: ChatEntry,
        override val first: Boolean,
        override val last: Boolean,
        val dividerAfter: Boolean,
        val reasoning: String = entry.reasoning,
        val tools: List<ToolCallUi> = entry.tools,
        val partIndex: Int = -1,
    ) : Assistant {
        override val entryId = entry.id
        override val key = if (partIndex < 0) "assistant:$entryId:meta" else "assistant:$entryId:part:$partIndex:meta"
        override val contentType = "assistant-meta"
    }

    data class AssistantMarkdown(
        override val entryId: String,
        val fullText: String,
        val block: String,
        val blockIndex: Int,
        val liveTail: Boolean,
        override val first: Boolean,
        override val last: Boolean,
        val partKey: String? = null,
    ) : Assistant {
        override val key = if (partKey == null) "assistant:$entryId:block:$blockIndex:${if (liveTail) "live" else "done"}"
        else "assistant:$entryId:part:$partKey:block:$blockIndex"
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
): List<ChatRenderItem> = buildList {
    val liveId = if (phone && streaming) {
        activeRunId.ifBlank { entries.lastOrNull { it.role == ChatRole.ASSISTANT }?.id.orEmpty() }
    } else ""
    entries.forEachIndexed { entryIndex, entry ->
        when (entry.role) {
            ChatRole.USER -> {
                add(ChatRenderItem.User(entry))
                return@forEachIndexed
            }
            ChatRole.GUIDANCE -> {
                add(ChatRenderItem.Guidance(entry))
                return@forEachIndexed
            }
            ChatRole.ASSISTANT -> Unit
        }

        if (phone) {
            addAll(buildPhoneAssistantItems(entry, entry.id == liveId, entry.id in expandedTurns))
            return@forEachIndexed
        }
        val isLiveEntry = streaming && entryIndex == entries.lastIndex
        val draftSegments = mutableListOf<(Boolean, Boolean) -> ChatRenderItem>()
        val hasMeta = entry.reasoning.isNotBlank() || entry.tools.isNotEmpty()
        val markdownBlocks = if (entry.text.isBlank()) {
            emptyList()
        } else if (isLiveEntry) {
            val split = splitStreamingMarkdown(entry.text)
            buildList {
                split.completedBlocks.forEachIndexed { index, block -> add(Triple(block, index, false)) }
                if (split.liveTail.isNotBlank()) add(Triple(split.liveTail, split.completedBlocks.size, true))
            }
        } else {
            splitStaticMarkdownBlocks(entry.text).mapIndexed { index, block -> Triple(block, index, false) }
        }

        if (hasMeta) {
            draftSegments += { first, last ->
                ChatRenderItem.AssistantMeta(
                    entry = entry,
                    first = first,
                    last = last,
                    dividerAfter = markdownBlocks.isNotEmpty(),
                )
            }
        }
        markdownBlocks.forEach { (block, index, liveTail) ->
            draftSegments += { first, last ->
                ChatRenderItem.AssistantMarkdown(
                    entryId = entry.id,
                    fullText = entry.text,
                    block = block,
                    blockIndex = index,
                    liveTail = liveTail,
                    first = first,
                    last = last,
                )
            }
        }
        entry.media.forEach { media ->
            draftSegments += { first, last -> ChatRenderItem.AssistantMedia(entry.id, media, first, last) }
        }
        if (isLiveEntry && !hasMeta && markdownBlocks.isEmpty() && entry.media.isEmpty()) {
            draftSegments += { first, last -> ChatRenderItem.AssistantPlaceholder(entry.id, first, last) }
        }
        if (!isLiveEntry && entry.text.isNotBlank()) {
            draftSegments += { first, last -> ChatRenderItem.AssistantFooter(entry, first, last) }
        }
        if (draftSegments.isEmpty()) {
            draftSegments += { first, last -> ChatRenderItem.AssistantPlaceholder(entry.id, first, last) }
        }

        draftSegments.forEachIndexed { index, factory ->
            add(factory(index == 0, index == draftSegments.lastIndex))
        }
    }
}

private fun buildPhoneAssistantItems(entry: ChatEntry, live: Boolean, expanded: Boolean): List<ChatRenderItem> {
    val parts = entry.orderedAssistantParts()
    val final = entry.assistantFinal.takeUnless { live }
    val canFold = final != null && parts.withIndex().any { (index, part) ->
        index !in final.parts && (part.kind == AssistantPartKind.TOOL || part.content(entry).isNotBlank())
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
        val tools = entry.tools.associateBy { it.callId }
        parts.forEachIndexed { index, part ->
            if (final != null && index in final.parts) return@forEachIndexed
            when (part.kind) {
                AssistantPartKind.TEXT -> addText(part.content(entry), index.toString(), live && index == parts.lastIndex)
                AssistantPartKind.REASONING, AssistantPartKind.TOOL -> {
                    val reasoning = if (part.kind == AssistantPartKind.REASONING) part.content(entry) else ""
                    val tool = if (part.kind == AssistantPartKind.TOOL) tools[part.itemId] else null
                    if (reasoning.isNotBlank() || tool != null) {
                        segments += { first, last ->
                            ChatRenderItem.AssistantMeta(entry, first, last, false, reasoning, listOfNotNull(tool), index)
                        }
                    }
                }
            }
        }
    }
    final?.let { addText(it.text, it.parts.singleOrNull()?.toString() ?: "final", false) }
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
        if (index == 0) ChatRenderItem.AssistantStart(segment, expanded.takeIf { canFold }) else segment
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
