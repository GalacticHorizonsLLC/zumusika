package com.galactichorizons.zumusika.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.metroui.color.MetroColorAdvisor
import com.metroui.color.SanzoWadaCatalog
import com.metroui.theme.MetroAccent
import com.metroui.theme.MetroColorScheme
import com.metroui.theme.MetroPolarity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import kotlin.math.abs

/**
 * Computes a deterministic daily index in 0 until [poolSize] so "fun mode" rotates
 * cleanly across the 24 suggested color combos once per calendar day.
 */
fun dailyColorComboIndex(poolSize: Int = 24, calendar: Calendar = Calendar.getInstance()): Int {
    if (poolSize <= 0) return 0
    val dayKey = calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR)
    var h = dayKey * 1103515245 + 12345
    h = h xor (h ushr 16)
    return abs(h) % poolSize
}

@Immutable
data class ZuneThemeSettings(
    val polarity: MetroPolarity = MetroPolarity.Dark,
    val accent: MetroAccent = MetroAccent.Magenta,
    val customAccentArgb: Int? = null,
    val sanzoRecipeIndex: Int? = null,
    val useRecipeBackground: Boolean = false,
    val funMode: Boolean = false,
    val showAlbumArtBackground: Boolean = false,
    val startOnPins: Boolean = false,
    val showExternalMediaInMiniPlayer: Boolean = false,
    val showEqualizerOnHome: Boolean = true,
    val showDiscoverOnHome: Boolean = false,
    val pinnedBarCentered: Boolean = false
) {
    fun effectiveSanzoRecipeIndex(): Int? {
        if (useRecipeBackground && funMode) {
            return dailyColorComboIndex(minOf(24, SanzoWadaCatalog.combinations.size))
        }
        return sanzoRecipeIndex
    }

    fun toColorScheme(): MetroColorScheme {
        val recipeIdx = effectiveSanzoRecipeIndex()
        if (recipeIdx != null) {
            val recipe = SanzoWadaCatalog.combinations.getOrNull(recipeIdx)
            if (recipe != null) {
                return MetroColorAdvisor.buildRecipeTheme(
                    recipe = recipe,
                    useRecipeBackground = useRecipeBackground,
                    polarity = polarity
                ).colorScheme
            }
        }
        val base = when (polarity) {
            MetroPolarity.Dark -> MetroColorScheme.dark(accent)
            MetroPolarity.Light -> MetroColorScheme.light(accent)
        }
        val customArgb = customAccentArgb
        if (customArgb != null) {
            val customColor = Color(customArgb)
            val lum = 0.299f * customColor.red + 0.587f * customColor.green + 0.114f * customColor.blue
            return base.copy(
                accent = customColor,
                onAccent = if (lum > 0.62f) Color.Black else Color.White
            )
        }
        return base
    }
}

class ZuneThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("zumusika_theme", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ZuneThemeSettings> = _settings.asStateFlow()

    private fun load(): ZuneThemeSettings {
        val isLight = prefs.getBoolean("light_polarity", false)
        val accentName = prefs.getString("accent_name", MetroAccent.Magenta.name)
        val accent = MetroAccent.entries.firstOrNull { it.name == accentName } ?: MetroAccent.Magenta
        val rawCustomAccent = prefs.getInt("custom_accent_argb", 0)
        val hasCustomAccent = prefs.getBoolean("has_custom_accent", false)
        val rawRecipe = prefs.getInt("sanzo_recipe_idx", -1)
        val useRecipeBg = prefs.getBoolean("use_recipe_bg", false)
        val funMode = prefs.getBoolean("fun_mode", false)
        val showArtBg = prefs.getBoolean("show_album_art_bg", false)
        val startPins = prefs.getBoolean("start_on_pins", false)
        val showExtMini = prefs.getBoolean("show_external_media_mini", false)
        val showEqHome = prefs.getBoolean("show_eq_home", true)
        val showDiscoverHome = prefs.getBoolean("show_discover_home", false)
        val pinnedCentered = prefs.getBoolean("pinned_bar_centered", false)
        return ZuneThemeSettings(
            polarity = if (isLight) MetroPolarity.Light else MetroPolarity.Dark,
            accent = accent,
            customAccentArgb = if (hasCustomAccent) rawCustomAccent else null,
            sanzoRecipeIndex = rawRecipe.takeIf { it >= 0 },
            useRecipeBackground = useRecipeBg,
            funMode = funMode,
            showAlbumArtBackground = showArtBg,
            startOnPins = startPins,
            showExternalMediaInMiniPlayer = showExtMini,
            showEqualizerOnHome = showEqHome,
            showDiscoverOnHome = showDiscoverHome,
            pinnedBarCentered = pinnedCentered
        )
    }

    fun setPolarity(polarity: MetroPolarity) {
        prefs.edit().putBoolean("light_polarity", polarity == MetroPolarity.Light).apply()
        _settings.value = _settings.value.copy(polarity = polarity)
    }

    fun setAccent(accent: MetroAccent) {
        prefs.edit()
            .putString("accent_name", accent.name)
            .putBoolean("has_custom_accent", false)
            .putInt("sanzo_recipe_idx", -1)
            .putBoolean("fun_mode", false)
            .apply()
        _settings.value = _settings.value.copy(
            accent = accent,
            customAccentArgb = null,
            sanzoRecipeIndex = null,
            funMode = false
        )
    }

    fun setCustomAccent(argb: Int) {
        prefs.edit()
            .putBoolean("has_custom_accent", true)
            .putInt("custom_accent_argb", argb)
            .putInt("sanzo_recipe_idx", -1)
            .putBoolean("fun_mode", false)
            .apply()
        _settings.value = _settings.value.copy(
            customAccentArgb = argb,
            sanzoRecipeIndex = null,
            funMode = false
        )
    }

    fun setSanzoRecipe(index: Int?, useBackground: Boolean = _settings.value.useRecipeBackground) {
        val nextFunMode = if (useBackground) _settings.value.funMode else false
        prefs.edit()
            .putInt("sanzo_recipe_idx", index ?: -1)
            .putBoolean("use_recipe_bg", useBackground)
            .putBoolean("fun_mode", nextFunMode)
            .apply()
        _settings.value = _settings.value.copy(
            sanzoRecipeIndex = index,
            useRecipeBackground = useBackground,
            funMode = nextFunMode
        )
    }

    fun setFunMode(enabled: Boolean) {
        val active = enabled && _settings.value.useRecipeBackground
        prefs.edit().putBoolean("fun_mode", active).apply()
        _settings.value = _settings.value.copy(funMode = active)
    }

    fun setShowAlbumArtBackground(enabled: Boolean) {
        prefs.edit().putBoolean("show_album_art_bg", enabled).apply()
        _settings.value = _settings.value.copy(showAlbumArtBackground = enabled)
    }

    fun setStartOnPins(enabled: Boolean) {
        prefs.edit().putBoolean("start_on_pins", enabled).apply()
        _settings.value = _settings.value.copy(startOnPins = enabled)
    }

    fun setShowExternalMediaInMiniPlayer(enabled: Boolean) {
        prefs.edit().putBoolean("show_external_media_mini", enabled).apply()
        _settings.value = _settings.value.copy(showExternalMediaInMiniPlayer = enabled)
    }

    fun setShowEqualizerOnHome(enabled: Boolean) {
        prefs.edit().putBoolean("show_eq_home", enabled).apply()
        _settings.value = _settings.value.copy(showEqualizerOnHome = enabled)
    }

    fun setShowDiscoverOnHome(enabled: Boolean) {
        prefs.edit().putBoolean("show_discover_home", enabled).apply()
        _settings.value = _settings.value.copy(showDiscoverOnHome = enabled)
    }

    fun setPinnedBarCentered(centered: Boolean) {
        prefs.edit().putBoolean("pinned_bar_centered", centered).apply()
        _settings.value = _settings.value.copy(pinnedBarCentered = centered)
    }
}
