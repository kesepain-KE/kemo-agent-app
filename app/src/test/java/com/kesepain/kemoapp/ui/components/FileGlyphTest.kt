package com.kesepain.kemoapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FileGlyphTest {
    @Test
    fun documentIconsUseTheOriginalTypeWhenPreviewIsPdf() {
        assertEquals(KemoGlyph.Pdf, fileGlyph("guide.PDF"))
        assertEquals(KemoGlyph.Word, fileGlyph("report.DOCX", "application/pdf"))
        assertEquals(KemoGlyph.Ppt, fileGlyph("slides.PPTX", "application/pdf"))
    }

    @Test
    fun iconsCanUseMimeWhenTheNameHasNoExtension() {
        assertEquals(KemoGlyph.Word, fileGlyph("report", "application/msword"))
        assertEquals(KemoGlyph.Ppt, fileGlyph("slides", "application/vnd.openxmlformats-officedocument.presentationml.presentation"))
        assertEquals(KemoGlyph.Audio, fileGlyph("recording", "audio/mpeg"))
        assertEquals(KemoGlyph.File, fileGlyph("notes", "text/plain"))
    }

    @Test
    fun mediaExtensionsGetMatchingIconsWithoutMime() {
        assertEquals(KemoGlyph.Image, fileGlyph("photo.webp"))
        assertEquals(KemoGlyph.Audio, fileGlyph("recording.m4a"))
        assertEquals(KemoGlyph.Video, fileGlyph("movie.MP4"))
    }
}
