package com.metroui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.delay

/**
 * Windows Phone 7.8 / 8 Live Tile sizes on a 4-column grid:
 * - Small (1x1)
 * - Medium (2x2)
 * - Wide (4x2)
 */
enum class MetroTileSize(val columnSpan: Int, val rowUnits: Int) {
    Small(1, 1),
    Medium(2, 2),
    Wide(4, 2)
}

/**
 * Sharp-cornered (0dp radius) Metro Live Tile supporting:
 * - Material Symbols Sharp iconography tinted to [contentColor]
 * - Optional count indicator ("Glance and Go")
 * - Optional live front/back flip-slide updates on a gentle staggered cadence
 * - Tactile 3D touch-down perspective tilt via [metroTilt]
 */
@Composable
fun MetroLiveTile(
    title: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: MetroTileSize = MetroTileSize.Medium,
    tileColor: Color = MetroTheme.colors.accent,
    contentColor: Color = MetroTheme.colors.onAccent,
    count: String? = null,
    backHeadline: String? = null,
    backBody: String? = null,
    flipIntervalMs: Long = 5200L,
    initialDelayMs: Long = 1600L
) {
    var showBack by remember(backHeadline, backBody) { mutableStateOf(false) }

    LaunchedEffect(backHeadline, backBody, flipIntervalMs) {
        if (backHeadline != null || backBody != null) {
            delay(initialDelayMs)
            while (true) {
                delay(flipIntervalMs)
                showBack = !showBack
            }
        } else {
            showBack = false
        }
    }

    Box(
        modifier = modifier
            .metroTilt(maxAngleDegrees = 7f, pressScale = 0.96f)
            .background(tileColor)
            .clipToBounds()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        AnimatedContent(
            targetState = showBack,
            transitionSpec = {
                (slideInVertically(
                    animationSpec = tween(380, easing = MetroCurves.FastOutSlowInMetro),
                    initialOffsetY = { if (targetState) it else -it }
                ) + fadeIn(tween(240))) togetherWith
                    (slideOutVertically(
                        animationSpec = tween(320, easing = MetroCurves.FastOutSlowInMetro),
                        targetOffsetY = { if (targetState) -it else it }
                    ) + fadeOut(tween(180)))
            },
            label = "liveTileFlip"
        ) { isBack ->
            if (!isBack || (backHeadline == null && backBody == null)) {
                TileFrontFace(
                    title = title,
                    iconRes = iconRes,
                    size = size,
                    contentColor = contentColor,
                    count = count
                )
            } else {
                TileBackFace(
                    title = title,
                    headline = backHeadline,
                    body = backBody,
                    contentColor = contentColor
                )
            }
        }
    }
}

@Composable
private fun TileFrontFace(
    title: String,
    @DrawableRes iconRes: Int,
    size: MetroTileSize,
    contentColor: Color,
    count: String?
) {
    val iconSize = when (size) {
        MetroTileSize.Small -> 32.dp
        MetroTileSize.Medium -> 48.dp
        MetroTileSize.Wide -> 54.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        Image(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier
                .size(if (size == MetroTileSize.Small && count != null) 24.dp else iconSize)
                .align(
                    when {
                        size == MetroTileSize.Small && count != null -> Alignment.TopStart
                        count != null && size != MetroTileSize.Small -> Alignment.CenterStart
                        else -> Alignment.Center
                    }
                )
        )

        if (count != null) {
            MetroText(
                text = count,
                style = if (size == MetroTileSize.Small) {
                    MetroTheme.typography.listTitle
                } else {
                    MetroTheme.typography.tileCount
                },
                color = contentColor,
                maxLines = 1,
                modifier = Modifier.align(
                    if (size == MetroTileSize.Small) Alignment.BottomEnd else Alignment.TopEnd
                )
            )
        }

        if (size != MetroTileSize.Small) {
            MetroText(
                text = title.lowercase(),
                style = MetroTheme.typography.tileTitle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TileBackFace(
    title: String,
    headline: String?,
    body: String?,
    contentColor: Color
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Column {
            if (!headline.isNullOrBlank()) {
                MetroText(
                    text = headline,
                    style = MetroTheme.typography.sectionHeader,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (!body.isNullOrBlank()) {
                MetroText(
                    text = body,
                    style = MetroTheme.typography.caption,
                    color = contentColor.copy(alpha = 0.92f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            MetroText(
                text = title.lowercase(),
                style = MetroTheme.typography.tileTitle,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
