package com.kesepain.kemoapp.ui.screens

import com.kesepain.kemoapp.ui.components.ScheduledTask
import com.kesepain.kemoapp.ui.components.ScheduledTaskContent
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeIndex
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeLocation
import com.kesepain.kemoapp.ui.screens.modules.expansionReferences
import com.kesepain.kemoapp.ui.screens.modules.perceptionReferences
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneReferenceTest {
    @Test
    fun moduleInventoryDoesNotHideEntriesWithoutInjectedContent() {
        val expands = parse("""
            {"expands": [
                {"scope":"global","items":[
                    {"id":"status","display_name":"Status","data":"# Current status"},
                    {"id":"unselected","display_name":"Unselected","active_for_main_agent":true,"data":null}
                ]},
                {"scope":"user","items":[{"id":"status","display_name":"Local status","data":"  "}]}
            ]}
        """.trimIndent())
        val cards = expansionReferences(expands)
        assertEquals(listOf("global:status", "global:unselected", "user:status"), cards.map { it.key })
        assertEquals(listOf(true, false, false), cards.map { it.injected })

        val senses = perceptionReferences(parse("""
            {"sources":[
                {"id":"clock","display_name":"Clock","data":"# Time"},
                {"id":"weather","display_name":"Weather","data":null,"collected_markdown":"not injected"}
            ]}
        """.trimIndent()))
        assertEquals(listOf(true, false), senses.map { it.injected })
        assertEquals("", senses.last().markdown)
        assertTrue(perceptionReferences(parse("""{"sources":[],"summary":{"total":3}}""")).isEmpty())
    }

    @Test
    fun knowledgeShowsOnlyImmediateChildrenAndRetainsEmptyFoldersAndSeparateScopes() {
        val index = KnowledgeIndex.parse(parse("""
            {"roots":[{"scope":"user"},{"scope":"shared"},{"scope":"global"}],
             "directories":[
                {"scope":"user","relative_path":"Project"},
                {"scope":"user","relative_path":"Project/Slides"},
                {"scope":"user","relative_path":"Empty"},
                {"scope":"shared","relative_path":"Project"}
             ],
             "documents":[
                {"scope":"user","relative_path":"Index.md"},
                {"scope":"user","relative_path":"Project/Brief.docx"},
                {"scope":"user","relative_path":"Project/Slides/Launch.pptx"},
                {"scope":"shared","relative_path":"Project/Handbook.pdf"},
                {"scope":"user","relative_path":"../private.txt"}
             ]}
        """.trimIndent()))
        val user = KnowledgeLocation("user")
        val project = user.copy(path = "Project")
        val slides = project.copy(path = "Project/Slides")
        assertEquals(listOf("user", "shared", "global"), index.scopes)
        assertEquals(listOf("Empty", "Project", "Index.md"), index.children(user).map { it.name })
        assertEquals(listOf("Slides", "Brief.docx"), index.children(project).map { it.name })
        assertEquals(listOf("Launch.pptx"), index.children(slides).map { it.name })
        assertEquals(project, slides.parent)
        assertEquals(listOf("Handbook.pdf"), index.children(project.copy(scope = "shared")).map { it.name })
        val empty = user.copy(path = "Empty")
        assertTrue(index.contains(empty))
        assertTrue(index.children(empty).isEmpty())
        assertFalse(index.contains(user.copy(path = "Index.md")))
    }

    @Test
    fun scheduledTaskReadsPromptFromMatchingDetailNotItsScheduleSummary() {
        val summary = parse("""
            [{"task_id":"cron_0fabba98","title":"Report","type":"weekly","status":"enabled",
              "last_state":"never","user_defined":true,"times":["09:10","17:45"],"weekdays":[1,7]}]
        """.trimIndent()).records("cron_tasks").single()
        val task = requireNotNull(ScheduledTask.fromSummary(summary))
        assertEquals("enabled", task.status)
        assertEquals(listOf("09:10", "17:45"), task.times)
        assertEquals(listOf(1, 7), task.weekdays)

        val detail = parse("""{"cron_task":{"task_id":"cron_0fabba98","user_defined":true,"prompt":"# Read the report"}}""")
        assertEquals(ScheduledTaskContent(false, "# Read the report"), ScheduledTaskContent.fromDetail(detail, task.id))
        assertThrows(IllegalArgumentException::class.java) {
            ScheduledTaskContent.fromDetail(detail, "cron_other")
        }
        val system = parse("""{"cron_task":{"task_id":"maintenance","exec_mode":"system","prompt":"not to be displayed"}}""")
        assertEquals(ScheduledTaskContent(true, ""), ScheduledTaskContent.fromDetail(system, "maintenance"))
    }

    private fun parse(text: String) = Json.parseToJsonElement(text)
}
