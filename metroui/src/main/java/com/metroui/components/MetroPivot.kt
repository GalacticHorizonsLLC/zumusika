package com.metroui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metroui.motion.MetroCurves
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.launch

@Immutable
data class MetroPivotItem(
    val id: String,
    val header: String,
    val content: @Composable () -> Unit
)

/**
 * Windows Phone Pivot filter/view switcher.
 *
 * Features:
 * - ALL CAPS eyebrow title above large lowercase pivot headers
 * - Active header at full contrast, adjacent headers muted and peeking right
 * - Tapping any header smoothly scrolls to that panel
 * - Enforces Metro's <= 7 panel guideline
 */
@Composable
fun MetroPivot(
    eyebrow: String,
    items: List<MetroPivotItem>,
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    onIndexChanged: ((Int) -> Unit)? = null
) {
    require(items.isNotEmpty()) { "MetroPivot requires at least 1 panel." }
    require(items.size <= MetroTheme.metrics.maxPivotPanels) {
        "Metro guidelines cap Pivot at ${MetroTheme.metrics.maxPivotPanels} panels (got ${items.size})."
    }

    val metrics = MetroTheme.metrics
    val colors = MetroTheme.colors
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val headerListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        onIndexChanged?.invoke(pagerState.currentPage)
        headerListState.animateScrollToItem(pagerState.currentPage)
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
                val isSelected = pagerState.currentPage == index
                val headerColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        colors.foreground
                    } else {
                        colors.foreground.copy(alpha = 0.34f)
                    },
                    animationSpec = tween(220, easing = MetroCurves.FastOutSlowInMetro),
                    label = "pivotHeaderColor"
                )
                val interactionSource = remember { MutableInteractionSource() }

                MetroText(
                    text = item.header.lowercase(),
                    style = MetroTheme.typography.pivotHeader,
                    color = headerColor,
                    maxLines = 1,
                    modifier = Modifier
                        .clickable(
                            interactionSource = interactionSource,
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
