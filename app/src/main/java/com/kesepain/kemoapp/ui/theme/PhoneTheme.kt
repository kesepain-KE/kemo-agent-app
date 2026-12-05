package com.kesepain.kemoapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

internal val LocalTabletDesign = staticCompositionLocalOf { false }
internal val LocalKemoDesign = staticCompositionLocalOf { false }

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
