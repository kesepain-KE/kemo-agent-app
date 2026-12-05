package com.kesepain.kemoapp.ui.components

internal fun fileGlyph(name: String, mimeType: String = "", kind: String = mediaKind("", mimeType, name)): KemoGlyph {
    when (kind) {
        "image" -> return KemoGlyph.Image
        "audio" -> return KemoGlyph.Audio
        "video" -> return KemoGlyph.Video
    }
    // Office previews can be served as PDFs. Keep the icon of the original document.
    return when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> KemoGlyph.Pdf
        "doc", "docx", "docm", "dot", "dotx", "dotm" -> KemoGlyph.Word
        "ppt", "pptx", "pptm", "pps", "ppsx", "ppsm", "pot", "potx", "potm" -> KemoGlyph.Ppt
        else -> when (val mime = mimeType.substringBefore(';').trim().lowercase()) {
            "application/pdf" -> KemoGlyph.Pdf
            "application/msword", "application/vnd.ms-word.document.macroenabled.12" -> KemoGlyph.Word
            "application/vnd.ms-powerpoint", "application/vnd.ms-powerpoint.presentation.macroenabled.12" -> KemoGlyph.Ppt
            else -> when {
                mime.startsWith("application/vnd.openxmlformats-officedocument.wordprocessingml.") -> KemoGlyph.Word
                mime.startsWith("application/vnd.openxmlformats-officedocument.presentationml.") -> KemoGlyph.Ppt
                else -> KemoGlyph.File
            }
        }
    }
}

/** Backend artifacts are not fully consistent: some audio outputs are labelled
 * `audio_output`/`speech` and some only provide a MIME type. Keep rendering
 * resilient by deriving the presentation kind from all available metadata. */
internal fun mediaKind(type: String, mimeType: String, name: String): String {
    val normalizedType = type.trim().lowercase()
    if (normalizedType in MEDIA_KINDS) return normalizedType
    if (normalizedType in setOf("audio_output", "speech", "voice", "sound")) return "audio"
    if (normalizedType in setOf("video_output", "movie")) return "video"
    if (normalizedType in setOf("image_output", "picture", "photo")) return "image"
    val mime = mimeType.trim().lowercase()
    if (mime.startsWith("audio/")) return "audio"
    if (mime.startsWith("video/")) return "video"
    if (mime.startsWith("image/")) return "image"
    return when (name.substringAfterLast('.', "").lowercase()) {
        in AUDIO_EXTENSIONS -> "audio"
        in VIDEO_EXTENSIONS -> "video"
        in IMAGE_EXTENSIONS -> "image"
        else -> "file"
    }
}

internal val MEDIA_KINDS = setOf("image", "audio", "video")
private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "oga", "flac", "opus", "amr", "3gp")
private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "3gp", "m4v", "avi")
private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif")
