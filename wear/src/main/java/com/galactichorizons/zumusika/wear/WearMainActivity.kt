package com.galactichorizons.zumusika.wear

import android.os.Bundle
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

@Immutable
private data class WearColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val border: Color,
    val fg: Color,
    val secondary: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color
)

private val Orange = Color(0xFFFF6A00)
private val Coral = Color(0xFFFF3A3A)
private val HotPink = Color(0xFFFF006E)
private val Magenta = Color(0xFFDF0078)
private val ZuneGradient = Brush.horizontalGradient(listOf(Orange, Coral, HotPink, Magenta))

private val WearAccentSwatches = listOf(
    0xFFFF006E.toInt(), // Hot Pink
    0xFFDF0078.toInt(), // Magenta
    0xFFFF6A00.toInt(), // Orange
    0xFFFF3A3A.toInt(), // Coral
    0xFF1BA1E2.toInt(), // Cyan
    0xFF0050EF.toInt(), // Cobalt
    0xFFA4C400.toInt(), // Lime
    0xFF008A00.toInt(), // Emerald
    0xFF00ABA9.toInt(), // Teal
    0xFF6A00FF.toInt(), // Violet
    0xFFE3C800.toInt(), // Gold
    0xFFE51400.toInt()  // Red
)

private val SelawikFamily = FontFamily(
    Font(R.font.selawik_light, FontWeight.Light),
    Font(R.font.selawik_regular, FontWeight.Normal),
    Font(R.font.selawik_semibold, FontWeight.SemiBold),
    Font(R.font.selawik_bold, FontWeight.Bold)
)

private fun buildWearColors(theme: WearThemeState): WearColors {
    val isDark = theme.effectiveIsDark
    val accent = Color(theme.effectiveAccentArgb)
    val bg = Color(theme.effectiveBackgroundArgb)
    val fg = Color(theme.effectiveForegroundArgb)
    val surface = if (isDark) Color(0xFF161616) else Color(0xFFF0F0F0)
    val border = if (isDark) Color(0xFF3A3A3A) else Color(0xFFC8C8C8)
    val secondary = fg.copy(alpha = 0.72f)
    val muted = fg.copy(alpha = 0.45f)
    val lum = 0.299f * accent.red + 0.587f * accent.green + 0.114f * accent.blue
    val onAccent = if (lum > 0.62f) Color.Black else Color.White
    return WearColors(
        isDark = isDark,
        bg = bg,
        surface = surface,
        border = border,
        fg = fg,
        secondary = secondary,
        muted = muted,
        accent = accent,
        onAccent = onAccent
    )
}

class WearMainActivity : ComponentActivity() {
    // Hardware rotary bezel fallback for Galaxy Watch4 Classic
    private val bezelEvents = MutableSharedFlow<Float>(extraBufferCapacity = 32)

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null &&
            event.action == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
        ) {
            val delta = -event.getAxisValue(MotionEvent.AXIS_SCROLL) * 64f
            if (delta != 0f) {
                bezelEvents.tryEmit(delta)
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as WearZumusikaApp
        setContent {
            WearZumusikaRoot(
                mediaStore = app.mediaStore,
                playbackManager = app.playbackManager,
                bezelEvents = bezelEvents
            )
        }
    }
}

private val PAGE_HEADERS = listOf("queue", "music", "audiobooks", "podcasts", "settings")

@Composable
private fun WearZumusikaRoot(
    mediaStore: WearMediaStore,
    playbackManager: WearPlaybackManager,
    bezelEvents: MutableSharedFlow<Float>
) {
    val savedItems by mediaStore.items.collectAsState()
    val phoneQueue by mediaStore.phoneQueue.collectAsState()
    val transferStatus by mediaStore.transferStatus.collectAsState()
    val playback by playbackManager.state.collectAsState()
    val themeState by mediaStore.theme.collectAsState()
    val colors = remember(themeState) { buildWearColors(themeState) }

    val musicItems = remember(savedItems) { savedItems.filter { it.category == "music" } }
    val audiobookItems = remember(savedItems) { savedItems.filter { it.category == "audiobook" } }
    val podcastItems = remember(savedItems) { savedItems.filter { it.category == "podcast" } }

    // Page order: 0=now playing/queue (FIRST!), 1=music, 2=audiobooks+narration, 3=podcasts, 4=settings
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { PAGE_HEADERS.size })
    val queueListState = rememberLazyListState()
    val musicListState = rememberLazyListState()
    val audiobookListState = rememberLazyListState()
    val podcastListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var lastBezelStepMs by remember { mutableLongStateOf(0L) }
    var bezelAccum by remember { mutableFloatStateOf(0f) }

    val handleRotaryDelta: (Float) -> Unit = { delta ->
        if (pagerState.currentPage == 0) {
            // On Now Playing / Queue page: bezel scrolls the queue list up/down!
            scope.launch { queueListState.scrollBy(delta) }
        } else {
            // On all other pages: bezel steps left/right between panorama pages!
            bezelAccum += delta
            val now = System.currentTimeMillis()
            if (now - lastBezelStepMs > 220L && kotlin.math.abs(bezelAccum) > 18f) {
                val dir = if (bezelAccum > 0f) 1 else -1
                val target = (pagerState.currentPage + dir).coerceIn(0, PAGE_HEADERS.lastIndex)
                bezelAccum = 0f
                lastBezelStepMs = now
                if (target != pagerState.currentPage) {
                    scope.launch {
                        pagerState.animateScrollToPage(target, animationSpec = tween(220))
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        bezelEvents.collect { delta -> handleRotaryDelta(delta) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .focusRequester(focusRequester)
            .focusable()
            .onRotaryScrollEvent { event ->
                handleRotaryDelta(event.verticalScrollPixels)
                true
            }
    ) {
        // Active pane takes 78% width so the NEXT page's title visibly peeks on the right (Zune Panorama!)
        val paneWidth = maxWidth * 0.78f

        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(paneWidth),
            pageSpacing = 0.dp,
            contentPadding = PaddingValues(end = maxWidth * 0.22f),
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val isPeeking = page != pagerState.currentPage
            val headerAlpha = if (isPeeking) 0.42f else 1f
            val tapHeader: () -> Unit = {
                if (isPeeking) {
                    scope.launch { pagerState.animateScrollToPage(page, animationSpec = tween(240)) }
                }
            }

            when (page) {
                0 -> QueuePage(
                    colors = colors,
                    isPeeking = isPeeking,
                    headerAlpha = headerAlpha,
                    onTapHeader = tapHeader,
                    listState = queueListState,
                    watchPlayback = playback,
                    phoneQueue = phoneQueue,
                    onWatchToggle = { playbackManager.togglePlayPause() },
                    onWatchPrev = { playbackManager.previous() },
                    onWatchNext = { playbackManager.next() },
                    onWatchJump = { playbackManager.jumpTo(it) },
                    onPhoneToggle = { playbackManager.sendPhoneCommand("toggle") },
                    onPhonePrev = { playbackManager.sendPhoneCommand("prev") },
                    onPhoneNext = { playbackManager.sendPhoneCommand("next") },
                    onPhoneJump = { playbackManager.sendPhoneCommand("jump:$it") }
                )

                1 -> SavedListPage(
                    colors = colors,
                    header = "music",
                    headerAlpha = headerAlpha,
                    onTapHeader = tapHeader,
                    listState = musicListState,
                    items = musicItems,
                    currentId = playback.currentItem?.id,
                    transferStatus = transferStatus,
                    emptyText = "send songs from zumusika on your phone.",
                    onPlay = { idx -> playbackManager.playItems(musicItems, idx) },
                    onDelete = { mediaStore.deleteItem(it.id) }
                )

                2 -> SavedListPage(
                    colors = colors,
                    header = "audiobooks",
                    subtitleHint = "+narration",
                    headerAlpha = headerAlpha,
                    onTapHeader = tapHeader,
                    listState = audiobookListState,
                    items = audiobookItems,
                    currentId = playback.currentItem?.id,
                    transferStatus = transferStatus,
                    emptyText = "send audiobooks from your phone to listen offline.",
                    onPlay = { idx -> playbackManager.playItems(audiobookItems, idx) },
                    onDelete = { mediaStore.deleteItem(it.id) }
                )

                3 -> SavedListPage(
                    colors = colors,
                    header = "podcasts",
                    headerAlpha = headerAlpha,
                    onTapHeader = tapHeader,
                    listState = podcastListState,
                    items = podcastItems,
                    currentId = playback.currentItem?.id,
                    transferStatus = transferStatus,
                    emptyText = "send episodes from your phone to listen here.",
                    onPlay = { idx -> playbackManager.playItems(podcastItems, idx) },
                    onDelete = { mediaStore.deleteItem(it.id) }
                )

                4 -> WearSettingsPage(
                    colors = colors,
                    themeState = themeState,
                    headerAlpha = headerAlpha,
                    onTapHeader = tapHeader,
                    listState = settingsListState,
                    onToggleMatchPhone = { mediaStore.setMatchPhoneTheme(it) },
                    onSetCustomDark = { mediaStore.setCustomPolarity(it) },
                    onSetCustomAccent = { mediaStore.setCustomAccent(it) }
                )
            }
        }

        // Curved vertical scroll indicator along the right edge (Google Play Wear OS quality requirement)
        val activeListState = when (pagerState.currentPage) {
            0 -> queueListState
            1 -> musicListState
            2 -> audiobookListState
            3 -> podcastListState
            else -> settingsListState
        }
        WearCurvedScrollbar(
            listState = activeListState,
            colors = colors,
            modifier = Modifier.fillMaxSize()
        )

        // Crisp Metro page dots cleanly inset inside the lower circular curve
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            repeat(PAGE_HEADERS.size) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .size(width = if (active) 12.dp else 4.dp, height = 3.dp)
                        .background(if (active) colors.accent else colors.muted)
                )
            }
        }
    }
}

@Composable
private fun PanoramaWatchHeader(
    title: String,
    colors: WearColors,
    alpha: Float,
    eyebrow: String? = "ZUMUSIKA",
    subline: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        if (!eyebrow.isNullOrBlank()) {
            BasicText(
                text = eyebrow,
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    brush = ZuneGradient
                ),
                maxLines = 1
            )
        }
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = SelawikFamily,
                fontSize = 21.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Light,
                color = colors.fg.copy(alpha = alpha)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subline.isNullOrBlank()) {
            BasicText(
                text = subline,
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 9.sp,
                    color = colors.accent.copy(alpha = alpha)
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QueuePage(
    colors: WearColors,
    isPeeking: Boolean,
    headerAlpha: Float,
    onTapHeader: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    watchPlayback: WearPlaybackState,
    phoneQueue: PhoneQueueSnapshot,
    onWatchToggle: () -> Unit,
    onWatchPrev: () -> Unit,
    onWatchNext: () -> Unit,
    onWatchJump: (Int) -> Unit,
    onPhoneToggle: () -> Unit,
    onPhonePrev: () -> Unit,
    onPhoneNext: () -> Unit,
    onPhoneJump: (Int) -> Unit
) {
    var preferPhone by remember { mutableStateOf(!watchPlayback.hasLocalMedia) }
    val showPhone = preferPhone || !watchPlayback.hasLocalMedia

    val activeTitle = if (showPhone) {
        phoneQueue.items.getOrNull(phoneQueue.currentIndex)?.title ?: "nothing playing"
    } else {
        watchPlayback.currentItem?.title ?: "nothing playing"
    }
    val activeArtist = if (showPhone) {
        phoneQueue.items.getOrNull(phoneQueue.currentIndex)?.artist.orEmpty()
    } else {
        watchPlayback.currentItem?.artist.orEmpty()
    }
    val isPlaying = if (showPhone) phoneQueue.isPlaying else watchPlayback.isPlaying
    val progress = if (showPhone) 0f else watchPlayback.progress

    // Generous round-screen safe insets (top=30, start=28, end=10, bottom=34) so text NEVER clips on the circular bezel
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 28.dp, end = 10.dp, top = 30.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    PanoramaWatchHeader(
                        title = "queue",
                        colors = colors,
                        alpha = headerAlpha,
                        onClick = onTapHeader
                    )
                }
                if (!isPeeking && watchPlayback.hasLocalMedia && phoneQueue.items.isNotEmpty()) {
                    BasicText(
                        text = if (showPhone) "phone" else "watch",
                        style = TextStyle(
                            fontFamily = SelawikFamily,
                            fontSize = 9.sp,
                            color = colors.fg
                        ),
                        modifier = Modifier
                            .border(1.dp, colors.accent)
                            .clickable { preferPhone = !preferPhone }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            BasicText(
                text = activeTitle.lowercase(),
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.fg
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (activeArtist.isNotBlank()) {
                BasicText(
                    text = activeArtist.lowercase(),
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 10.sp,
                        color = colors.secondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!showPhone && watchPlayback.durationMs > 0L) {
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(colors.border)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(colors.accent)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                WearRoundButton(label = "⏮", size = 34.dp, filled = false, colors = colors) {
                    if (showPhone) onPhonePrev() else onWatchPrev()
                }
                WearRoundButton(
                    label = if (isPlaying) "❚❚" else "▶",
                    size = 42.dp,
                    filled = true,
                    colors = colors
                ) {
                    if (showPhone) onPhoneToggle() else onWatchToggle()
                }
                WearRoundButton(label = "⏭", size = 34.dp, filled = false, colors = colors) {
                    if (showPhone) onPhoneNext() else onWatchNext()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            BasicText(
                text = if (showPhone) "PHONE (${phoneQueue.items.size})" else "WATCH (${watchPlayback.localQueue.size})",
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    letterSpacing = 0.8.sp
                )
            )
        }

        if (showPhone) {
            if (phoneQueue.items.isEmpty()) {
                item {
                    BasicText(
                        text = "open zumusika on your phone to sync queue.",
                        style = TextStyle(
                            fontFamily = SelawikFamily,
                            fontSize = 10.sp,
                            color = colors.secondary
                        )
                    )
                }
            } else {
                itemsIndexed(phoneQueue.items, key = { i, q -> "pq_${i}_${q.id}" }) { idx, q ->
                    QueueRow(
                        title = q.title,
                        subtitle = q.artist,
                        isCurrent = idx == phoneQueue.currentIndex,
                        colors = colors,
                        onClick = { onPhoneJump(idx) }
                    )
                }
            }
        } else {
            itemsIndexed(watchPlayback.localQueue, key = { i, q -> "wq_${i}_${q.id}" }) { idx, q ->
                QueueRow(
                    title = q.title,
                    subtitle = q.artist,
                    isCurrent = idx == watchPlayback.currentIndex,
                    colors = colors,
                    onClick = { onWatchJump(idx) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedListPage(
    colors: WearColors,
    header: String,
    subtitleHint: String? = null,
    headerAlpha: Float,
    onTapHeader: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    items: List<WatchMediaItem>,
    currentId: String?,
    transferStatus: String?,
    emptyText: String,
    onPlay: (Int) -> Unit,
    onDelete: (WatchMediaItem) -> Unit
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 28.dp, end = 10.dp, top = 30.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            PanoramaWatchHeader(
                title = header,
                colors = colors,
                alpha = headerAlpha,
                subline = subtitleHint,
                onClick = onTapHeader
            )
            if (!transferStatus.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = transferStatus,
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 9.sp,
                        color = colors.accent
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (items.isEmpty()) {
            item {
                BasicText(
                    text = emptyText,
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 11.sp,
                        color = colors.secondary,
                        textAlign = TextAlign.Start
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(8.dp)
                )
            }
        } else {
            itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
                val isCurrent = item.id == currentId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isCurrent) colors.surface else Color.Transparent)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onPlay(idx) },
                            onLongClick = { onDelete(item) }
                        )
                        .padding(vertical = 5.dp, horizontal = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(24.dp)
                            .background(if (isCurrent) colors.accent else colors.border)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = item.title.lowercase(),
                            style = TextStyle(
                                fontFamily = SelawikFamily,
                                fontSize = 12.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) colors.accent else colors.fg
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.artist.isNotBlank()) {
                            BasicText(
                                text = item.artist.lowercase(),
                                style = TextStyle(
                                    fontFamily = SelawikFamily,
                                    fontSize = 9.sp,
                                    color = colors.secondary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            item {
                BasicText(
                    text = "long-press to remove",
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 8.sp,
                        color = colors.muted
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun WearSettingsPage(
    colors: WearColors,
    themeState: WearThemeState,
    headerAlpha: Float,
    onTapHeader: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onToggleMatchPhone: (Boolean) -> Unit,
    onSetCustomDark: (Boolean) -> Unit,
    onSetCustomAccent: (Int) -> Unit
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 28.dp, end = 12.dp, top = 30.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            PanoramaWatchHeader(
                title = "settings",
                colors = colors,
                alpha = headerAlpha,
                onClick = onTapHeader
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        item {
            // Toggle: match phone app's color scheme
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(1.dp, if (themeState.matchPhoneTheme) colors.accent else colors.border)
                    .clickable { onToggleMatchPhone(!themeState.matchPhoneTheme) }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                BasicText(
                    text = "match phone color scheme",
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 10.sp,
                        color = colors.fg
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = if (themeState.matchPhoneTheme) Alignment.CenterEnd else Alignment.CenterStart,
                    modifier = Modifier
                        .size(width = 30.dp, height = 16.dp)
                        .border(1.dp, if (themeState.matchPhoneTheme) colors.accent else colors.fg)
                        .background(if (themeState.matchPhoneTheme) colors.accent else Color.Transparent)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(if (themeState.matchPhoneTheme) colors.onAccent else colors.fg)
                    )
                }
            }
        }
        item {
            BasicText(
                text = "POLARITY",
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    letterSpacing = 0.8.sp
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val darkSelected = !themeState.matchPhoneTheme && themeState.customIsDark
                val lightSelected = !themeState.matchPhoneTheme && !themeState.customIsDark
                BasicText(
                    text = "dark",
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 10.sp,
                        color = if (darkSelected) colors.onAccent else colors.fg
                    ),
                    modifier = Modifier
                        .background(if (darkSelected) colors.accent else colors.surface)
                        .border(1.dp, if (darkSelected) colors.accent else colors.border)
                        .clickable { onSetCustomDark(true) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                BasicText(
                    text = "light",
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 10.sp,
                        color = if (lightSelected) colors.onAccent else colors.fg
                    ),
                    modifier = Modifier
                        .background(if (lightSelected) colors.accent else colors.surface)
                        .border(1.dp, if (lightSelected) colors.accent else colors.border)
                        .clickable { onSetCustomDark(false) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        item {
            BasicText(
                text = "ACCENT COLOR",
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    letterSpacing = 0.8.sp
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WearAccentSwatches.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { argb ->
                            val selected = !themeState.matchPhoneTheme && themeState.customAccentArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(Color(argb))
                                    .then(if (selected) Modifier.border(2.dp, colors.fg) else Modifier)
                                    .clickable { onSetCustomAccent(argb) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    title: String,
    subtitle: String,
    isCurrent: Boolean,
    colors: WearColors,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrent) colors.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .background(if (isCurrent) colors.accent else colors.border)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title.lowercase(),
                style = TextStyle(
                    fontFamily = SelawikFamily,
                    fontSize = 11.sp,
                    color = if (isCurrent) colors.accent else colors.fg
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                BasicText(
                    text = subtitle.lowercase(),
                    style = TextStyle(
                        fontFamily = SelawikFamily,
                        fontSize = 8.sp,
                        color = colors.secondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WearRoundButton(
    label: String,
    size: Dp,
    filled: Boolean,
    colors: WearColors,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) colors.accent else Color.Transparent)
            .border(1.5.dp, if (filled) colors.accent else colors.fg, CircleShape)
            .clickable(onClick = onClick)
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = SelawikFamily,
                fontSize = 12.sp,
                color = if (filled) colors.onAccent else colors.fg
            )
        )
    }
}

/**
 * Curved vertical scroll indicator along the right circular bezel edge, matching Wear OS
 * Material/Google Play Store App Quality guidelines for scrollable lists.
 * Stays subtly visible whenever the active page has scrollable overflow and brightens while scrolling.
 */
@Composable
private fun WearCurvedScrollbar(
    listState: androidx.compose.foundation.lazy.LazyListState,
    colors: WearColors,
    modifier: Modifier = Modifier
) {
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    val targetAlpha = when {
        !canScroll -> 0f
        listState.isScrollInProgress -> 1f
        else -> 0.58f
    }
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 220),
        label = "wearScrollbarAlpha"
    )
    if (alpha <= 0.01f) return

    Canvas(modifier = modifier) {
        val layoutInfo = listState.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        val visibleItems = layoutInfo.visibleItemsInfo
        if (totalItems <= 0 || visibleItems.isEmpty()) return@Canvas

        val strokePx = 3.5.dp.toPx()
        val insetPx = 5.5.dp.toPx()
        val diameter = size.minDimension - (insetPx * 2f)
        if (diameter <= 0f) return@Canvas
        val topLeft = Offset(
            x = (size.width - diameter) / 2f,
            y = (size.height - diameter) / 2f
        )
        val arcSize = Size(diameter, diameter)

        val trackStartAngle = -30f
        val trackSweepAngle = 60f

        // Background track along right circular edge
        drawArc(
            color = colors.fg.copy(alpha = 0.22f * alpha),
            startAngle = trackStartAngle,
            sweepAngle = trackSweepAngle,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        // Thumb proportion & position based on live item index + sub-item pixel offset
        val visibleCount = visibleItems.size.toFloat()
        val thumbFraction = (visibleCount / totalItems.toFloat()).coerceIn(0.18f, 0.92f)
        val first = visibleItems.first()
        val itemFraction = if (first.size > 0) {
            (-first.offset.toFloat() / first.size.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val scrollableRange = (totalItems - visibleCount).coerceAtLeast(1f)
        val scrollProgress = ((first.index + itemFraction) / scrollableRange).coerceIn(0f, 1f)

        val thumbSweep = trackSweepAngle * thumbFraction
        val thumbStart = trackStartAngle + (trackSweepAngle - thumbSweep) * scrollProgress

        drawArc(
            color = colors.accent.copy(alpha = alpha),
            startAngle = thumbStart,
            sweepAngle = thumbSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}
