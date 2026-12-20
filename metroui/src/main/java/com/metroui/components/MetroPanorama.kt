package com.metroui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class MetroPanoramaSection(
    val id: String,
    val header: String,
    val content: @Composable () -> Unit
)

/**
 * Windows Phone Panorama hub container.
 *
 * Implements the 3-layer multiplane parallax model:
 * 1. Background canvas (slowest)
 * 2. Oversized lowercase Panorama branding title (medium)
 * 3. Foreground section panes with ~15% right-edge "peeking" and circular wrap-around
 *
 * Enforces Metro's <= 5 section guideline by default.
 */
@Composable
fun MetroPanorama(
    title: String,
    sections: List<MetroPanoramaSection>,
    modifier: Modifier = Modifier,
    wrapAround: Boolean = true,
    initialSectionIndex: Int = 0,
    onSectionChanged: ((Int) -> Unit)? = null,
    background: (@Composable (parallaxFraction: Float) -> Unit)? = null
) {
    require(sections.isNotEmpty()) { "MetroPanorama requires at least 1 section." }
    require(sections.size <= MetroTheme.metrics.maxPanoramaSections) {
        "Metro guidelines cap Panorama at ${MetroTheme.metrics.maxPanoramaSections} sections (got ${sections.size})."
    }

    val sectionCount = sections.size
    val virtualCount = if (wrapAround && sectionCount > 1) sectionCount * 400 else sectionCount
    val baseStartPage = if (wrapAround && sectionCount > 1) sectionCount * 200 else 0
    val startPage = baseStartPage + initialSectionIndex.coerceIn(0, sectionCount - 1)

    val pagerState = rememberPagerState(
        initialPage = startPage,
        pageCount = { virtualCount }
    )

    val currentLogicalSection = Math.floorMod(pagerState.currentPage, sectionCount)
    LaunchedEffect(currentLogicalSection) {
        onSectionChanged?.invoke(currentLogicalSection)
    }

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

        // Layer 1: Background multiplane (~0.18x parallax)
        if (background != null) {
            background(continuousProgress * 0.18f)
        } else {
            DefaultMetroPanoramaBackground(
                continuousProgress = continuousProgress,
                sectionCount = sectionCount,
                paneWidthPx = paneWidthPx,
                accent = colors.accent,
                isDark = colors.isDark
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Layer 2: Oversized Panorama Branding Title (~0.42x seamless looping parallax)
            var titleWidthPx by remember { mutableFloatStateOf(0f) }
            val gapPx = with(density) { 88.dp.toPx() }
            val minLoopSpan = (titleWidthPx + gapPx).coerceAtLeast(screenWidthPx * 1.1f)
            val rawSpan = (sectionCount * paneWidthPx * 0.42f).coerceAtLeast(screenWidthPx * 1.1f)
            val loopSpan = maxOf(minLoopSpan, rawSpan)
            val titleShift = if (sectionCount == 1) {
                0f
            } else {
                val perPane = loopSpan / sectionCount
                val raw = continuousProgress * perPane
                ((raw % loopSpan) + loopSpan) % loopSpan
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .padding(start = horizontalMargin)
            ) {
                MetroText(
                    text = title.lowercase(),
                    style = MetroTheme.typography.panoramaTitle,
                    color = colors.foreground,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .onSizeChanged { titleWidthPx = it.width.toFloat() }
                        .offset { IntOffset((-titleShift).roundToInt(), 0) }
                )
                if (wrapAround && sectionCount > 1) {
                    MetroText(
                        text = title.lowercase(),
                        style = MetroTheme.typography.panoramaTitle,
                        color = colors.foreground,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset {
                            IntOffset((-titleShift + loopSpan).roundToInt(), 0)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Layer 3: Foreground Content Panes (1.0x speed) with right-edge peeking
            // Active page owns its own left margin so the wrapped previous page never bleeds into x=[0..24dp] at rest.
            HorizontalPager(
                state = pagerState,
                pageSize = PageSize.Fixed(activePageWidth),
                pageSpacing = 0.dp,
                contentPadding = PaddingValues(0.dp),
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { virtualPage ->
                val logicalIndex = Math.floorMod(virtualPage, sectionCount)
                val section = sections[logicalIndex]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = horizontalMargin, end = 4.dp)
                ) {
                    val isPeeking = virtualPage != pagerState.currentPage
                    MetroText(
                        text = section.header.lowercase(),
                        style = MetroTheme.typography.panoramaSectionHeader,
                        color = colors.foreground,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .metroTilt(
                                enabled = isPeeking,
                                maxAngleDegrees = 3.5f,
                                pressScale = 0.975f
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isPeeking) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = virtualPage,
                                            animationSpec = tween(
                                                durationMillis = 390,
                                                easing = MetroCurves.FastOutSlowInMetro
                                            )
                                        )
                                    }
                                }
                            }
                            .padding(top = 2.dp, bottom = 12.dp, end = 16.dp)
                    )
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth()) {
                        section.content()
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultMetroPanoramaBackground(
    continuousProgress: Float,
    sectionCount: Int,
    paneWidthPx: Float,
    accent: Color,
    isDark: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val bgSpan = (sectionCount * paneWidthPx * 0.20f).coerceAtLeast(size.width * 1.2f)
        val perPane = bgSpan / sectionCount.coerceAtLeast(1)
        val rawShift = continuousProgress * perPane
        val shift = ((rawShift % bgSpan) + bgSpan) % bgSpan

        val primaryAlpha = if (isDark) 0.14f else 0.10f
        val secondaryAlpha = if (isDark) 0.06f else 0.05f

        for (cycle in 0..1) {
            val baseX = -shift + cycle * bgSpan
            // Geometric radial glow + sharp Swiss architectural diagonals
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = primaryAlpha), Color.Transparent),
                    center = Offset(baseX + bgSpan * 0.35f, size.height * 0.24f),
                    radius = size.width * 0.72f
                ),
                center = Offset(baseX + bgSpan * 0.35f, size.height * 0.24f),
                radius = size.width * 0.72f
            )
            drawRect(
                color = accent.copy(alpha = secondaryAlpha),
                topLeft = Offset(baseX + bgSpan * 0.62f, size.height * 0.08f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.28f, size.height * 0.55f)
            )
        }
    }
}
