package com.kesepain.kemoapp.ui.navigation

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.kesepain.kemoapp.ui.screens.chat.ChatCommand
import com.kesepain.kemoapp.ui.screens.chat.ModelPopoverPosition
import com.kesepain.kemoapp.ui.screens.config.UserConfigDraft
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeIndex
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletWorkspaceTest {
    @Test
    fun workbenchDocksOnlyInAnExpandedLandscapeWindow() {
        assertTrue(usesDockedWorkbench(1292.dp, 914.dp))
        assertFalse(usesDockedWorkbench(914.dp, 1292.dp))
        assertFalse(usesDockedWorkbench(839.dp, 500.dp))
    }

    @Test
    fun modelPopoverAlignsWithComposerAndPrefersOpeningAboveIt() {
        val window = IntSize(1200, 900)
        val popup = IntSize(285, 400)
        assertEquals(
            IntOffset(0, 80),
            ModelPopoverPosition.calculatePosition(IntRect(100, 32, 260, 80), window, LayoutDirection.Ltr, popup),
        )
        assertEquals(
            IntOffset(475, 20),
            ModelPopoverPosition.calculatePosition(IntRect(600, 420, 760, 468), window, LayoutDirection.Ltr, popup),
        )
    }

    @Test
    fun tabletShowsItsThreeCommandsFirstForEitherSlashWithoutChangingPhoneCommands() {
        val shortcuts = listOf(ChatCommand.Compress, ChatCommand.Undo, ChatCommand.Workbench)
        for (prefix in listOf("/", "\\")) {
            assertEquals(shortcuts, ChatCommand.matches(prefix, tablet = true).take(3))
            assertEquals(ChatCommand.Undo, ChatCommand.exact("${prefix}undo", tablet = true))
            assertEquals(ChatCommand.Workbench, ChatCommand.exact("${prefix}WORKBENCH", tablet = true))
        }
        assertNull(ChatCommand.exact("/undo"))
        assertTrue(ChatCommand.matches("\\").isEmpty())
        assertTrue(ChatCommand.matches("\\folder\\archive", tablet = true).isEmpty())
    }

    @Test
    fun knowledgeSearchSpansFoldersAndCitesTheFrameworkPathWithoutReplacingTheDraft() {
        val index = KnowledgeIndex.parse(Json.parseToJsonElement("""
            {"roots":[{"scope":"user","relative_path":"users/qa/knowledge"},
                      {"scope":"shared","relative_path":"knowledge/shared"}],
             "directories":[{"scope":"user","relative_path":"Reports"}],
             "documents":[{"scope":"user","relative_path":"Reports/Weekly plan.md","title":"一周计划"},
                          {"scope":"shared","relative_path":"plan.md","title":"共享资料"},
                          {"scope":"global","relative_path":"hidden.md","title":"未公开"}]}
        """.trimIndent()))
        assertEquals(2, index.documents("PLAN").size)
        assertTrue(index.documents("未公开").isEmpty())
        val file = index.file(index.documents("一周计划").single())
        val draft = "总结这一周的进度"
        val updated = appendKnowledgeCitation(draft, file.workspacePath)
        assertEquals("总结这一周的进度\n@知识:\"users/qa/knowledge/Reports/Weekly plan.md\"", updated)
        assertEquals(updated, appendKnowledgeCitation(updated, file.workspacePath))
        assertEquals(draft, appendKnowledgeCitation(draft, ""))
    }

    @Test
    fun tabletConfigurationDoesNotSubmitProtectedSectionsOrMaskedCredentials() {
        val draft = UserConfigDraft.from(Json.parseToJsonElement("""
            {"config":{"provider":{"model":"main","api_key":"***"},"skills":{"shared_whitelist":["example"]}}}
        """.trimIndent()))
        val changes = draft.toChanges(includeProtected = false)
        assertEquals(setOf("provider", "agent_models", "multimodal_models", "multimodal_routing", "task_plan"), changes.keys)
        assertFalse(changes.toString().contains("***"))
    }
}
