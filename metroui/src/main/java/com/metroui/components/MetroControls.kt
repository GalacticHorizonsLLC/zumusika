package com.metroui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metroui.motion.LocalMetroContinuum
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.motion.metroTurnstileEnter
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Sharp-cornered Windows Phone rectangular button (0dp radius, 2dp solid border).
 */
@Composable
fun MetroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentFilled: Boolean = false
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg = when {
        !enabled -> Color.Transparent
        pressed -> colors.accent
        accentFilled -> colors.accent
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> colors.foregroundMuted
        pressed -> colors.onAccent
        accentFilled -> colors.onAccent
        else -> colors.foreground
    }
    val border = when {
        !enabled -> colors.foregroundMuted
        pressed || accentFilled -> colors.accent
        else -> colors.chromeBorder
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 96.dp, minHeight = metrics.touchTargetMin)
            .metroTilt(enabled = enabled, maxAngleDegrees = 5f, pressScale = 0.96f)
            .background(bg)
            .border(metrics.borderWidth, border)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        MetroText(
            text = text.lowercase(),
            style = MetroTheme.typography.button,
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * Iconic Windows Phone sliding rectangular ToggleSwitch with header and On/Off label.
 */
@Composable
fun MetroToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 42.dp else 0.dp,
        animationSpec = tween(180, easing = MetroCurves.FastOutSlowInMetro),
        label = "metroToggleThumb"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
    ) {
        if (!label.isNullOrBlank()) {
            MetroText(
                text = label.lowercase(),
                style = MetroTheme.typography.listTitle,
                color = if (enabled) colors.foreground else colors.foregroundMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = metrics.touchTargetMin)
        ) {
            MetroText(
                text = if (checked) "On" else "Off",
                style = MetroTheme.typography.body,
                color = if (enabled) colors.foregroundSecondary else colors.foregroundMuted
            )

            // 56x24 rectangular switch track + sharp rectangular sliding thumb
            Box(
                modifier = Modifier.size(width = 58.dp, height = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 2.dp)
                        .border(metrics.borderWidth, if (enabled) colors.chromeBorder else colors.foregroundMuted)
                        .padding(3.dp)
                        .background(
                            if (checked) {
                                if (enabled) colors.accent else colors.foregroundMuted
                            } else {
                                Color.Transparent
                            }
                        )
                )
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffset)
                        .size(width = 16.dp, height = 24.dp)
                        .background(if (enabled) colors.foreground else colors.foregroundMuted)
                        .border(1.5.dp, colors.background)
                )
            }
        }
    }
}

/**
 * Windows Phone sharp 2dp square CheckBox with >= 48dp touch target.
 */
@Composable
fun MetroCheckBox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = metrics.touchTargetMin)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        val boxBorder = when {
            !enabled -> colors.foregroundMuted
            checked -> colors.accent
            else -> colors.chromeBorder
        }
        val boxFill = if (checked && enabled) colors.accent else if (checked) colors.foregroundMuted else Color.Transparent

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .background(boxFill)
                .border(metrics.borderWidth, boxBorder)
        ) {
            if (checked) {
                val markColor = if (enabled) colors.onAccent else colors.background
                Canvas(modifier = Modifier.size(14.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.80f)
                        lineTo(size.width * 0.86f, size.height * 0.22f)
                    }
                    drawPath(
                        path = path,
                        color = markColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
                    )
                }
            }
        }

        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(14.dp))
            MetroText(
                text = label.lowercase(),
                style = MetroTheme.typography.body,
                color = if (enabled) colors.foreground else colors.foregroundMuted
            )
        }
    }
}

/**
 * Windows Phone 2dp crisp circle RadioButton with >= 48dp touch target.
 */
@Composable
fun MetroRadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = metrics.touchTargetMin)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
    ) {
        val ringColor = when {
            !enabled -> colors.foregroundMuted
            selected -> colors.accent
            else -> colors.chromeBorder
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .border(metrics.borderWidth, ringColor, CircleShape)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (enabled) colors.foreground else colors.foregroundMuted)
                )
            }
        }

        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(14.dp))
            MetroText(
                text = label.lowercase(),
                style = MetroTheme.typography.body,
                color = if (enabled) colors.foreground else colors.foregroundMuted
            )
        }
    }
}

/**
 * Flat Windows Phone horizontal Slider with sharp rectangular thumb.
 */
@Composable
fun MetroSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true
) {
    val colors = MetroTheme.colors
    val density = LocalDensity.current
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    BoxWithConstraints(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + ratio * (valueRange.endInclusive - valueRange.start))
                }
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + ratio * (valueRange.endInclusive - valueRange.start))
                }
            }
    ) {
        val thumbWidth = 10.dp
        val maxThumbTravelPx = with(density) { (maxWidth - thumbWidth).toPx().coerceAtLeast(1f) }
        val thumbXPx = fraction * maxThumbTravelPx

        // Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(colors.foreground.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(if (enabled) colors.accent else colors.foregroundMuted)
            )
        }

        // Sharp rectangular thumb
        Box(
            modifier = Modifier
                .offset(x = with(density) { thumbXPx.toDp() })
                .size(width = thumbWidth, height = 24.dp)
                .background(if (enabled) colors.foreground else colors.foregroundMuted)
        )
    }
}

/**
 * Flat rectangular Metro TextField with crisp 2dp focus border and Selawik typography.
 */
@Composable
fun MetroTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val borderColor = when {
        !enabled -> colors.foregroundMuted
        focused -> colors.accent
        else -> colors.chromeBorder.copy(alpha = 0.72f)
    }
    val boxBg = if (focused) {
        if (colors.isDark) Color(0xFF262626) else Color(0xFFFFFFFF)
    } else {
        colors.inputBackground
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            MetroText(
                text = label.lowercase(),
                style = MetroTheme.typography.listSubtitle,
                color = colors.foregroundSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            textStyle = MetroTheme.typography.body.copy(
                color = if (enabled) colors.foreground else colors.foregroundMuted
            ),
            cursorBrush = SolidColor(colors.accent),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            decorationBox = { inner ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = metrics.touchTargetMin)
                        .background(boxBg)
                        .border(metrics.borderWidth, borderColor)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        MetroText(
                            text = placeholder,
                            style = MetroTheme.typography.body,
                            color = colors.foregroundMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    inner()
                }
            }
        )
    }
}

/**
 * Determinate flat 4dp Metro progress bar.
 */
@Composable
fun MetroProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val colors = MetroTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(colors.foreground.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(colors.accent)
        )
    }
}

/**
 * Signature Windows Phone 5-dot chasing indeterminate progress indicator:
 * each square dot enters fast, slows at center, then accelerates off the right edge.
 */
@Composable
fun MetroIndeterminateDots(
    modifier: Modifier = Modifier,
    dotColor: Color = MetroTheme.colors.accent
) {
    val transition = rememberInfiniteTransition(label = "metroDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "metroDotsPhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val dotSize = 4.dp.toPx()
        val dotCount = 5
        val stagger = 0.065f

        for (i in 0 until dotCount) {
            val localT = (phase - i * stagger)
            if (localT in 0f..0.72f) {
                val u = (localT / 0.72f) * 2f - 1f // -1..1
                // Cubic easing slows through center (0) and whips cleanly at edges
                val progress = (u.pow(3) + 1f) * 0.5f
                val alpha = when {
                    localT < 0.08f -> localT / 0.08f
                    localT > 0.64f -> (0.72f - localT) / 0.08f
                    else -> 1f
                }.coerceIn(0f, 1f)

                val x = progress * (size.width - dotSize)
                val y = (size.height - dotSize) / 2f
                drawRect(
                    color = dotColor.copy(alpha = alpha),
                    topLeft = Offset(x, y),
                    size = androidx.compose.ui.geometry.Size(dotSize, dotSize)
                )
            }
        }
    }
}

@Immutable
data class MetroContextMenuItem(
    val id: String,
    val label: String,
    val onClick: () -> Unit
)

/**
 * Press-and-hold Windows Phone Context Menu capped at 5 secondary items.
 *
 * When [anchorBounds] is supplied, the menu flows smoothly out of the pressed item
 * (expanding downward below the row, or upward above it if near the bottom edge)
 * with Metro Turnstile/Escalator unfurling and Predictive Back collapse support.
 */
@Composable
fun MetroContextMenuHost(
    visible: Boolean,
    title: String?,
    items: List<MetroContextMenuItem>,
    onDismiss: () -> Unit,
    anchorBounds: Rect? = null
) {
    require(items.size <= MetroTheme.metrics.maxContextMenuItems) {
        "Metro ContextMenu supports at most ${MetroTheme.metrics.maxContextMenuItems} items."
    }

    val backProgress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (!visible) backProgress.snapTo(0f)
    }

    if (visible) {
        PredictiveBackHandler(enabled = true) { progress: Flow<BackEventCompat> ->
            try {
                progress.collect { event ->
                    backProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
                onDismiss()
            } catch (_: CancellationException) {
                backProgress.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val density = LocalDensity.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(130))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = colors.scrim.alpha * (1f - backProgress.value * 0.65f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val estMenuHeightPx = with(density) {
                (items.size * 52.dp.toPx()) + (if (!title.isNullOrBlank()) 38.dp.toPx() else 0f) + 28.dp.toPx()
            }
            val safeBottomLimitPx = containerHeightPx - with(density) { 88.dp.toPx() }

            val openDownward = if (anchorBounds == null) {
                true
            } else {
                (anchorBounds.bottom + estMenuHeightPx) <= safeBottomLimitPx ||
                    anchorBounds.top < estMenuHeightPx
            }

            val topOffsetPx = when {
                anchorBounds == null -> ((containerHeightPx - estMenuHeightPx) * 0.5f).coerceAtLeast(0f)
                openDownward -> anchorBounds.bottom.coerceIn(0f, (safeBottomLimitPx - estMenuHeightPx).coerceAtLeast(0f))
                else -> (anchorBounds.top - estMenuHeightPx).coerceAtLeast(with(density) { 40.dp.toPx() })
            }

            // Crisp accent bridge strip connecting the pressed control directly to the flowing menu
            if (anchorBounds != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.screenHorizontalPadding)
                        .offset {
                            val bridgeY = if (openDownward) anchorBounds.bottom - 3f else anchorBounds.top
                            IntOffset(x = 0, y = bridgeY.roundToInt())
                        }
                        .height(3.dp)
                        .background(colors.accent.copy(alpha = 1f - backProgress.value))
                )
            }

            val foldScale = 1f - 0.14f * backProgress.value
            val foldAlpha = (1f - 0.82f * backProgress.value).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.screenHorizontalPadding)
                    .offset { IntOffset(0, topOffsetPx.roundToInt()) }
                    .graphicsLayer {
                        cameraDistance = 14f * density.density
                        transformOrigin = TransformOrigin(0.5f, if (openDownward) 0f else 1f)
                        scaleY = foldScale
                        rotationX = (if (openDownward) -12f else 12f) * backProgress.value
                        alpha = foldAlpha
                    }
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = expandVertically(
                        animationSpec = tween(250, easing = MetroCurves.FastOutSlowInMetro),
                        expandFrom = if (openDownward) Alignment.Top else Alignment.Bottom
                    ) + fadeIn(tween(150)),
                    exit = shrinkVertically(
                        animationSpec = tween(180, easing = MetroCurves.TurnstileExitEasing),
                        shrinkTowards = if (openDownward) Alignment.Top else Alignment.Bottom
                    ) + fadeOut(tween(120))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceElevated)
                            .border(metrics.borderWidth, colors.chromeBorder)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(vertical = 10.dp)
                    ) {
                        if (!title.isNullOrBlank()) {
                            MetroText(
                                text = title.uppercase(),
                                style = MetroTheme.typography.eyebrow,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                            )
                        }
                        items.forEachIndexed { idx, item ->
                            MetroText(
                                text = item.label.lowercase(),
                                style = MetroTheme.typography.listTitle,
                                color = colors.foreground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .metroTurnstileEnter(
                                        index = idx,
                                        triggerKey = title ?: "menu",
                                        staggerDelayMs = 24,
                                        durationMs = 220,
                                        startAngleDegrees = 38f
                                    )
                                    .metroTilt(maxAngleDegrees = 3f, pressScale = 0.985f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onDismiss()
                                        item.onClick()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean boxless Metro typographic list item with optional 4dp left accent bar,
 * 3D touch-down tilt, tap, and optional press-and-hold action with anchor bounds.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MetroListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    meta: String? = null,
    showAccentStrip: Boolean = false,
    accentColor: Color = MetroTheme.colors.accent,
    continuumKey: String? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClickWithBounds: ((Rect) -> Unit)? = null,
    onLongClickWithBounds: ((Rect) -> Unit)? = null
) {
    val colors = MetroTheme.colors
    val metrics = MetroTheme.metrics
    val interactionSource = remember { MutableInteractionSource() }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val continuum = LocalMetroContinuum.current
    val titleStyle = MetroTheme.typography.listTitle
    val hideTitleForFlight = continuumKey != null && continuum?.isSourceHidden(continuumKey) == true

    val hasClick = onClick != null || onClickWithBounds != null
    val hasLongClick = onLongClick != null || onLongClickWithBounds != null

    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = metrics.touchTargetMin)
            .onGloballyPositioned { coords = it }
            .metroTilt(
                enabled = hasClick || hasLongClick,
                maxAngleDegrees = 4f,
                pressScale = 0.975f
            )
            .then(
                if (hasClick || hasLongClick) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            if (continuumKey != null && continuum != null) {
                                val tc = titleCoords
                                if (tc != null && tc.isAttached) {
                                    continuum.launch(
                                        key = continuumKey,
                                        text = title.lowercase(),
                                        sourceRect = tc.boundsInRoot(),
                                        sourceStyle = titleStyle,
                                        sourceColor = colors.foreground
                                    )
                                }
                            }
                            onClick?.invoke()
                            if (onClickWithBounds != null) {
                                coords?.takeIf { it.isAttached }?.let { onClickWithBounds(it.boundsInRoot()) }
                            }
                        },
                        onLongClick = if (hasLongClick) {
                            {
                                onLongClick?.invoke()
                                if (onLongClickWithBounds != null) {
                                    coords?.takeIf { it.isAttached }?.let { onLongClickWithBounds(it.boundsInRoot()) }
                                }
                            }
                        } else null
                    )
                } else {
                    Modifier
                }
            )
            .padding(vertical = 8.dp)
    ) {
        if (showAccentStrip) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, end = 12.dp)
                    .size(width = 4.dp, height = 28.dp)
                    .background(accentColor)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MetroText(
                    text = title,
                    style = titleStyle,
                    color = colors.foreground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .onGloballyPositioned { titleCoords = it }
                        .graphicsLayer { alpha = if (hideTitleForFlight) 0f else 1f }
                )
                if (!meta.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    MetroText(
                        text = meta,
                        style = MetroTheme.typography.caption,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                MetroText(
                    text = subtitle,
                    style = MetroTheme.typography.listSubtitle,
                    color = colors.foregroundSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
