package com.galactichorizons.zumusika.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.galactichorizons.zumusika.BuildConfig
import com.galactichorizons.zumusika.R
import com.metroui.color.SanzoWadaCatalog
import com.metroui.components.MetroButton
import com.metroui.components.MetroPivotItem
import com.metroui.components.MetroSlider
import com.metroui.components.MetroText
import com.metroui.components.MetroTextField
import com.metroui.components.MetroToggleSwitch
import com.metroui.theme.MetroAccent
import com.metroui.theme.MetroPolarity
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.playback.PlaybackReliabilityStatus
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import com.galactichorizons.zumusika.ui.components.ZuneModalOverlay
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.ZunePivot
import com.galactichorizons.zumusika.ui.components.ZuneSheetActionButton
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal
import com.galactichorizons.zumusika.ui.components.formatBytes
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.galactichorizons.zumusika.ui.theme.ZuneThemeSettings
import kotlinx.coroutines.launch

@Composable
fun SettingsPivotScreen(
    reliability: PlaybackReliabilityStatus,
    themeSettings: ZuneThemeSettings,
    skipBackSecs: Int,
    skipForwardSecs: Int,
    intelligentResumeRewind: Boolean,
    duckOnNotifications: Boolean,
    defaultTrimSilence: TrimSilenceMode,
    minSongDurationSec: Int,
    hiddenSongsCount: Int = 0,
    podcastStorageBytes: Long,
    bottomPadding: Dp,
    onSetPolarity: (MetroPolarity) -> Unit,
    onSetAccent: (MetroAccent) -> Unit,
    onSetCustomAccent: (Int) -> Unit = {},
    onSetSanzoRecipe: (Int?, Boolean) -> Unit,
    onSetFunMode: (Boolean) -> Unit = {},
    onSetShowAlbumArtBackground: (Boolean) -> Unit = {},
    onSetStartOnPins: (Boolean) -> Unit = {},
    onSetShowEqualizerOnHome: (Boolean) -> Unit = {},
    onSetShowDiscoverOnHome: (Boolean) -> Unit = {},
    onSetPinnedBarCentered: (Boolean) -> Unit = {},
    onSetShowExternalMediaInMiniPlayer: (Boolean) -> Unit = {},
    hasNotificationAccess: Boolean = false,
    onOpenNotificationAccessSettings: () -> Unit = {},
    onSetSkipBackSecs: (Int) -> Unit,
    onSetSkipForwardSecs: (Int) -> Unit,
    onSetIntelligentResume: (Boolean) -> Unit,
    onSetDuckOnNotifications: (Boolean) -> Unit,
    onSetDefaultTrimSilence: (TrimSilenceMode) -> Unit,
    onSetMinSongDurationSec: (Int) -> Unit,
    onRescanMusic: () -> Unit,
    onOpenHiddenSongs: () -> Unit = {},
    onPickPreferencesExportFile: () -> Unit = {},
    onPickPreferencesImportFile: () -> Unit = {},
    preferencesBackupStatus: String? = null,
    onExportOpml: suspend () -> String,
    onImportOpml: suspend (String) -> Int,
    onPickOpmlImportFile: () -> Unit = {},
    onPickOpmlExportFile: () -> Unit = {},
    opmlImportStatus: String? = null,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MetroTheme.colors
    var opmlDialogOpen by remember { mutableStateOf(false) }
    var opmlText by remember { mutableStateOf("") }
    var opmlStatus by remember { mutableStateOf<String?>(null) }
    var licenseViewerTitle by remember { mutableStateOf<String?>(null) }
    var licenseViewerAsset by remember { mutableStateOf<String?>(null) }
    var showNotifAccessDisclosure by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var pickerHue by remember { mutableFloatStateOf(330f) }
    var pickerSat by remember { mutableFloatStateOf(1f) }
    var pickerVal by remember { mutableFloatStateOf(1f) }
    val pickerColor = remember(pickerHue, pickerSat, pickerVal) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(pickerHue, pickerSat, pickerVal)))
    }
    val licenseViewerText = remember(licenseViewerAsset) {
        val asset = licenseViewerAsset ?: return@remember ""
        runCatching {
            context.assets.open("licenses/$asset").bufferedReader().use { it.readText() }
        }.getOrDefault("license text unavailable.")
    }

    val panels = listOf(
        MetroPivotItem(id = "playback", header = "playback") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroText(
                        text = "LONG-PAUSE RELIABILITY GUARD",
                        style = MetroTheme.typography.eyebrow,
                        color = ZunePalette.Orange
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(14.dp)
                    ) {
                        StatusLine("media3 session connected", reliability.sessionConnected)
                        StatusLine("notifications allowed", reliability.notificationsGranted)
                        StatusLine("unrestricted battery mode", reliability.ignoringBatteryOptimizations)
                        MetroText(
                            text = "saved queue: ${reliability.savedQueueCount} items · position ${formatDurationMs(reliability.savedPositionMs)}",
                            style = MetroTheme.typography.caption,
                            color = colors.foregroundSecondary
                        )
                        MetroText(
                            text = "cold-start/stream auto-recoveries: ${reliability.resumeRecoveryCount}",
                            style = MetroTheme.typography.caption,
                            color = colors.foregroundSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!reliability.ignoringBatteryOptimizations) {
                            MetroButton(
                                text = "allow unrestricted battery",
                                accentFilled = true,
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    }.onFailure {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                    }
                                }
                            )
                        }
                        if (!reliability.notificationsGranted) {
                            MetroButton(
                                text = "enable notifications",
                                onClick = onRequestNotificationPermission
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MetroText(
                        text = "zumusika never stops its playback service on pause, holds a short wake lock on earbud resume, skips multi-tap delay while paused, and restores your exact queue and millisecond position via MediaLibraryService.onPlaybackResumption().",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundMuted
                    )
                }

                item {
                    MetroText(
                        text = "EXTERNAL MEDIA APPS",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    MetroToggleSwitch(
                        checked = themeSettings.showExternalMediaInMiniPlayer,
                        onCheckedChange = { enable ->
                            if (enable && !hasNotificationAccess) {
                                showNotifAccessDisclosure = true
                            } else {
                                onSetShowExternalMediaInMiniPlayer(enable)
                            }
                        },
                        label = "show media playing from other apps in zumusika's 'now playing' bar"
                    )
                    if (themeSettings.showExternalMediaInMiniPlayer && !hasNotificationAccess) {
                        Spacer(modifier = Modifier.height(6.dp))
                        MetroButton(
                            text = "grant notification access",
                            onClick = onOpenNotificationAccessSettings
                        )
                    }
                }

                item {
                    MetroText(
                        text = "PODCAST CONTROLS",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    MetroToggleSwitch(
                        checked = intelligentResumeRewind,
                        onCheckedChange = onSetIntelligentResume,
                        label = "rewind 3s after long pause"
                    )
                    MetroToggleSwitch(
                        checked = duckOnNotifications,
                        onCheckedChange = onSetDuckOnNotifications,
                        label = "duck volume for notifications"
                    )
                    MetroText(
                        text = "skip back · ${skipBackSecs}s",
                        style = MetroTheme.typography.body,
                        color = colors.foreground
                    )
                    MetroSlider(
                        value = skipBackSecs.toFloat(),
                        valueRange = 5f..60f,
                        onValueChange = { onSetSkipBackSecs(it.toInt()) }
                    )
                    MetroText(
                        text = "skip forward · ${skipForwardSecs}s",
                        style = MetroTheme.typography.body,
                        color = colors.foreground
                    )
                    MetroSlider(
                        value = skipForwardSecs.toFloat(),
                        valueRange = 10f..120f,
                        onValueChange = { onSetSkipForwardSecs(it.toInt()) }
                    )
                    MetroText(
                        text = "DEFAULT TRIM SILENCE",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrimSilenceMode.entries.forEach { mode ->
                            val sel = mode == defaultTrimSilence
                            MetroText(
                                text = mode.label,
                                style = MetroTheme.typography.caption,
                                color = if (sel) colors.onAccent else colors.foreground,
                                modifier = Modifier
                                    .background(if (sel) ZunePalette.Orange else colors.surfaceElevated)
                                    .clickable { onSetDefaultTrimSilence(mode) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        },
        MetroPivotItem(id = "interface", header = "interface") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroText(
                        text = "HOME & BROWSING",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroToggleSwitch(
                        checked = themeSettings.showAlbumArtBackground,
                        onCheckedChange = onSetShowAlbumArtBackground,
                        label = "show album artwork when browsing"
                    )
                    MetroToggleSwitch(
                        checked = themeSettings.startOnPins,
                        onCheckedChange = onSetStartOnPins,
                        label = "show 'pins' as first view when opening app"
                    )
                    MetroToggleSwitch(
                        checked = themeSettings.showEqualizerOnHome,
                        onCheckedChange = onSetShowEqualizerOnHome,
                        label = "show equalizer on main screen"
                    )
                    MetroToggleSwitch(
                        checked = themeSettings.showDiscoverOnHome,
                        onCheckedChange = onSetShowDiscoverOnHome,
                        label = "show discover on main screen"
                    )
                }
                item {
                    MetroText(
                        text = "PINNED BAR LAYOUT",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = "choose how pinned items (up to 6) align below 'now playing' on the home screen.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "left to right",
                            accentFilled = !themeSettings.pinnedBarCentered,
                            onClick = { onSetPinnedBarCentered(false) }
                        )
                        MetroButton(
                            text = "centered",
                            accentFilled = themeSettings.pinnedBarCentered,
                            onClick = { onSetPinnedBarCentered(true) }
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "appearance", header = "theme") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroText(
                        text = "POLARITY",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "dark (#000000)",
                            accentFilled = themeSettings.polarity == MetroPolarity.Dark,
                            onClick = { onSetPolarity(MetroPolarity.Dark) }
                        )
                        MetroButton(
                            text = "light (#ffffff)",
                            accentFilled = themeSettings.polarity == MetroPolarity.Light,
                            onClick = { onSetPolarity(MetroPolarity.Light) }
                        )
                    }
                }

                item {
                    MetroText(
                        text = "DEFAULT ACCENT COLORS",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val accentItems = MetroAccent.entries
                    val rows = (accentItems.map<MetroAccent, MetroAccent?> { it } + listOf(null)).chunked(5)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { accent ->
                                    if (accent != null) {
                                        val selected = themeSettings.sanzoRecipeIndex == null &&
                                            themeSettings.customAccentArgb == null &&
                                            themeSettings.accent == accent
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(accent.color)
                                                .then(
                                                    if (selected) Modifier.border(3.dp, colors.foreground) else Modifier
                                                )
                                                .clickable { onSetAccent(accent) }
                                        )
                                    } else {
                                        // 21st square: opens MetroUI custom color picker
                                        val customSelected = themeSettings.customAccentArgb != null && themeSettings.sanzoRecipeIndex == null
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(
                                                    if (customSelected && themeSettings.customAccentArgb != null) {
                                                        Brush.linearGradient(
                                                            listOf(
                                                                Color(themeSettings.customAccentArgb),
                                                                Color(themeSettings.customAccentArgb)
                                                            )
                                                        )
                                                    } else {
                                                        Brush.sweepGradient(
                                                            listOf(
                                                                Color.Red,
                                                                Color.Yellow,
                                                                Color.Green,
                                                                Color.Cyan,
                                                                Color.Blue,
                                                                Color.Magenta,
                                                                Color.Red
                                                            )
                                                        )
                                                    }
                                                )
                                                .border(
                                                    if (customSelected) 3.dp else 1.5.dp,
                                                    colors.foreground
                                                )
                                                .clickable {
                                                    val seed = themeSettings.customAccentArgb ?: colors.accent.toArgb()
                                                    val hsv = FloatArray(3)
                                                    android.graphics.Color.colorToHSV(seed, hsv)
                                                    pickerHue = hsv[0]
                                                    pickerSat = hsv[1]
                                                    pickerVal = hsv[2].coerceAtLeast(0.2f)
                                                    showColorPicker = true
                                                }
                                        ) {
                                            MetroText(
                                                text = "+",
                                                style = MetroTheme.typography.listTitle,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    MetroText(
                        text = "SUGGESTED COLOR COMBOS",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroToggleSwitch(
                        checked = themeSettings.useRecipeBackground,
                        onCheckedChange = { onSetSanzoRecipe(themeSettings.sanzoRecipeIndex ?: 0, it) },
                        label = "colorize canvas background"
                    )
                    MetroToggleSwitch(
                        checked = themeSettings.funMode,
                        enabled = themeSettings.useRecipeBackground,
                        onCheckedChange = onSetFunMode,
                        label = "fun mode"
                    )
                    MetroText(
                        text = "randomly change zumusika's color combos every day",
                        style = MetroTheme.typography.caption,
                        color = if (themeSettings.useRecipeBackground) colors.foregroundSecondary else colors.foregroundMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val effectiveIdx = themeSettings.effectiveSanzoRecipeIndex()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(SanzoWadaCatalog.combinations.take(24)) { idx, combo ->
                            val selected = effectiveIdx == idx
                            Column(
                                modifier = Modifier
                                    .width(88.dp)
                                    .background(colors.surface)
                                    .then(if (selected) Modifier.border(2.dp, colors.foreground) else Modifier)
                                    .clickable { onSetSanzoRecipe(idx, themeSettings.useRecipeBackground) }
                                    .padding(6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                                    combo.colors.forEach { swatch ->
                                        Box(modifier = Modifier.weight(1f).fillMaxSize().background(swatch.color))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                MetroText(
                                    text = "#${combo.id}",
                                    style = MetroTheme.typography.caption,
                                    color = colors.foregroundSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        MetroPivotItem(id = "library", header = "library") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroText(
                        text = "MUSIC SCANNER (RETROMUSIC ENGINE)",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = "ignore tracks shorter than ${minSongDurationSec}s",
                        style = MetroTheme.typography.body,
                        color = colors.foreground
                    )
                    MetroSlider(
                        value = minSongDurationSec.toFloat(),
                        valueRange = 0f..180f,
                        onValueChange = { onSetMinSongDurationSec(it.toInt()) }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(text = "rescan music library", accentFilled = true, onClick = onRescanMusic)
                        MetroButton(text = "hidden songs ($hiddenSongsCount)", onClick = onOpenHiddenSongs)
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroText(
                        text = "ZUMUSIKA PREFERENCES BACKUP",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = "backs up audiobooks+narration flags, hidden songs, podcast listened/un-listened status (for already-imported shows), favorites, playlists, and listening history.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "export zumusika preferences",
                            accentFilled = true,
                            onClick = onPickPreferencesExportFile
                        )
                        MetroButton(
                            text = "import zumusika preferences",
                            onClick = onPickPreferencesImportFile
                        )
                    }
                    preferencesBackupStatus?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        MetroText(
                            text = msg,
                            style = MetroTheme.typography.caption,
                            color = colors.accent
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroText(
                        text = "PODCAST STORAGE & OPML",
                        style = MetroTheme.typography.eyebrow,
                        color = ZunePalette.Orange
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = "offline episodes: ${formatBytes(podcastStorageBytes)}",
                        style = MetroTheme.typography.body,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MetroText(
                        text = "import subscriptions from pocket casts, antennapod, overcast, or any opml export file.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "import opml file",
                            accentFilled = true,
                            onClick = onPickOpmlImportFile
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetroButton(
                                text = "save opml file",
                                onClick = onPickOpmlExportFile
                            )
                            MetroButton(
                                text = "paste / copy xml",
                                onClick = {
                                    scope.launch {
                                        opmlText = onExportOpml()
                                        opmlStatus = "exported ${opmlText.lines().count { it.contains("xmlUrl") }} shows"
                                        opmlDialogOpen = true
                                    }
                                }
                            )
                        }
                    }
                    opmlImportStatus?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        MetroText(
                            text = msg,
                            style = MetroTheme.typography.caption,
                            color = colors.accent
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "about", header = "about") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                            contentDescription = "zumusika app icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .background(Color.White)
                                .border(1.dp, colors.subtleDivider)
                        )
                        MetroText(
                            text = "zumusika",
                            style = MetroTheme.typography.pageTitle,
                            color = colors.foreground
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = "version ${BuildConfig.VERSION_NAME}",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MetroText(
                        text = "DESIGNED BY GALACTIC HORIZONS LLC",
                        style = MetroTheme.typography.eyebrow,
                        color = ZunePalette.HotPink
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroText(
                        text = "a unified music and podcast player inspired by retro devices and software, built with Selawik typography and a zero-drop Media3 playback engine.",
                        style = MetroTheme.typography.body,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MetroButton(
                        text = "open-sourced on github",
                        accentFilled = true,
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/GalacticHorizonsLLC/zumusika")
                                )
                                context.startActivity(intent)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    MetroText(
                        text = "LICENSE & SOURCE CODE",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    MetroText(
                        text = "zumusika is free software licensed and distributed under the GNU General Public License v3.0 (GPLv3). The complete corresponding source code is available at https://github.com/GalacticHorizonsLLC/zumusika. This program is distributed in the hope that it will be useful, WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroText(
                        text = "OPEN SOURCE ATTRIBUTION",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    MetroText(
                        text = "• RetroMusicPlayer (https://github.com/RetroMusicPlayer/RetroMusicPlayer) — Copyright (c) 2019 Hemanth Savarala and contributors. Licensed under GNU General Public License v3.0 (GPLv3). Adapted for local music MediaStore repositories, album/artist/genre/folder scanning, and smart playlists.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                    MetroText(
                        text = "• Pocket Casts Android (https://github.com/Automattic/pocket-casts-android) — Copyright Automattic Inc. and contributors. Licensed under Mozilla Public License Version 2.0 (MPL-2.0), combined into this GPLv3 Larger Work pursuant to MPL-2.0 Section 3.3. Adapted for ShiftyTrimSilenceProcessor, AudioNoisyManager, MediaButtonEventHandler, FocusManager, and Media3 MediaLibraryService resumption patterns. zumusika is not affiliated with or endorsed by Automattic or Pocket Casts.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZuneSheetActionButton(
                            text = "view full gplv3 license text",
                            onClick = {
                                licenseViewerTitle = "gnu gpl v3.0"
                                licenseViewerAsset = "GPLv3.txt"
                            }
                        )
                        ZuneSheetActionButton(
                            text = "view full mpl-2.0 license text",
                            onClick = {
                                licenseViewerTitle = "mozilla public license 2.0"
                                licenseViewerAsset = "MPL-2.0.txt"
                            }
                        )
                    }
                }
            }
        }
    )

    ZunePivot(eyebrow = "SETTINGS", items = panels)

    ZuneSlidingModal(visible = opmlDialogOpen, title = "opml import / export", onDismiss = { opmlDialogOpen = false }) {
        opmlStatus?.let {
            MetroText(text = it, style = MetroTheme.typography.caption, color = colors.accent)
            Spacer(modifier = Modifier.height(8.dp))
        }
        MetroTextField(
            value = opmlText,
            onValueChange = { opmlText = it },
            label = "opml xml",
            singleLine = false,
            modifier = Modifier.height(180.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZuneSheetActionButton(
                text = "import pasted xml",
                accentFilled = true,
                onClick = {
                    scope.launch {
                        val count = onImportOpml(opmlText)
                        opmlStatus = "imported $count subscriptions"
                    }
                }
            )
            ZuneSheetActionButton(text = "close", onClick = { opmlDialogOpen = false })
        }
    }

    ZuneSlidingModal(
        visible = showNotifAccessDisclosure,
        title = "notification access",
        onDismiss = { showNotifAccessDisclosure = false }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetroText(
                text = "to show and control media playing in Spotify, YouTube Music, Apple Music, or other apps inside zumusika's 'now playing' bar, Android requires Notification Access.",
                style = MetroTheme.typography.body,
                color = colors.foregroundSecondary
            )
            MetroText(
                text = "zumusika only uses this permission for active media session info (title, artist, artwork, and play/pause/skip controls). It never reads or stores personal notifications or messages.",
                style = MetroTheme.typography.caption,
                color = colors.foregroundMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            ZuneSheetActionButton(
                text = "enable & open settings",
                accentFilled = true,
                onClick = {
                    onSetShowExternalMediaInMiniPlayer(true)
                    showNotifAccessDisclosure = false
                    onOpenNotificationAccessSettings()
                }
            )
            ZuneSheetActionButton(
                text = "cancel",
                onClick = { showNotifAccessDisclosure = false }
            )
        }
    }

    ZuneSlidingModal(
        visible = showColorPicker,
        title = "custom accent color",
        onDismiss = { showColorPicker = false }
    ) {
        val hex = String.format("#%06X", 0xFFFFFF and pickerColor.toArgb())
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(pickerColor)
                        .border(2.dp, colors.foreground)
                )
                Column {
                    MetroText(text = hex, style = MetroTheme.typography.listTitle, color = colors.foreground)
                    MetroText(
                        text = "adjust sliders to pick your accent",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                }
            }
            MetroText(text = "hue · ${pickerHue.toInt()}°", style = MetroTheme.typography.caption, color = colors.foregroundSecondary)
            MetroSlider(value = pickerHue, valueRange = 0f..360f, onValueChange = { pickerHue = it })
            MetroText(text = "saturation · ${(pickerSat * 100).toInt()}%", style = MetroTheme.typography.caption, color = colors.foregroundSecondary)
            MetroSlider(value = pickerSat, valueRange = 0f..1f, onValueChange = { pickerSat = it })
            MetroText(text = "brightness · ${(pickerVal * 100).toInt()}%", style = MetroTheme.typography.caption, color = colors.foregroundSecondary)
            MetroSlider(value = pickerVal, valueRange = 0.2f..1f, onValueChange = { pickerVal = it })
            Spacer(modifier = Modifier.height(4.dp))
            ZuneSheetActionButton(
                text = "apply color",
                accentFilled = true,
                onClick = {
                    onSetCustomAccent(pickerColor.toArgb())
                    showColorPicker = false
                }
            )
            ZuneSheetActionButton(text = "cancel", onClick = { showColorPicker = false })
        }
    }

    ZuneSlidingModal(
        visible = licenseViewerAsset != null,
        title = licenseViewerTitle ?: "license",
        onDismiss = { licenseViewerAsset = null }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .verticalScroll(rememberScrollState())
        ) {
            MetroText(
                text = licenseViewerText,
                style = MetroTheme.typography.caption,
                color = colors.foregroundSecondary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        ZuneSheetActionButton(text = "close", accentFilled = true, onClick = { licenseViewerAsset = null })
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MetroText(
            text = label,
            style = MetroTheme.typography.body,
            color = MetroTheme.colors.foreground
        )
        MetroText(
            text = if (ok) "OK" else "CHECK",
            style = MetroTheme.typography.eyebrow,
            color = if (ok) MetroTheme.colors.accent else ZunePalette.Orange
        )
    }
}
