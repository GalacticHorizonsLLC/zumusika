package com.metroui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metroui.motion.LocalMetroContinuum
import com.metroui.theme.MetroTheme

/**
 * Core typographic text primitive wired directly to Selawik & MetroTheme foregrounds.
 */
@Composable
fun MetroText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MetroTheme.typography.body,
    color: Color = MetroTheme.colors.foreground,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
        softWrap = softWrap
    )
}

/**
 * Standard Metro detail-page header:
 * ALL-CAPS app/section eyebrow above a large Light lowercase page title.
 *
 * When [continuumKey] matches the launching element's key, the destination title
 * automatically receives the zooming Continuum text transition.
 */
@Composable
fun MetroPageHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    continuumKey: String? = null,
    maxTitleLines: Int = 2
) {
    val metrics = MetroTheme.metrics
    val colors = MetroTheme.colors
    val titleStyle = MetroTheme.typography.pageTitle
    val continuum = LocalMetroContinuum.current

    if (continuumKey != null && continuum != null) {
        DisposableEffect(continuumKey) {
            onDispose { continuum.unregisterTarget(continuumKey) }
        }
    }

    val isHiddenForFlight = continuumKey != null && continuum?.isTargetHidden(continuumKey) == true

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.screenHorizontalPadding)
            .padding(top = 12.dp, bottom = 16.dp)
    ) {
        MetroText(
            text = eyebrow.uppercase(),
            style = MetroTheme.typography.eyebrow,
            color = colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        MetroText(
            text = title.lowercase(),
            style = titleStyle,
            color = colors.foreground,
            maxLines = maxTitleLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    if (continuumKey != null && continuum != null && coords.isAttached) {
                        continuum.registerTarget(
                            key = continuumKey,
                            rect = coords.boundsInRoot(),
                            style = titleStyle,
                            color = colors.foreground,
                            maxLines = maxTitleLines
                        )
                    }
                }
                .graphicsLayer {
                    alpha = if (isHiddenForFlight) 0f else 1f
                }
        )
    }
}

/**
 * Optional non-interactive Swiss 4-column grid inspector overlay to verify alignment,
 * outer margins, and gutters against Metro's Josef Müller-Brockmann grid rules.
 */
@Composable
fun MetroSwissGridOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val metrics = MetroTheme.metrics
    val guideColor = MetroTheme.colors.accent.copy(alpha = 0.14f)
    val lineColor = MetroTheme.colors.accent.copy(alpha = 0.45f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val marginPx = metrics.screenHorizontalPadding.toPx()
        val gutterPx = metrics.gridGutter.toPx()
        val cols = metrics.gridColumns
        val usableWidth = (size.width - marginPx * 2f - gutterPx * (cols - 1)).coerceAtLeast(0f)
        val colWidth = usableWidth / cols

        for (col in 0 until cols) {
            val left = marginPx + col * (colWidth + gutterPx)
            drawRect(
                color = guideColor,
                topLeft = Offset(left, 0f),
                size = androidx.compose.ui.geometry.Size(colWidth, size.height)
            )
            drawLine(
                color = lineColor,
                start = Offset(left, 0f),
                end = Offset(left, size.height),
                strokeWidth = 1f
            )
        }
        drawLine(
            color = lineColor,
            start = Offset(size.width - marginPx, 0f),
            end = Offset(size.width - marginPx, size.height),
            strokeWidth = 1f
        )
    }
}
