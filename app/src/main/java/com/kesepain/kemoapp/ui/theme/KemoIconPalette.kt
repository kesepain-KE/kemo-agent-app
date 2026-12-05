package com.kesepain.kemoapp.ui.theme

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.res.vectorResource

internal val LocalKemoIconPalette = staticCompositionLocalOf<KemoIconPalette> {
    error("KemoIcon requires KemoTheme")
}

internal class KemoIconPalette(private val context: Context, dark: Boolean, private val accent: Color) {
    private val artworkAccent = phoneAccent(dark)
    private val vectors = mutableMapOf<Int, ImageVector>()

    fun vector(@DrawableRes id: Int): ImageVector = vectors.getOrPut(id) {
        ImageVector.vectorResource(context.theme, context.resources, id).withAccent(artworkAccent, accent)
    }
}

internal fun ImageVector.withAccent(from: Color, to: Color): ImageVector {
    if (from == to) return this
    val accent = SolidColor(to)
    fun Brush?.recolor(): Brush? = if ((this as? SolidColor)?.value == from) accent else this

    fun ImageVector.Builder.addChildren(group: VectorGroup) {
        for (node in group) {
            when (node) {
                is VectorPath -> addPath(
                    pathData = node.pathData,
                    pathFillType = node.pathFillType,
                    name = node.name,
                    fill = node.fill.recolor(),
                    fillAlpha = node.fillAlpha,
                    stroke = node.stroke.recolor(),
                    strokeAlpha = node.strokeAlpha,
                    strokeLineWidth = node.strokeLineWidth,
                    strokeLineCap = node.strokeLineCap,
                    strokeLineJoin = node.strokeLineJoin,
                    strokeLineMiter = node.strokeLineMiter,
                    trimPathStart = node.trimPathStart,
                    trimPathEnd = node.trimPathEnd,
                    trimPathOffset = node.trimPathOffset,
                )
                is VectorGroup -> {
                    addGroup(
                        name = node.name,
                        rotate = node.rotation,
                        pivotX = node.pivotX,
                        pivotY = node.pivotY,
                        scaleX = node.scaleX,
                        scaleY = node.scaleY,
                        translationX = node.translationX,
                        translationY = node.translationY,
                        clipPathData = node.clipPathData,
                    )
                    addChildren(node)
                    clearGroup()
                }
            }
        }
    }

    return ImageVector.Builder(
        name = name,
        defaultWidth = defaultWidth,
        defaultHeight = defaultHeight,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        tintColor = tintColor,
        tintBlendMode = tintBlendMode,
        autoMirror = autoMirror,
    ).apply { addChildren(root) }.build()
}
