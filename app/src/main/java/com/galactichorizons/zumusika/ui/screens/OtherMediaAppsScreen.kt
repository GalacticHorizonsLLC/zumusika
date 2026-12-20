package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.galactichorizons.zumusika.external.ExternalMediaApp
import com.galactichorizons.zumusika.external.ExternalMediaState
import com.galactichorizons.zumusika.ui.ZuneIcons
import com.galactichorizons.zumusika.ui.components.ZuneCircleIconButton
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.metroui.components.MetroButton
import com.metroui.components.MetroPageHeader
import com.metroui.components.MetroSlider
import com.metroui.components.MetroText
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme

@Composable
fun OtherMediaAppsScreen(
    externalState: ExternalMediaState,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
    onGrantAccess: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectApp: (String) -> Unit,
    onOpenApp: (String) -> Unit
) {
    val colors = MetroTheme.colors

    LaunchedEffect(Unit) {
        onRefresh()
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "DISCOVER · REMOTE CONTROL",
                title = "other media apps",
                continuumKey = "hub_other_media"
            )
        }

        if (!externalState.hasNotificationAccess) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        .background(colors.surface)
                        .border(1.5.dp, ZunePalette.Orange)
                        .padding(16.dp)
                ) {
                    MetroText(
                        text = "NOTIFICATION ACCESS REQUIRED",
                        style = MetroTheme.typography.eyebrow,
                        color = ZunePalette.Orange
                    )
                    MetroText(
                        text = "zumusika uses Android Notification Access solely to read active media session info (track title, artist, artwork) and send play/pause/skip controls to Spotify, YouTube Music, Apple Music, and other media apps. It never reads or stores personal notifications or messages.",
                        style = MetroTheme.typography.body,
                        color = colors.foregroundSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "grant access",
                            accentFilled = true,
                            onClick = onGrantAccess
                        )
                        MetroButton(
                            text = "refresh",
                            onClick = onRefresh
                        )
                    }
                }
            }
        } else if (externalState.hasActiveSession) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.accent.copy(alpha = 0.7f))
                        .padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetroText(
                            text = "NOW PLAYING · ${externalState.activeAppLabel.uppercase()}",
                            style = MetroTheme.typography.eyebrow,
                            color = colors.accent,
                            modifier = Modifier.weight(1f)
                        )
                        externalState.activePackage?.let { pkg ->
                            MetroText(
                                text = "open app",
                                style = MetroTheme.typography.caption,
                                color = colors.foreground,
                                modifier = Modifier
                                    .border(1.dp, colors.chromeBorder)
                                    .clickable { onOpenApp(pkg) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(82.dp)
                                .background(colors.surface)
                        ) {
                            val bmp = externalState.artwork
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = externalState.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = ZuneIcons.Headphones),
                                    contentDescription = externalState.title,
                                    colorFilter = ColorFilter.tint(colors.foregroundMuted),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            MetroText(
                                text = externalState.title.ifBlank { "playing in ${externalState.activeAppLabel}" }.lowercase(),
                                style = MetroTheme.typography.listTitle,
                                color = colors.foreground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (externalState.artist.isNotBlank()) {
                                MetroText(
                                    text = externalState.artist.lowercase(),
                                    style = MetroTheme.typography.listSubtitle,
                                    color = colors.foregroundSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (externalState.album.isNotBlank()) {
                                MetroText(
                                    text = externalState.album.lowercase(),
                                    style = MetroTheme.typography.caption,
                                    color = colors.foregroundMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (externalState.durationMs > 0L) {
                        Column {
                            MetroSlider(
                                value = externalState.positionMs.toFloat(),
                                valueRange = 0f..externalState.durationMs.toFloat().coerceAtLeast(1f),
                                onValueChange = { onSeekTo(it.toLong()) }
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MetroText(
                                    text = formatDurationMs(externalState.positionMs),
                                    style = MetroTheme.typography.caption,
                                    color = colors.foregroundMuted
                                )
                                MetroText(
                                    text = formatDurationMs(externalState.durationMs),
                                    style = MetroTheme.typography.caption,
                                    color = colors.foregroundMuted
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZuneCircleIconButton(
                            iconRes = ZuneIcons.SkipPrevious,
                            contentDescription = "previous",
                            size = 46.dp,
                            iconSize = 22.dp,
                            onClick = onSkipPrev
                        )
                        ZuneCircleIconButton(
                            iconRes = if (externalState.isPlaying) ZuneIcons.Pause else ZuneIcons.PlayArrow,
                            contentDescription = if (externalState.isPlaying) "pause" else "play",
                            size = 60.dp,
                            iconSize = 28.dp,
                            filled = true,
                            accentTint = true,
                            onClick = onTogglePlayPause
                        )
                        ZuneCircleIconButton(
                            iconRes = ZuneIcons.SkipNext,
                            contentDescription = "next",
                            size = 46.dp,
                            iconSize = 22.dp,
                            onClick = onSkipNext
                        )
                    }
                }
            }
        } else {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        .background(colors.surface)
                        .padding(14.dp)
                ) {
                    MetroText(
                        text = "NO ACTIVE EXTERNAL PLAYBACK",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.foregroundSecondary
                    )
                    MetroText(
                        text = "start playback in Spotify, YouTube Music, Apple Music, or any app below, then come back here to control it in zumusika.",
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundMuted
                    )
                    MetroButton(text = "refresh sessions", onClick = onRefresh)
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            MetroText(
                text = "INSTALLED MEDIA APPS (${externalState.installedApps.size})",
                style = MetroTheme.typography.eyebrow,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            )
        }

        if (externalState.installedApps.isEmpty()) {
            item {
                MetroText(
                    text = "no major streaming apps detected on this device.",
                    style = MetroTheme.typography.body,
                    color = colors.foregroundSecondary,
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        } else {
            items(externalState.installedApps, key = { it.packageName }) { app ->
                ExternalAppRow(
                    app = app,
                    isSelected = externalState.activePackage == app.packageName,
                    onClick = {
                        if (app.isActiveSession) {
                            onSelectApp(app.packageName)
                        } else {
                            onOpenApp(app.packageName)
                        }
                    },
                    onOpen = { onOpenApp(app.packageName) }
                )
            }
        }
    }
}

@Composable
private fun ExternalAppRow(
    app: ExternalMediaApp,
    isSelected: Boolean,
    onClick: () -> Unit,
    onOpen: () -> Unit
) {
    val colors = MetroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .metroTilt(maxAngleDegrees = 3f, pressScale = 0.985f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(38.dp)
                .background(
                    when {
                        app.isPlaying -> ZunePalette.HotPink
                        app.isActiveSession || isSelected -> colors.accent
                        else -> colors.subtleDivider
                    }
                )
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            MetroText(
                text = app.label.lowercase(),
                style = MetroTheme.typography.listTitle,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetroText(
                text = when {
                    app.isPlaying && !app.activeTrackTitle.isNullOrBlank() ->
                        "playing · ${app.activeTrackTitle.lowercase()}"
                    app.isActiveSession && !app.activeTrackTitle.isNullOrBlank() ->
                        "paused · ${app.activeTrackTitle.lowercase()}"
                    else -> app.category
                },
                style = MetroTheme.typography.listSubtitle,
                color = if (app.isPlaying) ZunePalette.HotPink else colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        MetroText(
            text = if (app.isActiveSession && !isSelected) "control" else "open",
            style = MetroTheme.typography.caption,
            color = colors.foreground,
            modifier = Modifier
                .border(1.dp, colors.chromeBorder)
                .clickable(onClick = if (app.isActiveSession && !isSelected) onClick else onOpen)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
