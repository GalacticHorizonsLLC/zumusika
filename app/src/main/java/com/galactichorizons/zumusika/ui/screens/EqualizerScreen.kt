package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metroui.components.MetroPageHeader
import com.metroui.components.MetroSlider
import com.metroui.components.MetroText
import com.metroui.components.MetroToggleSwitch
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.music.audio.AudioEffectsState
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState

@Composable
fun EqualizerScreen(
    effects: AudioEffectsState,
    bottomPadding: Dp,
    onToggleEnabled: (Boolean) -> Unit,
    onSetBandLevel: (Int, Int) -> Unit,
    onApplyPreset: (Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetLoudness: (Int) -> Unit
) {
    val colors = MetroTheme.colors
    LazyColumn(
        contentPadding = PaddingValues(
            start = MetroTheme.metrics.screenHorizontalPadding,
            end = MetroTheme.metrics.screenHorizontalPadding,
            bottom = bottomPadding + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "AUDIO FX",
                title = "equalizer",
                continuumKey = "hub_eq"
            )
            MetroToggleSwitch(
                checked = effects.enabled,
                onCheckedChange = onToggleEnabled,
                label = "enable audio effects"
            )
        }

        if (!effects.available) {
            item {
                ZuneEmptyState(
                    eyebrow = "WAITING FOR AUDIO SESSION",
                    message = "start playing any song or podcast episode to attach the hardware 5-band equalizer, bass boost, and loudness enhancer."
                )
            }
            return@LazyColumn
        }

        if (effects.presets.isNotEmpty()) {
            item {
                MetroText(
                    text = "PRESETS",
                    style = MetroTheme.typography.eyebrow,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(effects.presets) { idx, name ->
                        val active = idx == effects.selectedPresetIndex
                        MetroText(
                            text = name.lowercase(),
                            style = MetroTheme.typography.caption,
                            color = if (active) colors.onAccent else colors.foreground,
                            modifier = Modifier
                                .background(if (active) colors.accent else colors.surfaceElevated)
                                .clickable { onApplyPreset(idx) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            MetroText(
                text = "FREQUENCY BANDS",
                style = MetroTheme.typography.eyebrow,
                color = colors.accent
            )
        }

        itemsIndexed(effects.bands, key = { _, b -> b.index }) { _, band ->
            val label = if (band.centerFreqHz >= 1000) "${band.centerFreqHz / 1000} kHz" else "${band.centerFreqHz} Hz"
            val db = "%.1f dB".format(band.levelMb / 100f)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetroText(text = label, style = MetroTheme.typography.body, color = colors.foreground)
                    MetroText(text = db, style = MetroTheme.typography.caption, color = colors.foregroundSecondary)
                }
                MetroSlider(
                    value = band.levelMb.toFloat(),
                    valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                    enabled = effects.enabled,
                    onValueChange = { onSetBandLevel(band.index, it.toInt()) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            MetroText(
                text = "ENHANCEMENT",
                style = MetroTheme.typography.eyebrow,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetroText(
                text = "bass boost · ${(effects.bassBoostStrength / 10)}%",
                style = MetroTheme.typography.body,
                color = colors.foreground
            )
            MetroSlider(
                value = effects.bassBoostStrength.toFloat(),
                valueRange = 0f..1000f,
                enabled = effects.enabled,
                onValueChange = { onSetBassBoost(it.toInt()) }
            )
            MetroText(
                text = "virtualizer · ${(effects.virtualizerStrength / 10)}%",
                style = MetroTheme.typography.body,
                color = colors.foreground
            )
            MetroSlider(
                value = effects.virtualizerStrength.toFloat(),
                valueRange = 0f..1000f,
                enabled = effects.enabled,
                onValueChange = { onSetVirtualizer(it.toInt()) }
            )
            MetroText(
                text = "loudness gain · +${effects.loudnessGainMb / 100} dB",
                style = MetroTheme.typography.body,
                color = colors.foreground
            )
            MetroSlider(
                value = effects.loudnessGainMb.toFloat(),
                valueRange = 0f..1500f,
                enabled = effects.enabled,
                onValueChange = { onSetLoudness(it.toInt()) }
            )
        }
    }
}
