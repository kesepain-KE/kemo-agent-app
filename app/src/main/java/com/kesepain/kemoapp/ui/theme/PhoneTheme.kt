package com.kesepain.kemoapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

internal val LocalTabletDesign = staticCompositionLocalOf { false }
internal val LocalKemoDesign = staticCompositionLocalOf { false }

// Keep the vector artwork key independent of the active color scheme.
internal fun ColorScheme.mobileSurfaces(dark: Boolean, tone: KemoTone?): ColorScheme {
    fun pair(light: Long, night: Long) = Color(if (dark) night else light)
    val paper = pair(0xFFFFFFFF, 0xFF191816)
    val card = pair(0xFFFFFFFF, 0xFF201F1D)
    val ink = pair(0xFF181D25, 0xFFE9E7E3)
    val inset = pair(0xFFF5F6F9, 0xFF2B2927)
    val muted = pair(0xFF45505F, 0xFFB3ADA6)
    val action = when (tone) {
        KemoTone.Purple -> pair(0xFF22252B, 0xFFF0F0F0)
        KemoTone.Logo -> pair(0xFF564ED8, 0xFFBCBCFF)
        KemoTone.Green -> pair(0xFF367661, 0xFF8FD5BD)
        KemoTone.Blue -> pair(0xFF5864B3, 0xFFBBC3FF)
        else -> primary
    }
    val selected = when (tone) {
        KemoTone.Purple -> pair(0xFFF0F2F9, 0xFF292726)
        KemoTone.Logo -> pair(0xFFEFEEFF, 0xFF30304C)
        else -> primaryContainer
    }
    return copy(
        background = paper, onBackground = ink, surface = paper, onSurface = ink,
        surfaceContainerLowest = paper, surfaceContainerLow = inset, surfaceContainer = card,
        surfaceContainerHigh = pair(0xFFEEF1F4, 0xFF262523), surfaceContainerHighest = inset,
        surfaceVariant = inset, onSurfaceVariant = muted, surfaceTint = Color.Transparent,
        primary = action, onPrimary = pair(0xFFFFFFFF, 0xFF191919),
        primaryContainer = selected, onPrimaryContainer = ink,
        secondary = muted, onSecondary = paper, secondaryContainer = selected, onSecondaryContainer = ink,
        tertiary = action, onTertiary = paper, tertiaryContainer = selected, onTertiaryContainer = ink,
        outline = pair(0xFF576374, 0xFFAAA49D), outlineVariant = pair(0xFFE1E4E9, 0xFF41403E),
        inverseSurface = ink, inverseOnSurface = paper, inversePrimary = paper,
    )
}

internal fun phoneAccent(dark: Boolean): Color = if (dark) Color(0xFFD97757) else Color(0xFFC96442)

internal fun ColorScheme.kemoSurfaces(dark: Boolean, useDesignAccent: Boolean): ColorScheme {
    val canvas = if (dark) Color(0xFF0B0B0B) else Color(0xFFFAF9F6)
    val low = if (dark) Color(0xFF151515) else Color(0xFFF3F1EC)
    val raised = if (dark) Color(0xFF1A1A19) else Color.White
    val high = if (dark) Color(0xFF20201F) else Color(0xFFECEAE3)
    val bubble = if (dark) Color(0xFF232322) else Color(0xFFEFECE5)
    val ink = if (dark) Color(0xFFECECE9) else Color(0xFF181816)
    val muted = if (dark) Color(0xFF9E9E98) else Color(0xFF64625B)
    val accent = phoneAccent(dark)
    return copy(
        background = canvas,
        onBackground = ink,
        surface = canvas,
        onSurface = ink,
        surfaceVariant = bubble,
        onSurfaceVariant = muted,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = low,
        surfaceContainer = raised,
        surfaceContainerHigh = high,
        surfaceContainerHighest = bubble,
        outline = muted,
        outlineVariant = high,
        inverseSurface = if (dark) Color(0xFFECECE9) else Color(0xFF292722),
        inverseOnSurface = if (dark) Color(0xFF181816) else Color(0xFFFAF9F6),
        primary = if (useDesignAccent) accent else primary,
        onPrimary = if (useDesignAccent) Color(0xFF181816) else onPrimary,
        primaryContainer = if (useDesignAccent) {
            if (dark) Color(0xFF3B2721) else Color(0xFFF5E5DE)
        } else primaryContainer,
        onPrimaryContainer = if (useDesignAccent) ink else onPrimaryContainer,
        secondary = if (useDesignAccent) muted else secondary,
        onSecondary = if (useDesignAccent) canvas else onSecondary,
        secondaryContainer = if (useDesignAccent) high else secondaryContainer,
        onSecondaryContainer = if (useDesignAccent) ink else onSecondaryContainer,
        tertiary = if (useDesignAccent) muted else tertiary,
        onTertiary = if (useDesignAccent) canvas else onTertiary,
        tertiaryContainer = if (useDesignAccent) high else tertiaryContainer,
        onTertiaryContainer = if (useDesignAccent) ink else onTertiaryContainer,
        surfaceTint = if (useDesignAccent) accent else surfaceTint,
    )
}

internal fun kemoDesignTypography(dark: Boolean) = with(KemoTypography) {
    fun TextStyle.adjust(tnum: Boolean = false): TextStyle = copy(
        fontWeight = if (dark) fontWeight?.let { FontWeight((it.weight - 40).coerceAtLeast(100)) } else fontWeight,
        fontFeatureSettings = if (tnum) "tnum" else fontFeatureSettings,
    )
    copy(
        displaySmall = displaySmall.adjust(),
        headlineSmall = headlineSmall.adjust(),
        titleLarge = titleLarge.adjust(),
        titleMedium = titleMedium.adjust(),
        titleSmall = titleSmall.adjust(),
        bodyLarge = bodyLarge.adjust(),
        bodyMedium = bodyMedium.adjust(),
        bodySmall = bodySmall.adjust(),
        labelLarge = labelLarge.adjust(tnum = true),
        labelMedium = labelMedium.adjust(tnum = true),
        labelSmall = labelSmall.adjust(tnum = true),
    )
}
