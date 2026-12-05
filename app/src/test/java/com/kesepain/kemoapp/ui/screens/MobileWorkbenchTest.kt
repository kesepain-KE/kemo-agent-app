package com.kesepain.kemoapp.ui.screens

import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.local.LocalHistoryMark
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.repo.FileArea
import com.kesepain.kemoapp.data.repo.scopedFilePath
import com.kesepain.kemoapp.data.repo.workspaceRelativePath
import com.kesepain.kemoapp.ui.screens.chat.ChatCommand
import com.kesepain.kemoapp.ui.screens.chat.historyItems
import com.kesepain.kemoapp.ui.screens.files.previewIssue
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeIndex
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeLocation
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class MobileWorkbenchTest {
    @Test
    fun slashCommandsOnlyConsumeAnExactCommandAndSuggestByPrefix() {
        assertEquals(5, ChatCommand.matches("/").size)
        assertEquals(listOf(ChatCommand.Clear), ChatCommand.matches("/cl"))
        assertEquals(ChatCommand.Retry, ChatCommand.exact("  /RETRY "))
        assertNull(ChatCommand.exact("/retry the request"))
        assertTrue(ChatCommand.matches("/tmp/archive").isEmpty())
        assertTrue(ChatCommand.matches("Explain /new").isEmpty())
    }

    @Test
    fun onlyLocalMarksAffectHistoryOrderingAndFavorites() {
        val history = Json.parseToJsonElement("""
            {"sessions":[
                {"session_id":"remote","title":"Remote pin","updated_at":"2026-12-05T12:00:00Z","pinned":true,"favorite":true},
                {"session_id":"local","title":"Local pin","updated_at":"2026-12-04T12:00:00Z"},
                {"session_id":"kb_hidden","title":"External agent"}
            ]}
        """.trimIndent())
        val marks = mapOf(
            "local" to LocalHistoryMark("Local pin", "2026-12-04T12:00:00Z", 2, pinned = true),
            "next_page" to LocalHistoryMark("On another page", "2026-12-03T12:00:00Z", 4, favorite = true),
        )
        assertEquals(listOf("local", "remote", "next_page"),
            historyItems(history, marks, "", false).map { it.text("session_id") })
        assertEquals(listOf("next_page"), historyItems(history, marks, "", true).map { it.text("session_id") })
        assertEquals(listOf("remote", "local"),
            historyItems(history, emptyMap(), "", false).map { it.text("session_id") })
        assertTrue(historyItems(null, marks, "unmatched", false).isEmpty())
    }

    @Test
    fun knowledgePathUsesTheActualWorkspaceRootAndKeepsReadOnlyScopes() {
        val index = KnowledgeIndex.parse(Json.parseToJsonElement("""
            {"roots":[{"scope":"user","relative_path":"users/qa/knowledge","absolute_path":"C:/private"},
                      {"scope":"shared","relative_path":"knowledge/share"}],
             "directories":[{"scope":"user","relative_path":"Reports"}],
             "documents":[{"scope":"user","relative_path":"Reports/目标.docx"},
                          {"scope":"shared","relative_path":"Readme.md"}]}
        """.trimIndent()))
        assertEquals("users/qa/knowledge/Reports/目标.docx",
            index.file(index.children(KnowledgeLocation("user", "Reports")).single()).workspacePath)
        val shared = index.file(index.children(KnowledgeLocation("shared")).single())
        assertFalse(shared.area.writable)
        assertEquals("knowledge/share/Readme.md", shared.workspacePath)
        assertEquals("", workspaceRelativePath("C:/private", "Readme.md"))
        assertEquals("", workspaceRelativePath("users/qa/knowledge", "../private"))
        assertEquals("p.txt", scopedFilePath(FileArea.Upload, "qa", "users/qa/file_upload/p.txt"))
    }

    @Test
    fun knowledgeFolderCopyUsesWorkspaceRelativePathsOnly() {
        val index = KnowledgeIndex.parse(Json.parseToJsonElement("""
            {"roots":[{"scope":"user","relative_path":"users/qa/knowledge/","absolute_path":"C:/private"},
                      {"scope":"shared","relative_path":"knowledge/share"},
                      {"scope":"global","absolute_path":"/private/knowledge"}],
             "directories":[{"scope":"user","relative_path":"项目"},
                            {"scope":"user","relative_path":"项目/空目录"},
                            {"scope":"shared","relative_path":"项目"}]}
        """.trimIndent()))
        val user = KnowledgeLocation("user")
        val project = index.children(user).single().location
        val nested = index.children(project).single().location
        assertEquals("users/qa/knowledge", index.workspacePath(user))
        assertEquals("users/qa/knowledge/项目/空目录", index.workspacePath(nested))
        assertEquals("knowledge/share/项目", index.workspacePath(project.copy(scope = "shared")))
        assertEquals("", index.workspacePath(KnowledgeLocation("global")))
        assertEquals("", workspaceRelativePath("/private/knowledge", ""))
    }

    @Test
    fun previewMessagesSeparateUnsupportedBridgeFromMissingGrantAndFormat() {
        assertEquals(R.string.reference_not_exposed,
            previewIssue(BridgeHttpException(403, "capability_not_granted"), "p.pdf"))
        assertEquals(R.string.file_not_granted,
            previewIssue(BridgeHttpException(403, "artifact_not_granted"), "p.pdf"))
        assertEquals(R.string.knowledge_preview_missing, previewIssue(BridgeHttpException(404), "p.docx"))
        assertEquals(R.string.knowledge_preview_office_failed, previewIssue(BridgeHttpException(503), "p.docx"))
        assertEquals(R.string.preview_external_hint, previewIssue(BridgeHttpException(400), "p.bin"))
    }
}
