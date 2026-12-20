package com.galactichorizons.zumusika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import coil3.compose.AsyncImage
import com.metroui.components.MetroButton
import com.metroui.components.MetroCheckBox
import com.metroui.components.MetroListItem
import com.metroui.components.MetroSlider
import com.metroui.components.MetroText
import com.metroui.components.MetroTextField
import com.metroui.components.MetroToggleSwitch
import com.metroui.icons.MetroIcons
import com.metroui.motion.MetroCurves
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.playback.ZunePlaybackState
import com.galactichorizons.zumusika.playback.ZuneRepeatMode
import com.galactichorizons.zumusika.podcasts.model.PodcastBookmark
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import com.galactichorizons.zumusika.ui.ZuneIcons
import com.galactichorizons.zumusika.ui.components.ZuneArtwork
import com.galactichorizons.zumusika.ui.components.ZuneCircleIconButton
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState
import com.galactichorizons.zumusika.ui.components.ZuneModalOverlay
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.galactichorizons.zumusika.ui.components.formatSpeed

@Composable
fun NowPlayingScreen(
    playback: ZunePlaybackState,
    isCurrentFavorite: Boolean,
    episodeNotes: String,
    bookmarks: List<PodcastBookmark>,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetTrimSilence: (TrimSilenceMode) -> Unit,
    onSetVolumeBoost: (Boolean) -> Unit,
    onAddBookmark: (String) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueIndices: (Set<Int>) -> Unit = {},
    onRemoveQueueIndex: (Int) -> Unit,
    onDismiss: () -> Unit = {},
    onCollapseDragStart: (() -> Unit)? = null,
    onCollapseDragDelta: ((Float) -> Unit)? = null,
    onCollapseDragEnd: ((Float) -> Unit)? = null
) {
    val item = playback.currentItem
    val colors = MetroTheme.colors
    var showQueue by remember { mutableStateOf(false) }
    var showEffects by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkTitle by remember { mutableStateOf("") }
    var queueEditMode by remember { mutableStateOf(false) }
    var selectedQueueIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val sheetDismissThresholdPx = with(density) { 120.dp.toPx() }
    val screenDragOffset = remember { Animatable(0f) }
    var screenDragPx by remember { mutableFloatStateOf(0f) }
    var isDraggingScreen by remember { mutableStateOf(false) }
    var containerHeightPx by remember { mutableFloatStateOf(2400f) }
    var isDismissingScreen by remember { mutableStateOf(false) }
    val usesExternalDrawer = onCollapseDragStart != null && onCollapseDragDelta != null && onCollapseDragEnd != null

    LaunchedEffect(item?.id) {
        if (!isDismissingScreen) {
            screenDragPx = 0f
            screenDragOffset.snapTo(0f)
        }
    }

    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val currentScreenY: () -> Float = {
        if (usesExternalDrawer) 0f
        else if (isDraggingScreen) screenDragPx.coerceAtLeast(0f)
        else screenDragOffset.value.coerceAtLeast(0f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = currentScreenY()
            }
            .onSizeChanged { if (it.height > 0) containerHeightPx = it.height.toFloat() }
            .background(colors.background)
    ) {
        if (item == null) {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                ZuneEmptyState(
                    eyebrow = "NOW PLAYING",
                    message = "nothing queued yet. pick a song from music or an episode from podcasts."
                )
            }
            return
        }

        // Dramatic Zune full-bleed dimmed artwork backdrop
        if (item.artworkUri.isNotBlank()) {
            AsyncImage(
                model = item.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (colors.isDark) 0.24f else 0.12f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.background.copy(alpha = 0.55f),
                            colors.background.copy(alpha = 0.85f),
                            colors.background
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 14.dp)
        ) {
            // Draggable upper zone (eyebrow + handle + artwork): pulling down slides Now Playing away smoothly!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(Unit) {
                        var lastDragDelta = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                if (usesExternalDrawer) {
                                    lastDragDelta = 0f
                                    onCollapseDragStart?.invoke()
                                } else {
                                    if (isDismissingScreen) return@detectVerticalDragGestures
                                    lastDragDelta = 0f
                                    screenDragPx = screenDragOffset.value
                                    isDraggingScreen = true
                                }
                            },
                            onDragCancel = {
                                if (usesExternalDrawer) {
                                    onCollapseDragEnd?.invoke(0f)
                                } else {
                                    val releaseY = screenDragPx
                                    scope.launch {
                                        screenDragOffset.snapTo(releaseY)
                                        isDraggingScreen = false
                                        screenDragOffset.animateTo(
                                            0f,
                                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            },
                            onDragEnd = {
                                if (usesExternalDrawer) {
                                    onCollapseDragEnd?.invoke(lastDragDelta)
                                } else {
                                    val releaseY = screenDragPx
                                    if (releaseY > sheetDismissThresholdPx || lastDragDelta > 24f) {
                                        isDismissingScreen = true
                                        scope.launch {
                                            screenDragOffset.snapTo(releaseY)
                                            isDraggingScreen = false
                                            screenDragOffset.animateTo(
                                                targetValue = containerHeightPx,
                                                animationSpec = tween(200, easing = MetroCurves.FastOutSlowInMetro)
                                            )
                                            onDismiss()
                                            delay(260L)
                                            screenDragPx = 0f
                                            screenDragOffset.snapTo(0f)
                                            isDismissingScreen = false
                                        }
                                    } else {
                                        scope.launch {
                                            screenDragOffset.snapTo(releaseY)
                                            isDraggingScreen = false
                                            screenDragOffset.animateTo(
                                                0f,
                                                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                            )
                                        }
                                    }
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                lastDragDelta = dragAmount
                                if (usesExternalDrawer) {
                                    onCollapseDragDelta?.invoke(dragAmount)
                                } else {
                                    screenDragPx = (screenDragPx + dragAmount).coerceAtLeast(0f)
                                }
                            }
                        )
                    }
            ) {
                // Subtle centered grab bar hinting swipe-down to minimize
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp)
                        .size(width = 40.dp, height = 3.dp)
                        .background(colors.foregroundMuted.copy(alpha = 0.55f))
                )
                // Top zone strictly for typography/eyebrow (Metro thumb-reachability rule!)
                MetroText(
                    text = if (item.isPodcast) "NOW PLAYING · PODCAST" else "NOW PLAYING · MUSIC",
                    style = MetroTheme.typography.eyebrow,
                    color = if (item.isPodcast) ZunePalette.Orange else ZunePalette.HotPink
                )
                if (playback.sleepTimerRemainingMs > 0L || playback.sleepTimerEndOfTrack) {
                    MetroText(
                        text = if (playback.sleepTimerEndOfTrack) "sleep timer: end of track"
                        else "sleep timer: ${formatDurationMs(playback.sleepTimerRemainingMs)}",
                        style = MetroTheme.typography.caption,
                        color = colors.accent
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sharp 0.dp hero artwork
                ZuneArtwork(
                    uri = item.artworkUri,
                    contentDescription = item.title,
                    fallbackIcon = if (item.isPodcast) ZuneIcons.Podcasts else ZuneIcons.MusicNote,
                    fallbackColor = if (item.isPodcast) ZunePalette.Orange.copy(alpha = 0.28f) else colors.surfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .align(Alignment.CenterHorizontally)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Lower thumb-reachable metadata + seek + transport controls
            MetroText(
                text = item.title.lowercase(),
                style = MetroTheme.typography.pageTitle.copy(
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Light
                ),
                color = colors.foreground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            MetroText(
                text = buildString {
                    append(item.artist.lowercase())
                    if (item.album.isNotBlank() && item.album != item.artist) {
                        append(" — ${item.album.lowercase()}")
                    }
                },
                style = MetroTheme.typography.body,
                color = colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            val displayedFraction = if (scrubbing) scrubFraction else playback.progressFraction
            MetroSlider(
                value = displayedFraction,
                onValueChange = { f ->
                    scrubbing = true
                    scrubFraction = f
                    if (playback.durationMs > 0L) {
                        onSeekTo((f * playback.durationMs).toLong())
                    }
                    scrubbing = false
                }
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MetroText(
                    text = formatDurationMs(playback.positionMs),
                    style = MetroTheme.typography.caption,
                    color = colors.foregroundSecondary
                )
                val remaining = (playback.durationMs - playback.positionMs).coerceAtLeast(0L)
                MetroText(
                    text = if (playback.durationMs > 0L) "-${formatDurationMs(remaining)}" else "--:--",
                    style = MetroTheme.typography.caption,
                    color = colors.foregroundSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary transport row (circular Metro rings in thumb zone)
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (item.isPodcast) {
                    ZuneCircleIconButton(
                        iconRes = ZuneIcons.Speed,
                        contentDescription = "playback speed",
                        size = 44.dp,
                        accentTint = playback.playbackSpeed != 1.0f || playback.trimSilenceMode != TrimSilenceMode.OFF,
                        onClick = { showEffects = true }
                    )
                } else {
                    ZuneCircleIconButton(
                        iconRes = ZuneIcons.Shuffle,
                        contentDescription = "shuffle",
                        size = 44.dp,
                        accentTint = playback.shuffleEnabled,
                        onClick = onToggleShuffle
                    )
                }

                ZuneCircleIconButton(
                    iconRes = if (item.isPodcast) ZuneIcons.Replay10 else ZuneIcons.SkipPrevious,
                    contentDescription = if (item.isPodcast) "skip back" else "previous",
                    size = 52.dp,
                    iconSize = 26.dp,
                    onClick = onSkipPrev
                )

                ZuneCircleIconButton(
                    iconRes = if (playback.isPlaying) ZuneIcons.Pause else ZuneIcons.PlayArrow,
                    contentDescription = if (playback.isPlaying) "pause" else "play",
                    size = 70.dp,
                    iconSize = 36.dp,
                    filled = true,
                    onClick = onTogglePlayPause
                )

                ZuneCircleIconButton(
                    iconRes = if (item.isPodcast) ZuneIcons.Forward30 else ZuneIcons.SkipNext,
                    contentDescription = if (item.isPodcast) "skip forward" else "next",
                    size = 52.dp,
                    iconSize = 26.dp,
                    onClick = onSkipNext
                )

                if (item.isPodcast) {
                    ZuneCircleIconButton(
                        iconRes = ZuneIcons.BookmarkAdd,
                        contentDescription = "bookmark",
                        size = 44.dp,
                        onClick = {
                            bookmarkTitle = ""
                            showBookmarkDialog = true
                        }
                    )
                } else {
                    ZuneCircleIconButton(
                        iconRes = if (playback.repeatMode == ZuneRepeatMode.ONE) ZuneIcons.RepeatOne else ZuneIcons.Repeat,
                        contentDescription = "repeat",
                        size = 44.dp,
                        accentTint = playback.repeatMode != ZuneRepeatMode.OFF,
                        onClick = onCycleRepeat
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Secondary thumb-zone quick utility bar
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (item.isPodcast) {
                    UtilityChip(
                        label = formatSpeed(playback.playbackSpeed),
                        active = playback.playbackSpeed != 1.0f,
                        onClick = { showEffects = true }
                    )
                    UtilityChip(
                        label = "notes",
                        active = showNotes,
                        onClick = { showNotes = true }
                    )
                } else {
                    UtilityChip(
                        label = if (isCurrentFavorite) "★ favorited" else "favorite",
                        active = isCurrentFavorite,
                        onClick = onToggleFavorite
                    )
                    UtilityChip(
                        label = "eq",
                        active = false,
                        onClick = onOpenEqualizer
                    )
                }
                UtilityChip(
                    label = "sleep",
                    active = playback.sleepTimerRemainingMs > 0L || playback.sleepTimerEndOfTrack,
                    onClick = { showSleep = true }
                )
                UtilityChip(
                    label = "queue (${playback.queue.size})",
                    active = showQueue,
                    onClick = { showQueue = true }
                )
            }
        }

        // All 5 Now Playing pop-ups powered by the single-layer stutter-free ZuneSlidingModal!
        ZuneSlidingModal(
            visible = showEffects,
            title = "podcast effects",
            onDismiss = { showEffects = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MetroText(
                    text = "PLAYBACK SPEED · ${formatSpeed(playback.playbackSpeed)}",
                    style = MetroTheme.typography.eyebrow,
                    color = colors.accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.8f, 2.0f).forEach { spd ->
                        val sel = kotlin.math.abs(playback.playbackSpeed - spd) < 0.05f
                        MetroText(
                            text = formatSpeed(spd),
                            style = MetroTheme.typography.caption,
                            color = if (sel) colors.onAccent else colors.foreground,
                            modifier = Modifier
                                .background(if (sel) ZunePalette.Orange else colors.surface)
                                .clickable { onSetSpeed(spd) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                MetroText(
                    text = "TRIM SILENCE (POCKET CASTS ENGINE)",
                    style = MetroTheme.typography.eyebrow,
                    color = colors.accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrimSilenceMode.entries.forEach { mode ->
                        val sel = mode == playback.trimSilenceMode
                        MetroText(
                            text = mode.label,
                            style = MetroTheme.typography.caption,
                            color = if (sel) colors.onAccent else colors.foreground,
                            modifier = Modifier
                                .background(if (sel) ZunePalette.Orange else colors.surface)
                                .clickable { onSetTrimSilence(mode) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                MetroToggleSwitch(
                    checked = playback.volumeBoostEnabled,
                    onCheckedChange = onSetVolumeBoost,
                    label = "voice volume boost"
                )
            }
        }

        ZuneSlidingModal(
            visible = showSleep,
            title = "sleep timer",
            onDismiss = { showSleep = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 15, 30, 45, 60).forEach { mins ->
                        MetroButton(
                            text = "${mins}m",
                            onClick = {
                                onSetSleepMinutes(mins)
                                showSleep = false
                            }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetroButton(
                        text = "end of track",
                        onClick = {
                            onSetSleepEndOfTrack()
                            showSleep = false
                        }
                    )
                    MetroButton(
                        text = "turn off",
                        onClick = {
                            onCancelSleepTimer()
                            showSleep = false
                        }
                    )
                }
            }
        }

        ZuneSlidingModal(
            visible = showBookmarkDialog,
            title = "add bookmark",
            onDismiss = { showBookmarkDialog = false }
        ) {
            MetroText(
                text = "at ${formatDurationMs(playback.positionMs)}",
                style = MetroTheme.typography.caption,
                color = ZunePalette.Orange
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetroTextField(
                value = bookmarkTitle,
                onValueChange = { bookmarkTitle = it },
                label = "note",
                placeholder = "great quote here"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetroButton(
                    text = "save",
                    accentFilled = true,
                    onClick = {
                        onAddBookmark(bookmarkTitle.ifBlank { "bookmark at ${formatDurationMs(playback.positionMs)}" })
                        showBookmarkDialog = false
                    }
                )
                MetroButton(text = "cancel", onClick = { showBookmarkDialog = false })
            }
        }

        // Single-layer stutter-free Show Notes & Bookmarks sheet with clickable timestamps!
        ZuneSlidingModal(
            visible = showNotes,
            title = "show notes & bookmarks",
            onDismiss = { showNotes = false }
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(380.dp)
            ) {
                if (bookmarks.isNotEmpty()) {
                    item {
                        MetroText(
                            text = "BOOKMARKS",
                            style = MetroTheme.typography.eyebrow,
                            color = ZunePalette.Orange
                        )
                    }
                    itemsIndexed(bookmarks, key = { _, b -> b.id }) { _, bm ->
                        MetroListItem(
                            title = bm.title,
                            meta = formatDurationMs(bm.timeMs),
                            showAccentStrip = true,
                            accentColor = ZunePalette.Orange,
                            onClick = {
                                onSeekTo(bm.timeMs)
                                showNotes = false
                            }
                        )
                    }
                }
                item {
                    MetroText(
                        text = "SHOW NOTES",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TimestampedShowNotesText(
                        text = episodeNotes.ifBlank { "no show notes provided for this episode." },
                        onTimestampClick = { ms ->
                            onSeekTo(ms)
                            showNotes = false
                        }
                    )
                }
            }
        }

        // Single-layer stutter-free Up Next Queue sheet with drag-to-reorder handles & Edit/Delete mode
        ZuneSlidingModal(
            visible = showQueue,
            title = if (queueEditMode && selectedQueueIndices.isNotEmpty()) {
                "${selectedQueueIndices.size} selected"
            } else {
                "up next queue"
            },
            onDismiss = {
                showQueue = false
                queueEditMode = false
                selectedQueueIndices = emptySet()
            },
            headerTrailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (queueEditMode && selectedQueueIndices.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    onRemoveQueueIndices(selectedQueueIndices)
                                    selectedQueueIndices = emptySet()
                                    queueEditMode = false
                                }
                        ) {
                            Image(
                                painter = painterResource(id = MetroIcons.Delete),
                                contentDescription = "remove from queue",
                                colorFilter = ColorFilter.tint(ZunePalette.HotPink),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    MetroText(
                        text = if (queueEditMode) "done" else "edit",
                        style = MetroTheme.typography.button,
                        color = colors.accent,
                        modifier = Modifier
                            .clickable {
                                queueEditMode = !queueEditMode
                                if (!queueEditMode) selectedQueueIndices = emptySet()
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }
        ) {
            val rowStepPx = with(density) { 64.dp.toPx() }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.height(380.dp)
            ) {
                itemsIndexed(playback.queue, key = { idx, q -> "nq_${idx}_${q.id}" }) { idx, qItem ->
                    val isSelected = idx in selectedQueueIndices
                    val isCurrent = idx == playback.currentIndex
                    var dragOffsetY by remember(idx) { mutableFloatStateOf(0f) }
                    var dragOriginIdx by remember { mutableStateOf(idx) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = dragOffsetY }
                            .background(if (isCurrent) colors.surface else Color.Transparent)
                            .clickable {
                                if (queueEditMode) {
                                    selectedQueueIndices = if (isSelected) {
                                        selectedQueueIndices - idx
                                    } else {
                                        selectedQueueIndices + idx
                                    }
                                } else {
                                    onJumpQueueIndex(idx)
                                    showQueue = false
                                    queueEditMode = false
                                    selectedQueueIndices = emptySet()
                                }
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        if (queueEditMode) {
                            MetroCheckBox(
                                checked = isSelected,
                                onCheckedChange = {
                                    selectedQueueIndices = if (isSelected) {
                                        selectedQueueIndices - idx
                                    } else {
                                        selectedQueueIndices + idx
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                        } else if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 28.dp)
                                    .background(if (qItem.isPodcast) ZunePalette.Orange else colors.accent)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            MetroText(
                                text = qItem.title.lowercase(),
                                style = MetroTheme.typography.body,
                                color = if (isCurrent) colors.accent else colors.foreground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            MetroText(
                                text = "${qItem.artist.lowercase()} · ${if (isCurrent) "now" else formatDurationMs(qItem.durationMs)}",
                                style = MetroTheme.typography.caption,
                                color = colors.foregroundSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!queueEditMode) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .pointerInput(idx, playback.queue.size) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                dragOriginIdx = idx
                                                dragOffsetY = 0f
                                            },
                                            onDragEnd = { dragOffsetY = 0f },
                                            onDragCancel = { dragOffsetY = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                val deltaSteps = (dragOffsetY / rowStepPx).toInt()
                                                if (deltaSteps != 0) {
                                                    val targetIdx = (dragOriginIdx + deltaSteps)
                                                        .coerceIn(0, playback.queue.lastIndex)
                                                    if (targetIdx != dragOriginIdx) {
                                                        onMoveQueueItem(dragOriginIdx, targetIdx)
                                                        dragOriginIdx = targetIdx
                                                        dragOffsetY -= deltaSteps * rowStepPx
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Image(
                                    painter = painterResource(id = ZuneIcons.DragHandle),
                                    contentDescription = "reorder track",
                                    colorFilter = ColorFilter.tint(colors.foregroundMuted),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UtilityChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = MetroTheme.colors
    MetroText(
        text = label.lowercase(),
        style = MetroTheme.typography.caption,
        color = if (active) colors.accent else colors.foregroundSecondary,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    )
}

internal val SHOW_NOTES_TIMESTAMP_REGEX = Regex("""\b(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)\b""")

internal fun parseTimestampToMs(raw: String): Long? {
    val parts = raw.trim().split(":").map { it.toLongOrNull() ?: return null }
    return when (parts.size) {
        3 -> {
            val (h, m, s) = parts
            if (m > 59 || s > 59) null else ((h * 3600) + (m * 60) + s) * 1000L
        }
        2 -> {
            val (m, s) = parts
            if (s > 59) null else ((m * 60) + s) * 1000L
        }
        else -> null
    }
}

@Composable
private fun TimestampedShowNotesText(
    text: String,
    onTimestampClick: (Long) -> Unit
) {
    val colors = MetroTheme.colors
    val baseStyle = MetroTheme.typography.body.copy(color = colors.foregroundSecondary)
    val linkColor = ZunePalette.Orange

    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            SHOW_NOTES_TIMESTAMP_REGEX.findAll(text).forEach { match ->
                val range = match.range
                val ms = parseTimestampToMs(match.value)
                if (ms != null) {
                    if (range.first > cursor) {
                        append(text.substring(cursor, range.first))
                    }
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "timestamp",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = {
                                onTimestampClick(ms)
                            }
                        )
                    ) {
                        append(match.value)
                    }
                    cursor = range.last + 1
                }
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }

    BasicText(
        text = annotated,
        style = baseStyle
    )
}
