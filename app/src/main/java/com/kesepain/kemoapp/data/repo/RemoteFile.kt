package com.kesepain.kemoapp.data.repo

import java.io.File
import java.io.IOException

enum class FileArea(val scope: String, val knowledge: Boolean = false) {
    Upload("upload"), Generated("download"), Personal("user", true),
    Shared("shared", true), Global("global", true);

    val writable: Boolean get() = this != Shared && this != Global
}

data class RemoteFile(
    val area: FileArea,
    val path: String,
    val name: String = path.substringAfterLast('/'),
    val workspacePath: String = "",
    val grantId: String = "",
) {
    val key: String get() = if (grantId.isBlank()) "${area.scope}:$path" else "artifact:$grantId"
}

enum class FileChange(val wireName: String) { Copy("copy"), Rename("rename"), Trash("trash") }

data class FilePreviewPayload(val file: File, val mimeType: String, val text: String)

internal class FilePreviewTooLarge : IOException("preview exceeds size limit")
internal class FrameworkOffline : IOException("bridge upstream unavailable")
internal class ConnectionCheckUnavailable : IOException("bridge does not report upstream status")

internal fun scopedFilePath(area: FileArea, boundUser: String, path: String): String {
    val directory = if (area == FileArea.Upload) "file_upload" else "download"
    return if (area.knowledge) path else path.removePrefix("users/$boundUser/$directory/")
}

internal fun workspaceRelativePath(root: String, path: String): String {
    if (root.isBlank()) return ""
    val base = root.trimEnd('/')
    val value = if (path.isEmpty()) base else "$base/$path"
    if (value.any { it == '\\' || it == ':' || it.isISOControl() } ||
        value.split('/').any { it.isBlank() || it == "." || it == ".." }
    ) return ""
    return value
}
