package com.kesepain.kemoapp.ui.screens.knowledge

import com.kesepain.kemoapp.data.repo.FileArea
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.data.repo.workspaceRelativePath
import com.kesepain.kemoapp.ui.components.JsonRecord
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal data class KnowledgeLocation(val scope: String, val path: String = "") {
    val parent: KnowledgeLocation?
        get() = if (path.isEmpty()) null else copy(path = path.substringBeforeLast('/', ""))
}

internal data class KnowledgeEntry(
    val location: KnowledgeLocation,
    val directory: Boolean,
    val size: Long? = null,
    val title: String = "",
) {
    val name: String get() = location.path.substringAfterLast('/')

}

internal class KnowledgeIndex private constructor(
    private val roots: Map<String, String>,
    private val entries: Map<KnowledgeLocation, List<KnowledgeEntry>>,
    private val folders: Set<KnowledgeLocation>,
) {
    val scopes: List<String> get() = roots.keys.toList()

    fun workspacePath(location: KnowledgeLocation): String =
        workspaceRelativePath(roots[location.scope].orEmpty(), location.path)

    fun file(entry: KnowledgeEntry): RemoteFile {
        val area = FileArea.entries.first { it.knowledge && it.scope == entry.location.scope }
        return RemoteFile(area, entry.location.path, entry.name, workspacePath(entry.location))
    }

    fun contains(location: KnowledgeLocation): Boolean =
        location.scope in roots && (location.path.isEmpty() || location in folders)

    fun children(location: KnowledgeLocation): List<KnowledgeEntry> = entries[location].orEmpty()

    fun documents(query: String): List<KnowledgeEntry> = entries.values.asSequence().flatten()
        .filter { !it.directory && (it.location.path.contains(query, ignoreCase = true) ||
            it.title.contains(query, ignoreCase = true)) }
        .take(30).toList()

    companion object {
        fun parse(value: JsonElement?): KnowledgeIndex {
            val root = (value as? JsonObject)?.let(::JsonRecord)
            val roots = root?.children("roots").orEmpty()
                .filter { it.text("scope") in setOf("user", "shared", "global") }
                .associate { it.text("scope") to it.text("relative_path") }
            fun entries(key: String, directory: Boolean) = root?.children(key).orEmpty().mapNotNull { item ->
                val scope = item.text("scope")
                val path = item.text("relative_path")
                if (scope !in roots || path.any { it == '\\' || it.isISOControl() } ||
                    path.split('/').any { it.isEmpty() || it == "." || it == ".." }
                ) return@mapNotNull null
                KnowledgeEntry(KnowledgeLocation(scope, path), directory, item.number("size")?.toLong(), item.text("title"))
            }
            val folders = entries("directories", true)
            val rows = (folders + entries("documents", false)).distinctBy(KnowledgeEntry::location)
                .sortedWith(compareBy<KnowledgeEntry> { !it.directory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .groupBy { checkNotNull(it.location.parent) }
            return KnowledgeIndex(roots, rows, folders.mapTo(mutableSetOf(), KnowledgeEntry::location))
        }
    }
}
