package com.metroui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class MetroPolarity {
    Dark,
    Light
}

@Immutable
data class MetroColorScheme(
    val polarity: MetroPolarity,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val appBarBackground: Color,
    val foreground: Color,
    val foregroundSecondary: Color,
    val foregroundMuted: Color,
    val chromeBorder: Color,
    val subtleDivider: Color,
    val inputBackground: Color,
    val accent: Color,
    val onAccent: Color,
    val secondaryAccent: Color,
    val onSecondaryAccent: Color,
    val scrim: Color,
    val isRecipeCanvas: Boolean = false
) {
    val isDark: Boolean get() = polarity == MetroPolarity.Dark

    companion object {
        fun contrastingForeground(canvas: Color): Color =
            if (canvas.luminance() > 0.42f) Color.Black else Color.White

        fun dark(
            accent: MetroAccent = MetroAccent.Cyan,
            secondaryAccent: Color = accent.color
        ): MetroColorScheme = dark(accent.color, accent.onAccent, secondaryAccent)

        fun dark(
            accentColor: Color,
            onAccentColor: Color = contrastingForeground(accentColor),
            secondaryAccent: Color = accentColor
        ): MetroColorScheme = MetroColorScheme(
            polarity = MetroPolarity.Dark,
            background = Color(0xFF000000),
            surface = Color(0xFF141414),
            surfaceElevated = Color(0xFF1F1F1F),
            appBarBackground = Color(0xFF1F1F1F),
            foreground = Color(0xFFFFFFFF),
            foregroundSecondary = Color(0xFFB3B3B3),
            foregroundMuted = Color(0xFF666666),
            chromeBorder = Color(0xFFFFFFFF),
            subtleDivider = Color(0xFF2B2B2B),
            inputBackground = Color(0xFF1A1A1A),
            accent = accentColor,
            onAccent = onAccentColor,
            secondaryAccent = secondaryAccent,
            onSecondaryAccent = contrastingForeground(secondaryAccent),
            scrim = Color(0xB8000000),
            isRecipeCanvas = false
        )

        fun light(
            accent: MetroAccent = MetroAccent.Cyan,
            secondaryAccent: Color = accent.color
        ): MetroColorScheme = light(accent.color, accent.onAccent, secondaryAccent)

        fun light(
            accentColor: Color,
            onAccentColor: Color = contrastingForeground(accentColor),
            secondaryAccent: Color = accentColor
        ): MetroColorScheme = MetroColorScheme(
            polarity = MetroPolarity.Light,
            background = Color(0xFFFFFFFF),
            surface = Color(0xFFF2F2F2),
            surfaceElevated = Color(0xFFE6E6E6),
            appBarBackground = Color(0xFFE6E6E6),
            foreground = Color(0xFF000000),
            foregroundSecondary = Color(0xFF555555),
            foregroundMuted = Color(0xFF999999),
            chromeBorder = Color(0xFF000000),
            subtleDivider = Color(0xFFDADADA),
            inputBackground = Color(0xFFEDEDED),
            accent = accentColor,
            onAccent = onAccentColor,
            secondaryAccent = secondaryAccent,
            onSecondaryAccent = contrastingForeground(secondaryAccent),
            scrim = Color(0x88FFFFFF),
            isRecipeCanvas = false
        )
    }
}
