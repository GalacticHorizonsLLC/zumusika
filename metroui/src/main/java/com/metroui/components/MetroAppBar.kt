package com.metroui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.metroui.icons.MetroIcons
import com.metroui.motion.MetroCurves
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class MetroAppBarButton(
    val id: String,
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val enabled: Boolean = true,
    /**
     * Optional custom glyph drawn inside the circular ring instead of [iconRes]
     * (for live content such as a calendar "today" button showing the date).
     * Receives the effective tint color.
     */
    val iconContent: (@Composable (tint: Color) -> Unit)? = null,
    val onClick: () -> Unit
)

@Immutable
data class MetroAppBarMenuItem(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Bottom Application Bar docked for one-handed reachability.
 *
 * Rules:
 * - Only renders when [buttons] is non-empty (no buttons = no bottom bar and no 3-dots menu).
 * - Holds 1–4 circular geometric Material Symbols icon buttons.
 * - Uses vertical 3-dots overflow ([MetroIcons.MoreVert]) consistent with Android conventions
 *   whenever [menuItems] is non-empty.
 * - Opens/closes smoothly by tapping the overflow button OR swiping up/down anywhere on the bar,
 *   with Predictive Back support when expanded.
 */
@Composable
fun MetroAppBar(
    buttons: List<MetroAppBarButton>,
    menuItems: List<MetroAppBarMenuItem> = emptyList(),
    modifier: Modifier = Modifier,
    containerColor: Color = MetroTheme.colors.appBarBackground,
    contentColor: Color = MetroTheme.colors.foreground,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null
) {
    if (buttons.isEmpty()) return

    require(buttons.size <= MetroTheme.metrics.maxAppBarButtons) {
        "MetroAppBar supports at most ${MetroTheme.metrics.maxAppBarButtons} icon buttons (got ${buttons.size})."
    }

    var internalExpanded by remember { mutableStateOf(false) }
    val isExpanded = expanded ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = { next ->
        internalExpanded = next
        onExpandedChange?.invoke(next)
    }

    val scope = rememberCoroutineScope()
    val expandAnim = remember { Animatable(if (isExpanded) 1f else 0f) }
    var drawerHeightPx by remember { mutableFloatStateOf(240f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isExpanded) {
        if (!isDragging) {
            val target = if (isExpanded) 1f else 0f
            expandAnim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = if (isExpanded) MetroCurves.ESCALATOR_DURATION_MS else 200,
                    easing = if (isExpanded) MetroCurves.FastOutSlowInMetro else MetroCurves.TurnstileExitEasing
                )
            )
        }
    }

    if (isExpanded) {
        PredictiveBackHandler(enabled = true) { progress: Flow<BackEventCompat> ->
            try {
                progress.collect { event ->
                    expandAnim.snapTo((1f - event.progress).coerceIn(0f, 1f))
                }
                setExpanded(false)
                expandAnim.animateTo(0f, tween(140, easing = MetroCurves.TurnstileExitEasing))
            } catch (_: CancellationException) {
                expandAnim.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                )
            }
        }
    }

    val metrics = MetroTheme.metrics
    val f = expandAnim.value.coerceIn(0f, 1f)
    val labelAlpha = ((f - 0.15f) / 0.65f).coerceIn(0f, 1f)
    val barHeight = lerp(metrics.appBarHeight, 86.dp, f)
    val barTopPadding = lerp(0.dp, 8.dp, f)
    val canExpand = menuItems.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (canExpand) {
                    Modifier.pointerInput(drawerHeightPx) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDragging = true
                                lastDragDelta = 0f
                            },
                            onDragCancel = {
                                isDragging = false
                                val targetExpanded = expandAnim.value >= 0.45f
                                setExpanded(targetExpanded)
                                scope.launch {
                                    expandAnim.animateTo(
                                        targetValue = if (targetExpanded) 1f else 0f,
                                        animationSpec = tween(190, easing = MetroCurves.FastOutSlowInMetro)
                                    )
                                }
                            },
                            onDragEnd = {
                                isDragging = false
                                val openIntent = when {
                                    lastDragDelta < -4f -> true
                                    lastDragDelta > 4f -> false
                                    else -> expandAnim.value >= 0.40f
                                }
                                setExpanded(openIntent)
                                scope.launch {
                                    expandAnim.animateTo(
                                        targetValue = if (openIntent) 1f else 0f,
                                        animationSpec = tween(
                                            durationMillis = if (openIntent) MetroCurves.ESCALATOR_DURATION_MS else 200,
                                            easing = if (openIntent) MetroCurves.FastOutSlowInMetro else MetroCurves.TurnstileExitEasing
                                        )
                                    )
                                }
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            lastDragDelta = dragAmount
                            val denom = drawerHeightPx.coerceAtLeast(120f)
                            val next = (expandAnim.value - (dragAmount / denom)).coerceIn(0f, 1f)
                            scope.launch { expandAnim.snapTo(next) }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .background(containerColor)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = barTopPadding)
                .height(barHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                buttons.forEachIndexed { idx, button ->
                    if (idx > 0) Spacer(modifier = Modifier.width(18.dp))
                    MetroAppBarCircleAction(
                        button = button,
                        contentColor = contentColor,
                        labelFraction = f,
                        labelAlpha = labelAlpha,
                        onInvoke = {
                            button.onClick()
                            setExpanded(false)
                        }
                    )
                }
            }

            if (canExpand) {
                MetroVerticalOverflowButton(
                    color = contentColor,
                    onClick = { setExpanded(!isExpanded) },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                )
            }
        }

        if (canExpand) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        if (placeable.height > 0) {
                            drawerHeightPx = placeable.height.toFloat()
                        }
                        val visibleHeight = (placeable.height * f).roundToInt().coerceIn(0, placeable.height)
                        layout(placeable.width, visibleHeight) {
                            placeable.placeRelative(0, 0)
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.screenHorizontalPadding)
                        .padding(top = 6.dp, bottom = 18.dp)
                        .graphicsLayer { alpha = (f * 1.15f).coerceIn(0f, 1f) },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    menuItems.forEach { item ->
                        MetroText(
                            text = item.label.lowercase(),
                            style = MetroTheme.typography.appBarMenuItem,
                            color = if (item.enabled) contentColor else contentColor.copy(alpha = 0.35f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .metroTilt(enabled = item.enabled, maxAngleDegrees = 3f, pressScale = 0.985f)
                                .clickable(
                                    enabled = item.enabled && f > 0.5f,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    setExpanded(false)
                                    item.onClick()
                                }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroAppBarCircleAction(
    button: MetroAppBarButton,
    contentColor: Color,
    labelFraction: Float,
    labelAlpha: Float,
    onInvoke: () -> Unit
) {
    val effectiveColor = if (button.enabled) contentColor else contentColor.copy(alpha = 0.35f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .metroTilt(enabled = button.enabled, maxAngleDegrees = 7f, pressScale = 0.94f)
            .clickable(
                enabled = button.enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onInvoke
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(MetroTheme.metrics.appBarIconButtonSize)
                .clip(CircleShape)
                .border(1.75.dp, effectiveColor, CircleShape)
        ) {
            val custom = button.iconContent
            if (custom != null) {
                custom(effectiveColor)
            } else {
                Image(
                    painter = painterResource(id = button.iconRes),
                    contentDescription = button.label,
                    colorFilter = ColorFilter.tint(effectiveColor),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        if (labelFraction > 0.02f) {
            Box(
                modifier = Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val h = (placeable.height * labelFraction).roundToInt().coerceIn(0, placeable.height)
                        layout(placeable.width, h) {
                            placeable.placeRelative(0, 0)
                        }
                    }
            ) {
                MetroText(
                    text = button.label.lowercase(),
                    style = MetroTheme.typography.appBarLabel,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * labelAlpha),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun MetroVerticalOverflowButton(
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .metroTilt(maxAngleDegrees = 6f, pressScale = 0.94f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Image(
            painter = painterResource(id = MetroIcons.MoreVert),
            contentDescription = "more options",
            colorFilter = ColorFilter.tint(color),
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * Root Metro layout host combining full-bleed content, optional Swiss grid overlay,
 * and bottom Application Bar (only shown when [appBarButtons] is non-empty).
 */
@Composable
fun MetroScaffold(
    modifier: Modifier = Modifier,
    showSwissGridOverlay: Boolean = false,
    appBarButtons: List<MetroAppBarButton> = emptyList(),
    appBarMenuItems: List<MetroAppBarMenuItem> = emptyList(),
    showAppBar: Boolean = appBarButtons.isNotEmpty(),
    appBarContainerColor: Color = MetroTheme.colors.appBarBackground,
    appBarContentColor: Color = MetroTheme.colors.foreground,
    content: @Composable (bottomBarPadding: Dp) -> Unit
) {
    var barExpanded by remember { mutableStateOf(false) }
    val metrics = MetroTheme.metrics
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val barVisible = showAppBar && appBarButtons.isNotEmpty() && !imeVisible

    val reservedBottom = if (barVisible) metrics.appBarHeight else 0.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MetroTheme.colors.background)
    ) {
        content(reservedBottom)

        MetroSwissGridOverlay(visible = showSwissGridOverlay)

        AnimatedVisibility(
            visible = barExpanded && barVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MetroTheme.colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { barExpanded = false }
            )
        }

        if (barVisible) {
            MetroAppBar(
                buttons = appBarButtons,
                menuItems = appBarMenuItems,
                containerColor = appBarContainerColor,
                contentColor = appBarContentColor,
                expanded = barExpanded,
                onExpandedChange = { barExpanded = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
