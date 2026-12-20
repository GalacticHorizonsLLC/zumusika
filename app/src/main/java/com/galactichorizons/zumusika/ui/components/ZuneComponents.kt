package com.galactichorizons.zumusika.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.metroui.components.MetroPanoramaSection
import com.metroui.components.MetroPivotItem
import com.metroui.components.MetroText
import com.metroui.icons.MetroIcons
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.external.ExternalMediaState
import com.galactichorizons.zumusika.playback.ZunePlaybackState
import com.galactichorizons.zumusika.ui.ZuneIcons
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Iconic Zune orange -> magenta -> pink gradient palette from the Windows Phone / Zune HD
 * "music+" hub header.
 */
object ZunePalette {
    val Orange = Color(0xFFFF6A00)
    val Coral = Color(0xFFFF3A3A)
    val HotPink = Color(0xFFFF006E)
    val Magenta = Color(0xFFDF0078)
    val HeaderGradient = Brush.horizontalGradient(
        colors = listOf(Orange, Coral, HotPink, Magenta)
    )
}

/**
 * Zune-signature MetroPanorama with the oversized lowercase orange->magenta "music+"
 * branding title bleeding across sections with authentic 3-layer multiplane parallax.
 */
@Composable
fun ZuneHubPanorama(
    title: String,
    sections: List<MetroPanoramaSection>,
    modifier: Modifier = Modifier,
    initialSectionIndex: Int = 0,
    onSectionChanged: ((Int) -> Unit)? = null,
    bottomPadding: Dp = 0.dp
) {
    require(sections.isNotEmpty() && sections.size <= MetroTheme.metrics.maxPanoramaSections)

    val sectionCount = sections.size
    val virtualCount = sectionCount * 400
    val baseStartPage = sectionCount * 200
    val pagerState = rememberPagerState(
        initialPage = baseStartPage + initialSectionIndex.coerceIn(0, sectionCount - 1),
        pageCount = { virtualCount }
    )
    val currentLogical = Math.floorMod(pagerState.settledPage, sectionCount)
    LaunchedEffect(currentLogical) { onSectionChanged?.invoke(currentLogical) }

    val continuousProgress = (pagerState.currentPage - baseStartPage) + pagerState.currentPageOffsetFraction
    val metrics = MetroTheme.metrics
    val colors = MetroTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val horizontalMargin = metrics.screenHorizontalPadding
        val activePageWidth = maxWidth * 0.80f
        val paneWidthPx = with(density) { activePageWidth.toPx() }

        // Layer 1: Subtle warm Zune multiplane aura behind the OLED canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bgSpan = (sectionCount * paneWidthPx * 0.20f).coerceAtLeast(size.width * 1.2f)
            val perPane = bgSpan / sectionCount
            val rawShift = continuousProgress * perPane
            val shift = ((rawShift % bgSpan) + bgSpan) % bgSpan
            val alphaMain = if (colors.isDark) 0.16f else 0.08f
            val alphaAlt = if (colors.isDark) 0.12f else 0.06f
            for (cycle in 0..1) {
                val baseX = -shift + cycle * bgSpan
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ZunePalette.HotPink.copy(alpha = alphaMain), Color.Transparent),
                        center = Offset(baseX + bgSpan * 0.28f, size.height * 0.18f),
                        radius = size.width * 0.78f
                    ),
                    center = Offset(baseX + bgSpan * 0.28f, size.height * 0.18f),
                    radius = size.width * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ZunePalette.Orange.copy(alpha = alphaAlt), Color.Transparent),
                        center = Offset(baseX + bgSpan * 0.78f, size.height * 0.14f),
                        radius = size.width * 0.56f
                    ),
                    center = Offset(baseX + bgSpan * 0.78f, size.height * 0.14f),
                    radius = size.width * 0.56f
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = bottomPadding)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Layer 2: Oversized Zune gradient panorama title ("music+")
            var titleWidthPx by remember { mutableFloatStateOf(0f) }
            val gapPx = with(density) { 80.dp.toPx() }
            val minLoopSpan = (titleWidthPx + gapPx).coerceAtLeast(screenWidthPx * 1.1f)
            val rawSpan = (sectionCount * paneWidthPx * 0.42f).coerceAtLeast(screenWidthPx * 1.1f)
            val loopSpan = maxOf(minLoopSpan, rawSpan)
            val perPane = loopSpan / sectionCount
            val titleShift = (((continuousProgress * perPane) % loopSpan) + loopSpan) % loopSpan

            val gradientStyle = MetroTheme.typography.panoramaTitle.copy(
                brush = ZunePalette.HeaderGradient
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .padding(start = horizontalMargin)
            ) {
                BasicText(
                    text = title.lowercase(),
                    style = gradientStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .onSizeChanged { titleWidthPx = it.width.toFloat() }
                        .offset { IntOffset((-titleShift).roundToInt(), 0) }
                )
                BasicText(
                    text = title.lowercase(),
                    style = gradientStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset {
                        IntOffset((-titleShift + loopSpan).roundToInt(), 0)
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Layer 3: Foreground section panes with peeking right header (tap to pan)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { virtualPage -> "${sections[Math.floorMod(virtualPage, sectionCount)].id}_$virtualPage" },
                pageSize = PageSize.Fixed(activePageWidth),
                pageSpacing = 0.dp,
                contentPadding = PaddingValues(0.dp),
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(1)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { virtualPage ->
                val logicalIndex = Math.floorMod(virtualPage, sectionCount)
                val section = sections[logicalIndex]
                val isPeeking = virtualPage != pagerState.settledPage

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = horizontalMargin, end = 4.dp)
                ) {
                    MetroText(
                        text = section.header.lowercase(),
                        style = MetroTheme.typography.panoramaSectionHeader.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.Light
                        ),
                        color = if (isPeeking) colors.foreground.copy(alpha = 0.52f) else colors.foreground,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .metroTilt(enabled = isPeeking, maxAngleDegrees = 3.5f, pressScale = 0.975f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isPeeking) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            virtualPage,
                                            animationSpec = tween(390, easing = MetroCurves.FastOutSlowInMetro)
                                        )
                                    }
                                }
                            }
                            .padding(top = 2.dp, bottom = 14.dp, end = 16.dp)
                    )
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth()) {
                        section.content()
                    }
                }
            }
        }
    }
}

/**
 * Sharp 0.dp album/podcast artwork box with flat Metro accent/surface fallback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZuneArtwork(
    uri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    @DrawableRes fallbackIcon: Int = ZuneIcons.MusicNote,
    fallbackColor: Color = MetroTheme.colors.surfaceElevated,
    iconTint: Color = MetroTheme.colors.foregroundMuted,
    onLongClick: (() -> Unit)? = null
) {
    val boxMod = if (onLongClick != null) {
        modifier
            .background(fallbackColor)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongClick
            )
    } else {
        modifier.background(fallbackColor)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = boxMod
    ) {
        Image(
            painter = painterResource(id = fallbackIcon),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(iconTint),
            modifier = Modifier.fillMaxSize(0.42f)
        )
        if (!uri.isNullOrBlank()) {
            AsyncImage(
                model = uri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Slim Zune mini-player bar docked neatly above MetroAppBar when media is loaded.
 * Supports smooth interactive vertical drag-up so Now Playing tracks your finger upward.
 */
@Composable
fun ZuneMiniPlayerBar(
    playback: ZunePlaybackState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    onDragOpenStart: (() -> Unit)? = null,
    onDragOpenDelta: ((Float) -> Unit)? = null,
    onDragOpenEnd: ((Float) -> Unit)? = null
) {
    val item = playback.currentItem ?: return
    val colors = MetroTheme.colors
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    var lastDelta by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .pointerInput(onDragOpenStart, onDragOpenDelta, onDragOpenEnd) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragAccumulated = 0f
                        lastDelta = 0f
                        onDragOpenStart?.invoke()
                    },
                    onDragEnd = {
                        if (onDragOpenEnd != null) {
                            onDragOpenEnd(lastDelta)
                        } else if (dragAccumulated < -48f) {
                            onOpenNowPlaying()
                        }
                        dragAccumulated = 0f
                        lastDelta = 0f
                    },
                    onDragCancel = {
                        onDragOpenEnd?.invoke(100f)
                        dragAccumulated = 0f
                        lastDelta = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulated += dragAmount
                        lastDelta = dragAmount
                        onDragOpenDelta?.invoke(dragAmount)
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpenNowPlaying
            )
    ) {
        // Sharp hairline progress indicator
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(colors.subtleDivider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(playback.progressFraction)
                    .background(colors.accent)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(start = 12.dp, end = 12.dp)
        ) {
            ZuneArtwork(
                uri = item.artworkUri,
                contentDescription = item.title,
                fallbackIcon = if (item.isPodcast) ZuneIcons.Podcasts else ZuneIcons.MusicNote,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MetroText(
                    text = item.title.lowercase(),
                    style = MetroTheme.typography.body,
                    color = colors.foreground,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 28.dp
                    )
                )
                MetroText(
                    text = buildString {
                        append(item.artist.lowercase())
                        if (item.isPodcast && playback.playbackSpeed != 1.0f) {
                            append(" · ${formatSpeed(playback.playbackSpeed)}")
                        }
                    },
                    style = MetroTheme.typography.caption,
                    color = colors.foregroundSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, colors.foreground, CircleShape)
                    .metroTilt(maxAngleDegrees = 7f, pressScale = 0.92f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTogglePlayPause
                    )
            ) {
                Image(
                    painter = painterResource(
                        id = if (playback.isPlaying) ZuneIcons.Pause else ZuneIcons.PlayArrow
                    ),
                    contentDescription = if (playback.isPlaying) "pause" else "play",
                    colorFilter = ColorFilter.tint(colors.foreground),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Zune-styled mini-player bar for external media apps (Spotify, YouTube Music, Apple Music, etc.)
 * shown when the user enables "show media playing from other apps in zumusika's 'now playing' bar".
 */
@Composable
fun ZuneExternalMiniPlayerBar(
    external: ExternalMediaState,
    onOpenOtherMedia: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MetroTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpenOtherMedia
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(colors.subtleDivider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(external.progressFraction)
                    .background(ZunePalette.Orange)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(start = 12.dp, end = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.surface)
            ) {
                val bmp = external.artwork
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = external.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = ZuneIcons.Headphones),
                        contentDescription = external.title,
                        colorFilter = ColorFilter.tint(ZunePalette.Orange),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MetroText(
                    text = external.title.ifBlank { external.activeAppLabel }.lowercase(),
                    style = MetroTheme.typography.body,
                    color = colors.foreground,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 28.dp)
                )
                MetroText(
                    text = buildString {
                        if (external.artist.isNotBlank()) {
                            append(external.artist.lowercase())
                            append(" · ")
                        }
                        append(external.activeAppLabel.lowercase())
                    },
                    style = MetroTheme.typography.caption,
                    color = ZunePalette.Orange,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, colors.foreground, CircleShape)
                    .metroTilt(maxAngleDegrees = 7f, pressScale = 0.92f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTogglePlayPause
                    )
            ) {
                Image(
                    painter = painterResource(
                        id = if (external.isPlaying) ZuneIcons.Pause else ZuneIcons.PlayArrow
                    ),
                    contentDescription = if (external.isPlaying) "pause" else "play",
                    colorFilter = ColorFilter.tint(colors.foreground),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Metro Pivot switcher with larger tab headers (46.sp — smaller than the 72.sp "music+"
 * panorama header, clearly larger than 23–31.sp body/list rows).
 */
@Composable
fun ZunePivot(
    eyebrow: String,
    items: List<MetroPivotItem>,
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    onIndexChanged: ((Int) -> Unit)? = null
) {
    val metrics = MetroTheme.metrics
    val colors = MetroTheme.colors
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val headerListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.settledPage) {
        onIndexChanged?.invoke(pagerState.settledPage)
        headerListState.animateScrollToItem(pagerState.settledPage)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        MetroText(
            text = eyebrow.uppercase(),
            style = MetroTheme.typography.eyebrow,
            color = colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = metrics.screenHorizontalPadding)
        )

        Spacer(modifier = Modifier.height(2.dp))

        LazyRow(
            state = headerListState,
            contentPadding = PaddingValues(horizontal = metrics.screenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val isSelected = pagerState.settledPage == index
                val headerColor by animateColorAsState(
                    targetValue = if (isSelected) colors.foreground else colors.foreground.copy(alpha = 0.34f),
                    animationSpec = tween(220, easing = MetroCurves.FastOutSlowInMetro),
                    label = "zunePivotColor"
                )
                MetroText(
                    text = item.header.lowercase(),
                    style = MetroTheme.typography.pivotHeader.copy(
                        fontSize = 46.sp,
                        lineHeight = 50.sp,
                        letterSpacing = (-0.9).sp
                    ),
                    color = headerColor,
                    maxLines = 1,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = tween(
                                        durationMillis = MetroCurves.ESCALATOR_DURATION_MS,
                                        easing = MetroCurves.FastOutSlowInMetro
                                    )
                                )
                            }
                        }
                        .padding(vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                pagerSnapDistance = PagerSnapDistance.atMost(1)
            ),
            key = { page -> items[page].id },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            Box(modifier = Modifier.fillMaxSize()) {
                items[page].content()
            }
        }
    }
}

/**
 * Single-layer, stutter-free Metro bottom sheet overlay powered by ONE unified
 * hardware-accelerated `translationY` + scrim `alpha` curve.
 *
 * Guarantees zero teleport / double-slide / coroutine drag lag:
 * - While dragging down on the header grab bar, `dragPx` updates synchronously (120Hz).
 * - On release past threshold, it animates straight from the release offset to `sheetHeightPx`
 *   and calls [onDismiss] once fully off-screen.
 * - On tap-outside or Back press, it animates smoothly to `sheetHeightPx` before calling [onDismiss].
 * - Never combines `graphicsLayer { translationY }` with `AnimatedVisibility`'s `slideOutVertically`.
 */
@Composable
fun ZuneSlidingModal(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    showGrabHandle: Boolean = true,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = MetroTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 100.dp.toPx() }

    // Keep mounted while animating in or out; unmount completely when settled closed.
    var isMounted by remember { mutableStateOf(visible) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 520.dp.toPx() }) }
    val offsetAnim = remember { Animatable(if (visible) 0f else sheetHeightPx) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }

    val startCloseAnimation: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            val startY = if (isDragging) dragPx else offsetAnim.value
            scope.launch {
                offsetAnim.snapTo(startY)
                isDragging = false
                offsetAnim.animateTo(
                    targetValue = sheetHeightPx,
                    animationSpec = tween(210, easing = MetroCurves.TurnstileExitEasing)
                )
                isMounted = false
                isClosing = false
                dragPx = 0f
                onDismiss()
            }
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            isClosing = false
            isDragging = false
            dragPx = 0f
            if (!isMounted) {
                offsetAnim.snapTo(sheetHeightPx)
                isMounted = true
            }
            offsetAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(260, easing = MetroCurves.FastOutSlowInMetro)
            )
        } else if (isMounted && !isClosing) {
            // Caller flipped visible = false externally (e.g., after tapping an action button or timestamp).
            isClosing = true
            isDragging = false
            offsetAnim.animateTo(
                targetValue = sheetHeightPx,
                animationSpec = tween(210, easing = MetroCurves.TurnstileExitEasing)
            )
            isMounted = false
            isClosing = false
            dragPx = 0f
        }
    }

    if (!isMounted) return

    BackHandler(enabled = visible && !isClosing) {
        startCloseAnimation()
    }

    val currentTranslationY: () -> Float = {
        if (isDragging) dragPx.coerceAtLeast(0f) else offsetAnim.value.coerceAtLeast(0f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
    ) {
        // Scrim linked 1:1 to sheet progress (zero separate competing animation!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val h = sheetHeightPx.coerceAtLeast(1f)
                    alpha = (1f - (currentTranslationY() / h)).coerceIn(0f, 1f)
                }
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = startCloseAnimation
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    translationY = currentTranslationY()
                }
                .background(colors.surfaceElevated)
                .border(1.dp, colors.subtleDivider)
                .navigationBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 14.dp)
        ) {
            // Draggable header zone (grab bar + title + optional trailing action)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(sheetHeightPx) {
                        var lastDelta = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                if (isClosing) return@detectVerticalDragGestures
                                lastDelta = 0f
                                dragPx = offsetAnim.value
                                isDragging = true
                            },
                            onDragCancel = {
                                scope.launch {
                                    offsetAnim.snapTo(dragPx)
                                    isDragging = false
                                    offsetAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            },
                            onDragEnd = {
                                val releaseY = dragPx
                                if (releaseY > dismissThresholdPx || lastDelta > 22f) {
                                    startCloseAnimation()
                                } else {
                                    scope.launch {
                                        offsetAnim.snapTo(releaseY)
                                        isDragging = false
                                        offsetAnim.animateTo(
                                            0f,
                                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                lastDelta = dragAmount
                                dragPx = (dragPx + dragAmount).coerceAtLeast(0f)
                            }
                        )
                    }
                    .padding(bottom = 12.dp)
            ) {
                if (showGrabHandle) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 10.dp)
                            .size(width = 40.dp, height = 3.dp)
                            .background(colors.foregroundMuted.copy(alpha = 0.6f))
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetroText(
                        text = title.lowercase(),
                        style = MetroTheme.typography.panoramaSectionHeader,
                        color = colors.foreground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (headerTrailing != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        headerTrailing()
                    }
                }
            }
            content()
        }
    }
}

/**
 * Backwards-compatible wrapper for immediate modals that still need slide-up animation.
 */
@Composable
fun ZuneModalOverlay(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    ZuneSlidingModal(
        visible = true,
        title = title,
        onDismiss = onDismiss,
        content = content
    )
}

/**
 * Full-width sharp 0.dp action button for long-press popups & sheets,
 * effortless to tap with either hand, with optional right-aligned checkmark.
 */
@Composable
fun ZuneSheetActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    accentFilled: Boolean = false,
    destructive: Boolean = false
) {
    val colors = MetroTheme.colors
    val bg = when {
        accentFilled -> colors.accent
        destructive -> Color(0xFF3A121C)
        else -> colors.surface
    }
    val fg = when {
        accentFilled -> colors.onAccent
        destructive -> Color(0xFFFF5C8A)
        else -> colors.foreground
    }
    val borderColor = when {
        accentFilled -> colors.accent
        destructive -> Color(0xFFFF3A6E)
        checked == true -> colors.accent
        else -> colors.chromeBorder.copy(alpha = 0.7f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .metroTilt(maxAngleDegrees = 3f, pressScale = 0.985f)
            .background(bg)
            .border(1.75.dp, borderColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp)
    ) {
        MetroText(
            text = text.lowercase(),
            style = MetroTheme.typography.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (checked == true) {
            Spacer(modifier = Modifier.width(12.dp))
            Image(
                painter = painterResource(id = MetroIcons.Check),
                contentDescription = "checked",
                colorFilter = ColorFilter.tint(if (accentFilled) colors.onAccent else colors.accent),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun ZuneEmptyState(
    eyebrow: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MetroTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 24.dp)
    ) {
        MetroText(
            text = eyebrow.uppercase(),
            style = MetroTheme.typography.eyebrow,
            color = colors.accent
        )
        MetroText(
            text = message,
            style = MetroTheme.typography.body,
            color = colors.foregroundSecondary
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            com.metroui.components.MetroButton(
                text = actionLabel,
                onClick = onAction
            )
        }
    }
}

@Composable
fun ZuneCircleIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    filled: Boolean = false,
    accentTint: Boolean = false
) {
    val colors = MetroTheme.colors
    val fg = when {
        filled -> colors.onAccent
        accentTint -> colors.accent
        else -> colors.foreground
    }
    val borderCol = when {
        filled -> colors.accent
        accentTint -> colors.accent
        else -> colors.foreground
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) colors.accent else Color.Transparent)
            .border(1.75.dp, borderCol, CircleShape)
            .metroTilt(maxAngleDegrees = 7f, pressScale = 0.92f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Image(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(fg),
            modifier = Modifier.size(iconSize)
        )
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatSpeed(speed: Float): String {
    val rounded = (speed * 100).roundToInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) "${rounded.toInt()}x"
    else "${rounded}x"
}

fun formatPublishedDate(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms)).lowercase()
}

fun formatLastPlayedDate(ms: Long): String {
    if (ms <= 0L) return ""
    val nowCal = java.util.Calendar.getInstance()
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val sameYear = nowCal.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR)
    val dayDiff = if (sameYear) {
        nowCal.get(java.util.Calendar.DAY_OF_YEAR) - cal.get(java.util.Calendar.DAY_OF_YEAR)
    } else {
        -1
    }
    val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms)).lowercase()
    return when (dayDiff) {
        0 -> "played today · $timeStr"
        1 -> "played yesterday · $timeStr"
        else -> {
            val pattern = if (sameYear) "MMM d" else "MMM d, yyyy"
            "played ${SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ms)).lowercase()}"
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 mb"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "%.1f gb".format(mb / 1024.0) else "%.1f mb".format(mb)
}
