package com.metroui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.lerp as lerpDp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@Immutable
data class ContinuumFlightRequest(
    val id: Long,
    val key: String,
    val text: String,
    val sourceRect: Rect,
    val sourceStyle: TextStyle,
    val sourceColor: Color
)

@Immutable
data class ContinuumTargetInfo(
    val rect: Rect,
    val style: TextStyle,
    val color: Color,
    val maxLines: Int
)

/**
 * Coordinates Windows Phone "Continuum" shared-text zoom transitions where the tapped
 * button/row label lifts and zooms smoothly into the destination page's header title.
 */
class MetroContinuumController {
    var activeFlight by mutableStateOf<ContinuumFlightRequest?>(null)
        internal set

    var landedKey by mutableStateOf<String?>(null)
        internal set

    internal val targets = mutableStateMapOf<String, ContinuumTargetInfo>()
    private var nextId = 1L

    fun launch(
        key: String,
        text: String,
        sourceRect: Rect,
        sourceStyle: TextStyle,
        sourceColor: Color
    ) {
        if (sourceRect.width <= 0f || sourceRect.height <= 0f) return
        landedKey = null
        activeFlight = ContinuumFlightRequest(
            id = nextId++,
            key = key,
            text = text,
            sourceRect = sourceRect,
            sourceStyle = sourceStyle,
            sourceColor = sourceColor
        )
    }

    fun registerTarget(
        key: String,
        rect: Rect,
        style: TextStyle,
        color: Color,
        maxLines: Int
    ) {
        targets[key] = ContinuumTargetInfo(rect, style, color, maxLines)
    }

    fun unregisterTarget(key: String) {
        targets.remove(key)
        if (activeFlight?.key == key) {
            activeFlight = null
        }
        if (landedKey == key) {
            landedKey = null
        }
    }

    fun isTargetHidden(key: String): Boolean {
        val flight = activeFlight ?: return false
        return flight.key == key && landedKey != key
    }

    fun isSourceHidden(key: String): Boolean {
        val flight = activeFlight ?: return false
        return flight.key == key
    }

    fun cancel() {
        activeFlight = null
        landedKey = null
    }
}

val LocalMetroContinuum = staticCompositionLocalOf<MetroContinuumController?> { null }

/**
 * Overlay host rendering the flying/zooming Continuum text ghost above navigation transitions.
 */
@Composable
fun MetroContinuumOverlay(
    controller: MetroContinuumController,
    modifier: Modifier = Modifier
) {
    val flight = controller.activeFlight
    var settledTarget by remember(flight?.id) { mutableStateOf<ContinuumTargetInfo?>(null) }
    val progress = remember(flight?.id) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(flight?.id) {
        if (flight == null) return@LaunchedEffect

        val target = withTimeoutOrNull(250L) {
            snapshotFlow { controller.targets[flight.key] }
                .filterNotNull()
                .first()
        }

        if (target == null || target.rect.width <= 0f) {
            controller.cancel()
            return@LaunchedEffect
        }

        settledTarget = target
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 380,
                easing = MetroCurves.FastOutSlowInMetro
            )
        )
        controller.landedKey = flight.key
        controller.activeFlight = null
    }

    if (flight == null) return

    val target = settledTarget
    val p = progress.value

    Box(modifier = modifier.fillMaxSize()) {
        if (target == null) {
            // Brief frame-0 hold at exact source position while destination measures
            val sourceWidthDp = with(density) { flight.sourceRect.width.toDp() }
            BasicText(
                text = flight.text,
                style = flight.sourceStyle.copy(color = flight.sourceColor),
                modifier = Modifier
                    .width(sourceWidthDp)
                    .offset {
                        IntOffset(
                            flight.sourceRect.left.roundToInt(),
                            flight.sourceRect.top.roundToInt()
                        )
                    }
            )
        } else {
            val srcFontPx = flight.sourceStyle.fontSize.value.coerceAtLeast(12f)
            val dstFontPx = target.style.fontSize.value.coerceAtLeast(12f)
            val startScale = (srcFontPx / dstFontPx).coerceIn(0.25f, 1.5f)
            val currentScale = startScale + (1f - startScale) * p

            val dx = target.rect.left - flight.sourceRect.left
            val dy = target.rect.top - flight.sourceRect.top
            val currentX = flight.sourceRect.left + dx * p
            val currentY = flight.sourceRect.top + dy * p

            val srcWidthDp = with(density) { (flight.sourceRect.width / startScale).toDp() }
            val dstWidthDp = with(density) { target.rect.width.toDp() }
            val currentWidthDp = lerpDp(srcWidthDp, dstWidthDp, p)
            val currentColor = lerp(flight.sourceColor, target.color, (p * 1.4f).coerceIn(0f, 1f))

            BasicText(
                text = flight.text,
                style = target.style.copy(color = currentColor),
                maxLines = target.maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .width(currentWidthDp)
                    .offset { IntOffset(currentX.roundToInt(), currentY.roundToInt()) }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = currentScale
                        scaleY = currentScale
                    }
            )
        }
    }
}
