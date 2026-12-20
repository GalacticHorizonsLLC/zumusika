package com.metroui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The 20 canonical Windows Phone 8 / Codename Metro accent colors.
 */
enum class MetroAccent(
    val displayName: String,
    val color: Color,
    val hex: String
) {
    Lime("lime", Color(0xFFA4C400), "#A4C400"),
    Green("green", Color(0xFF60A917), "#60A917"),
    Emerald("emerald", Color(0xFF008A00), "#008A00"),
    Teal("teal", Color(0xFF00ABA9), "#00ABA9"),
    Cyan("cyan", Color(0xFF1BA1E2), "#1BA1E2"),
    Cobalt("cobalt", Color(0xFF0050EF), "#0050EF"),
    Indigo("indigo", Color(0xFF6A00FF), "#6A00FF"),
    Violet("violet", Color(0xFFAA00FF), "#AA00FF"),
    Pink("pink", Color(0xFFF472D0), "#F472D0"),
    Magenta("magenta", Color(0xFFD80073), "#D80073"),
    Crimson("crimson", Color(0xFFA20025), "#A20025"),
    Red("red", Color(0xFFE51400), "#E51400"),
    Orange("orange", Color(0xFFFA6800), "#FA6800"),
    Amber("amber", Color(0xFFF0A30A), "#F0A30A"),
    Yellow("yellow", Color(0xFFD8C100), "#D8C100"),
    Brown("brown", Color(0xFF825A2C), "#825A2C"),
    Olive("olive", Color(0xFF6D8764), "#6D8764"),
    Steel("steel", Color(0xFF647687), "#647687"),
    Mauve("mauve", Color(0xFF76608A), "#76608A"),
    Sienna("sienna", Color(0xFF7A3B3F), "#7A3B3F");

    /** Contrasting foreground color for content drawn directly over this accent. */
    val onAccent: Color
        get() = if (color.luminance() > 0.62f) Color.Black else Color.White
}
