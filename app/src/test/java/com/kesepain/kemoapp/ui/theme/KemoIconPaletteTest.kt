package com.kesepain.kemoapp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KemoIconPaletteTest {
    @Test
    fun recolorsAccentFillAndStrokeWithoutChangingOutlineOrGeometry() {
        for (dark in listOf(false, true)) {
            val original = phoneAccent(dark)
            val accent = kemoColorScheme(KemoTone.Blue, dark).primary
            val outline = SolidColor(if (dark) Color.White else Color.Black)
            val path = listOf(PathNode.MoveTo(1f, 2f), PathNode.LineTo(4f, 8f))
            val icon = ImageVector.Builder(
                defaultWidth = 24.dp, defaultHeight = 24.dp,
                viewportWidth = 24f, viewportHeight = 24f, autoMirror = true,
            ).apply {
                addPath(pathData = path, stroke = outline)
                addGroup(translationX = 2f)
                addPath(pathData = path, fill = SolidColor(original), stroke = SolidColor(original), strokeAlpha = 0.6f)
                clearGroup()
            }.build()

            val recolored = icon.withAccent(original, accent)
            val group = recolored.root[1] as VectorGroup
            val themedPath = group[0] as VectorPath
            assertTrue(recolored.autoMirror)
            assertEquals(2f, group.translationX, 0f)
            assertEquals(icon.root[0], recolored.root[0])
            assertNull((recolored.root[0] as VectorPath).fill)
            assertEquals(path, themedPath.pathData)
            assertEquals(SolidColor(accent), themedPath.fill)
            assertEquals(SolidColor(accent), themedPath.stroke)
            assertEquals(0.6f, themedPath.strokeAlpha, 0f)
        }
    }
}
