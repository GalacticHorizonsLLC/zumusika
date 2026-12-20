package com.metroui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Immutable
data class MetroJumpGroup<T>(
    val key: String,
    val items: List<T>
)

/**
 * Windows Phone LongListSelector with signature square accent group headers.
 * Tapping any group header opens the full-screen A-Z Jump Grid overlay to leap
 * directly to another section without scrolling.
 */
@Composable
fun <T> MetroLongListSelector(
    groups: List<MetroJumpGroup<T>>,
    itemKey: (T) -> Any,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    jumpAlphabet: List<String> = listOf(
        "#", "a", "b", "c",
        "d", "e", "f", "g",
        "h", "i", "j", "k",
        "l", "m", "n", "o",
        "p", "q", "r", "s",
        "t", "u", "v", "w",
        "x", "y", "z", "..."
    ),
    itemContent: @Composable (T) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val metrics = MetroTheme.metrics
    val colors = MetroTheme.colors
    var jumpGridOpen by remember { mutableStateOf(false) }

    // Map each group key to its starting item index in the flattened LazyColumn
    val groupOffsets = remember(groups) {
        val map = LinkedHashMap<String, Int>()
        var idx = 0
        groups.forEach { group ->
            map[group.key.lowercase()] = idx
            idx += 1 + group.items.size
        }
        map
    }

    val backProgress = remember { Animatable(0f) }
    LaunchedEffect(jumpGridOpen) {
        if (!jumpGridOpen) backProgress.snapTo(0f)
    }

    if (jumpGridOpen) {
        PredictiveBackHandler(enabled = true) { progress: Flow<BackEventCompat> ->
            try {
                progress.collect { event ->
                    backProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
                jumpGridOpen = false
            } catch (_: CancellationException) {
                backProgress.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = metrics.screenHorizontalPadding,
                end = metrics.screenHorizontalPadding,
                top = 4.dp,
                bottom = bottomPadding + 16.dp
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            groups.forEach { group ->
                item(key = "hdr_${group.key}") {
                    Box(
                        contentAlignment = Alignment.BottomStart,
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 6.dp)
                            .size(46.dp)
                            .metroTilt(maxAngleDegrees = 6f, pressScale = 0.94f)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { jumpGridOpen = true }
                            .padding(start = 8.dp, bottom = 4.dp)
                    ) {
                        MetroText(
                            text = group.key.lowercase(),
                            style = MetroTheme.typography.listTitle,
                            color = colors.onAccent,
                            maxLines = 1
                        )
                    }
                }
                items(
                    items = group.items,
                    key = { item -> "${group.key}_${itemKey(item)}" }
                ) { item ->
                    itemContent(item)
                }
            }
        }

        // Full-screen Jump Grid Overlay
        AnimatedVisibility(
            visible = jumpGridOpen,
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(220, easing = MetroCurves.FastOutSlowInMetro)
            ),
            exit = fadeOut(tween(140))
        ) {
            val cols = 4
            val rows = remember(jumpAlphabet) { jumpAlphabet.chunked(cols) }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - 0.08f * backProgress.value
                        scaleX = s
                        scaleY = s
                        alpha = (1f - 0.85f * backProgress.value).coerceIn(0f, 1f)
                    }
                    .background(colors.background.copy(alpha = 0.94f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { jumpGridOpen = false }
                    .padding(horizontal = metrics.screenHorizontalPadding, vertical = 28.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(metrics.gridGutter),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rows.forEach { rowKeys ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(metrics.gridGutter),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowKeys.forEach { key ->
                                val targetIndex = groupOffsets[key.lowercase()]
                                val available = targetIndex != null
                                Box(
                                    contentAlignment = Alignment.BottomStart,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .metroTilt(enabled = available, maxAngleDegrees = 7f)
                                        .background(
                                            if (available) colors.accent
                                            else colors.surfaceElevated.copy(alpha = 0.65f)
                                        )
                                        .clickable(
                                            enabled = available,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            jumpGridOpen = false
                                            if (targetIndex != null) {
                                                scope.launch {
                                                    listState.scrollToItem(targetIndex)
                                                }
                                            }
                                        }
                                        .padding(start = 10.dp, bottom = 6.dp)
                                ) {
                                    MetroText(
                                        text = key,
                                        style = MetroTheme.typography.listTitle,
                                        color = if (available) colors.onAccent else colors.foregroundMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
