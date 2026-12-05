package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.data.stream.AssistantPartKind
import com.kesepain.kemoapp.data.stream.ChatEntry
import com.kesepain.kemoapp.data.stream.ChatMediaUi
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.data.stream.ChatUsageUi
import com.kesepain.kemoapp.data.stream.GuidanceStatus
import com.kesepain.kemoapp.data.stream.ToolCallUi
import com.kesepain.kemoapp.data.stream.ToolStatus
import com.kesepain.kemoapp.data.stream.appendAssistantPart
import com.kesepain.kemoapp.data.stream.confirmAssistantFinal
import com.kesepain.kemoapp.data.stream.recordAssistantTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRenderItemsTest {
    @Test
    fun splitsParagraphHeadingTableAndFenceIntoLazyBlocks() {
        val content = """
            第一段。

            ## 标题

            | A | B |
            | - | - |
            | 1 | 2 |

            ```kotlin
            val value = 1

            println(value)
            ```
        """.trimIndent()

        val blocks = splitStaticMarkdownBlocks(content)

        assertEquals(4, blocks.size)
        assertEquals("第一段。", blocks[0])
        assertEquals("## 标题", blocks[1])
        assertTrue(blocks[2].startsWith("| A | B |"))
        assertTrue(blocks[3].startsWith("```kotlin"))
        assertTrue(blocks[3].contains("\n\n"))
    }

    @Test
    fun completedAssistantReplyBecomesMultipleStableRenderItems() {
        val entry = ChatEntry(
            id = "assistant-1",
            role = ChatRole.ASSISTANT,
            text = "第一段。\n\n第二段。",
        )

        val items = buildChatRenderItems(listOf(entry), streaming = false)

        assertEquals(3, items.size)
        assertTrue(items[0] is ChatRenderItem.AssistantMarkdown)
        assertTrue(items[1] is ChatRenderItem.AssistantMarkdown)
        assertTrue(items[2] is ChatRenderItem.AssistantFooter)
        assertTrue((items[0] as ChatRenderItem.AssistantMarkdown).first)
        assertFalse((items[0] as ChatRenderItem.AssistantMarkdown).last)
        assertTrue((items[2] as ChatRenderItem.AssistantFooter).last)
    }

    @Test
    fun streamingTailStaysLightweightWhileCompletedBlocksAreStatic() {
        val entry = ChatEntry(
            id = "assistant-live",
            role = ChatRole.ASSISTANT,
            text = "完成段落。\n\n仍在生成",
        )

        val items = buildChatRenderItems(listOf(entry), streaming = true)
            .filterIsInstance<ChatRenderItem.AssistantMarkdown>()

        assertEquals(2, items.size)
        assertFalse(items[0].liveTail)
        assertTrue(items[1].liveTail)
    }

    @Test
    fun keepsBlankLinesInsideDisplayMathAsOneLazyBlock() {
        val content = "前文。\n\n$$\na+b\n\nc+d\n$$\n\n后文。"

        val blocks = splitStaticMarkdownBlocks(content)

        assertEquals(3, blocks.size)
        assertEquals("前文。", blocks[0])
        assertEquals("$$\na+b\n\nc+d\n$$", blocks[1])
        assertEquals("后文。", blocks[2])
    }

    @Test
    fun guidanceUsesItsOwnLazyItemWithoutCountingAsUserContent() {
        val entry = ChatEntry(
            id = "guidance-1",
            role = ChatRole.GUIDANCE,
            text = "先检查网络",
            guidanceStatus = GuidanceStatus.ACCEPTED,
        )

        val items = buildChatRenderItems(listOf(entry), streaming = true)

        assertEquals(1, items.size)
        assertTrue(items.single() is ChatRenderItem.Guidance)
    }

    @Test
    fun mediaOnlyAssistantReplyRendersAStableMediaItem() {
        val entry = ChatEntry(
            id = "assistant-media",
            role = ChatRole.ASSISTANT,
            media = listOf(ChatMediaUi("asset-1", "image", "answer.png", "answer.png", mimeType = "image/png", size = 128)),
        )

        val items = buildChatRenderItems(listOf(entry), streaming = false)

        assertEquals(1, items.size)
        assertTrue(items.single() is ChatRenderItem.AssistantMedia)
    }

    @Test
    fun phoneTogglesOnlyTheSelectedTurnAndKeepsFinalMediaAndUsage() {
        val first = completedTurn("turn-1")
        val second = completedTurn("turn-2").copy(media = emptyList())
        val collapsed = buildChatRenderItems(listOf(first, second), streaming = false, phone = true)
        val expanded = buildChatRenderItems(listOf(first, second), streaming = false, phone = true, expandedTurns = setOf(first.id))

        assertEquals(listOf(false, false), collapsed.filterIsInstance<ChatRenderItem.AssistantStart>().map { it.processExpanded })
        assertEquals(listOf(true, false), expanded.filterIsInstance<ChatRenderItem.AssistantStart>().map { it.processExpanded })
        assertEquals(listOf("最终答复。", "最终答复。"), collapsed.markdownTexts())
        assertEquals(listOf("过程正文", "最终答复。", "最终答复。"), expanded.markdownTexts())
        assertEquals(listOf("查找资料", ""), expanded.segments().filterIsInstance<ChatRenderItem.AssistantMeta>().map { it.reasoning })
        assertEquals("执行检查", expanded.segments().filterIsInstance<ChatRenderItem.AssistantMeta>().last().tools.single().name)
        assertEquals("asset", collapsed.filterIsInstance<ChatRenderItem.AssistantMedia>().single().media.assetId)
        assertEquals(59L, collapsed.filterIsInstance<ChatRenderItem.AssistantFooter>().first().entry.usage?.totalTokens)
        assertEquals(first.assistantFinal?.text, collapsed.filterIsInstance<ChatRenderItem.AssistantFooter>().first().entry.assistantFinal?.text)
        assertEquals(expanded.size, expanded.map { it.key }.distinct().size)
        assertEquals(collapsed.size, collapsed.map { it.key }.distinct().size)
    }

    @Test
    fun runningUnconfirmedAndTabletTurnsDoNotFold() {
        val entry = completedTurn("turn")
        val running = buildChatRenderItems(listOf(entry), streaming = true, phone = true, activeRunId = entry.id)
        val unconfirmed = buildChatRenderItems(listOf(entry.copy(assistantFinal = null)), streaming = false, phone = true)
        val tablet = buildChatRenderItems(listOf(entry), streaming = false)

        assertNull(running.filterIsInstance<ChatRenderItem.AssistantStart>().single().processExpanded)
        assertNull(unconfirmed.filterIsInstance<ChatRenderItem.AssistantStart>().single().processExpanded)
        assertEquals(listOf("过程正文", "最终答复。"), running.markdownTexts())
        assertEquals(listOf("过程正文", "最终答复。"), unconfirmed.markdownTexts())
        assertTrue(tablet.none { it is ChatRenderItem.AssistantStart })
        assertEquals(1, tablet.filterIsInstance<ChatRenderItem.AssistantMeta>().size)
    }

    @Test
    fun removedProcessAnchorReturnsToItsOwnTurnNotTheStartOfTheChat() {
        val first = ChatEntry("user", ChatRole.USER, text = "前面的消息")
        val entry = completedTurn("turn")
        val expanded = buildChatRenderItems(listOf(first, entry), streaming = false, phone = true, expandedTurns = setOf(entry.id))
        val collapsed = buildChatRenderItems(listOf(first, entry), streaming = false, phone = true)
        val readingProcess = expanded.filterIsInstance<ChatRenderItem.AssistantMeta>().single()
        val readingFooter = expanded.filterIsInstance<ChatRenderItem.AssistantFooter>().single()

        assertEquals(1, foldedReadingAnchor(expanded, collapsed, readingProcess.key))
        assertNull(foldedReadingAnchor(expanded, collapsed, readingFooter.key))
    }

    private fun completedTurn(id: String): ChatEntry = ChatEntry(
        id, ChatRole.ASSISTANT,
        media = listOf(ChatMediaUi("asset", "image", "answer.png", "answer.png")),
        usage = ChatUsageUi(totalTokens = 59),
    ).appendAssistantPart(AssistantPartKind.REASONING, "查找资料")
        .appendAssistantPart(AssistantPartKind.TEXT, "过程正文", "interim")
        .recordAssistantTool(ToolCallUi("tool", "执行检查", "{}", ToolStatus.SUCCESS))
        .appendAssistantPart(AssistantPartKind.TEXT, "最终答复。", "final")
        .confirmAssistantFinal("最终答复。", setOf("final"))

    private fun List<ChatRenderItem>.segments(): List<ChatRenderItem> =
        map { if (it is ChatRenderItem.AssistantStart) it.segment else it }

    private fun List<ChatRenderItem>.markdownTexts(): List<String> =
        segments().filterIsInstance<ChatRenderItem.AssistantMarkdown>().map { it.block }
}
