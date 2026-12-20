package com.metroui.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.metroui.theme.MetroColorScheme
import com.metroui.theme.MetroPolarity
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class SanzoColorMatch(
    val sanzoColor: SanzoColor,
    val deltaE: Float
)

@Immutable
data class SanzoPartnerSuggestion(
    val color: SanzoColor,
    val sharedRecipeCount: Int,
    val sampleRecipeIds: List<Int>,
    val contrastOnBlack: Float,
    val contrastOnWhite: Float
)

@Immutable
data class MetroColorPairingReport(
    val seedHex: String,
    val anchor: SanzoColorMatch,
    val nearbyMatches: List<SanzoColorMatch>,
    val recipes: List<SanzoCombination>,
    val rankedPartners: List<SanzoPartnerSuggestion>
)

@Immutable
data class MetroRecipeTheme(
    val recipe: SanzoCombination,
    val canvasColorName: String,
    val accentColorName: String,
    val secondaryColorName: String,
    val colorScheme: MetroColorScheme
)

/**
 * Color pairing advisor powered by Sanzo Wada's "A Dictionary of Color Combinations"
 * (159 colors, 348 curated Duo/Trio/Quartet recipes from https://sanzo-wada.dmbk.io/).
 */
object MetroColorAdvisor {

    fun parseHex(input: String): Color? {
        val cleaned = input.trim().removePrefix("#")
        val full = when (cleaned.length) {
            3 -> buildString {
                cleaned.forEach { ch -> append(ch); append(ch) }
            }
            6 -> cleaned
            else -> return null
        }
        val rgb = full.toIntOrNull(16) ?: return null
        return Color(0xFF000000L or rgb.toLong())
    }

    fun toHex(color: Color): String {
        val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
        val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
        val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
        return "#%02x%02x%02x".format(r, g, b)
    }

    fun contrastRatio(a: Color, b: Color): Float {
        val l1 = a.luminance()
        val l2 = b.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun searchColors(query: String, group: Char? = null): List<SanzoColor> {
        val needle = query.lowercase().replace("'", "").replace(Regex("[^a-z0-9]+"), " ").trim()
        return SanzoWadaCatalog.colors.filter { c ->
            (group == null || c.group == group.lowercaseChar()) &&
                (needle.isEmpty() || c.name.lowercase().replace("'", "").contains(needle) ||
                    c.hex.lowercase().contains(needle))
        }
    }

    fun nearestColors(hex: String, limit: Int = 5): List<SanzoColorMatch> {
        val target = parseHex(hex) ?: return emptyList()
        return nearestColors(target, limit)
    }

    fun nearestColors(target: Color, limit: Int = 5): List<SanzoColorMatch> {
        val targetLab = rgbToLab(target)
        return SanzoWadaCatalog.colors
            .map { candidate ->
                val d = labDistance(targetLab, rgbToLab(candidate.color))
                SanzoColorMatch(candidate, (d * 100f).roundToInt() / 100f)
            }
            .sortedWith(compareBy<SanzoColorMatch> { it.deltaE }.thenBy { it.sanzoColor.index })
            .take(limit.coerceIn(1, 20))
    }

    fun combinationsFor(
        color: SanzoColor,
        type: SanzoCombinationType? = null
    ): List<SanzoCombination> =
        color.combinationIds
            .mapNotNull { SanzoWadaCatalog.combinationsById[it] }
            .filter { type == null || it.type == type }

    fun combinationsWith(
        slugs: List<String>,
        type: SanzoCombinationType? = null
    ): List<SanzoCombination> {
        val targets = slugs.mapNotNull { SanzoWadaCatalog.colorsBySlug[it] }
        if (targets.size != slugs.size || targets.isEmpty()) return emptyList()
        return SanzoWadaCatalog.combinations.filter { combo ->
            (type == null || combo.type == type) &&
                targets.all { t -> combo.id in t.combinationIds }
        }
    }

    /**
     * Given any seed color (e.g., a shade of blue), identifies the closest perceptual
     * Sanzo Wada anchor color and returns all official color recipes and ranked
     * companion partner colors.
     */
    fun suggestPairings(
        seedColor: Color,
        maxRecipes: Int = 24
    ): MetroColorPairingReport {
        val matches = nearestColors(seedColor, limit = 5)
        val anchor = matches.first()
        val anchorRecipes = combinationsFor(anchor.sanzoColor)
        val secondaryRecipes = if (anchorRecipes.size < 4 && matches.size > 1) {
            combinationsFor(matches[1].sanzoColor)
        } else {
            emptyList()
        }
        val combinedRecipes = (anchorRecipes + secondaryRecipes)
            .distinctBy { it.id }
            .take(maxRecipes)

        val partnerCounts = LinkedHashMap<Int, MutableList<Int>>()
        anchorRecipes.forEach { combo ->
            combo.colors.forEach { partner ->
                if (partner.index != anchor.sanzoColor.index) {
                    partnerCounts.getOrPut(partner.index) { mutableListOf() }.add(combo.id)
                }
            }
        }

        val rankedPartners = partnerCounts.entries
            .mapNotNull { (idx, recipeIds) ->
                val c = SanzoWadaCatalog.colorsByIndex[idx] ?: return@mapNotNull null
                SanzoPartnerSuggestion(
                    color = c,
                    sharedRecipeCount = recipeIds.size,
                    sampleRecipeIds = recipeIds,
                    contrastOnBlack = contrastRatio(c.color, Color.Black),
                    contrastOnWhite = contrastRatio(c.color, Color.White)
                )
            }
            .sortedWith(
                compareByDescending<SanzoPartnerSuggestion> { it.sharedRecipeCount }
                    .thenBy { it.color.index }
            )

        return MetroColorPairingReport(
            seedHex = toHex(seedColor),
            anchor = anchor,
            nearbyMatches = matches,
            recipes = combinedRecipes,
            rankedPartners = rankedPartners
        )
    }

    fun suggestPairingsForHex(hex: String, maxRecipes: Int = 24): MetroColorPairingReport? {
        val c = parseHex(hex) ?: return null
        return suggestPairings(c, maxRecipes)
    }

    /**
     * Converts a Sanzo Wada Duo/Trio/Quartet recipe into a complete [MetroColorScheme],
     * assigning colors across canvas background (optional), elevated surfaces/AppBar,
     * primary accent, and secondary accent while preserving readable foreground contrast.
     */
    fun buildRecipeTheme(
        recipe: SanzoCombination,
        useRecipeBackground: Boolean,
        polarity: MetroPolarity,
        preferredAnchor: SanzoColor? = null
    ): MetroRecipeTheme {
        val swatches = recipe.colors
        if (!useRecipeBackground) {
            val baseBg = if (polarity == MetroPolarity.Dark) Color.Black else Color.White
            val accentSwatch = preferredAnchor?.takeIf { it in swatches }
                ?: swatches.maxByOrNull { contrastRatio(it.color, baseBg) }
                ?: swatches.first()
            val others = swatches.filter { it.index != accentSwatch.index }
            val secondarySwatch = others.maxByOrNull { contrastRatio(it.color, baseBg) } ?: accentSwatch

            val scheme = when (polarity) {
                MetroPolarity.Dark -> MetroColorScheme.dark(
                    accentColor = accentSwatch.color,
                    secondaryAccent = secondarySwatch.color
                )
                MetroPolarity.Light -> MetroColorScheme.light(
                    accentColor = accentSwatch.color,
                    secondaryAccent = secondarySwatch.color
                )
            }
            return MetroRecipeTheme(
                recipe = recipe,
                canvasColorName = if (polarity == MetroPolarity.Dark) "oled black" else "paper white",
                accentColorName = accentSwatch.name.lowercase(),
                secondaryColorName = secondarySwatch.name.lowercase(),
                colorScheme = scheme
            )
        }

        // Colorize the app background using the recipe's deepest (Dark) or lightest (Light) color
        val sortedByLum = swatches.sortedBy { it.color.luminance() }
        val canvasSwatch = if (polarity == MetroPolarity.Dark) sortedByLum.first() else sortedByLum.last()
        val bg = canvasSwatch.color
        val canvasIsLight = bg.luminance() > 0.42f
        val effectivePolarity = if (canvasIsLight) MetroPolarity.Light else MetroPolarity.Dark

        val fg = if (canvasIsLight) Color(0xFF0A0A0A) else Color(0xFFFDFDFD)
        val fgSecondary = fg.copy(alpha = 0.74f)
        val fgMuted = fg.copy(alpha = 0.48f)

        val remaining = swatches.filter { it.index != canvasSwatch.index }
        val accentSwatch = remaining.maxByOrNull { contrastRatio(it.color, bg) } ?: canvasSwatch
        val secondarySwatch = remaining
            .filter { it.index != accentSwatch.index }
            .maxByOrNull { contrastRatio(it.color, bg) }
            ?: accentSwatch
        val surfaceTintTarget = remaining.lastOrNull()?.color ?: if (canvasIsLight) Color.Black else Color.White

        val surface = lerp(bg, if (canvasIsLight) Color.Black else Color.White, 0.08f)
        val elevated = lerp(bg, surfaceTintTarget, 0.20f)
        val appBarBg = lerp(bg, if (canvasIsLight) Color.Black else Color.Black, 0.24f)

        val scheme = MetroColorScheme(
            polarity = effectivePolarity,
            background = bg,
            surface = surface,
            surfaceElevated = elevated,
            appBarBackground = appBarBg,
            foreground = fg,
            foregroundSecondary = fgSecondary,
            foregroundMuted = fgMuted,
            chromeBorder = fg,
            subtleDivider = fg.copy(alpha = 0.22f),
            inputBackground = surface,
            accent = accentSwatch.color,
            onAccent = accentSwatch.onColor,
            secondaryAccent = secondarySwatch.color,
            onSecondaryAccent = secondarySwatch.onColor,
            scrim = bg.copy(alpha = 0.84f),
            isRecipeCanvas = true
        )

        return MetroRecipeTheme(
            recipe = recipe,
            canvasColorName = canvasSwatch.name.lowercase(),
            accentColorName = accentSwatch.name.lowercase(),
            secondaryColorName = secondarySwatch.name.lowercase(),
            colorScheme = scheme
        )
    }

    private fun srgbChannelToLinear(v: Float): Double {
        return if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun rgbToLab(c: Color): DoubleArray {
        val r = srgbChannelToLinear(c.red)
        val g = srgbChannelToLinear(c.green)
        val b = srgbChannelToLinear(c.blue)

        // sRGB to XYZ (D65)
        val x = (r * 0.4124564 + g * 0.3575761 + b * 0.1804375) / 0.95047
        val y = (r * 0.2126729 + g * 0.7151522 + b * 0.0721750) / 1.00000
        val z = (r * 0.0193339 + g * 0.1191920 + b * 0.9503041) / 1.08883

        fun f(t: Double): Double =
            if (t > 0.008856) cbrt(t) else (7.787 * t) + (16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)

        val l = 116.0 * fy - 16.0
        val a = 500.0 * (fx - fy)
        val bLab = 200.0 * (fy - fz)
        return doubleArrayOf(l, a, bLab)
    }

    private fun labDistance(a: DoubleArray, b: DoubleArray): Float {
        val dl = a[0] - b[0]
        val da = a[1] - b[1]
        val db = a[2] - b[2]
        return sqrt(dl * dl + da * da + db * db).toFloat()
    }
}
