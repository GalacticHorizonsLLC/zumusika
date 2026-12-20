package com.metroui.motion

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metroui.theme.MetroTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Motion constants reflecting Windows Phone / Metro choreography:
 * snappy exponential deceleration under the 500ms instant-feeling threshold.
 */
object MetroCurves {
    val FastOutSlowInMetro: Easing = CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.00f)
    val TurnstileExitEasing: Easing = CubicBezierEasing(0.55f, 0.00f, 0.85f, 0.25f)

    const val TURNSTILE_DURATION_MS = 340
    const val PAGE_DURATION_MS = 340
    const val ESCALATOR_DURATION_MS = 260
    const val TILT_PRESS_MS = 90
}

/**
 * 4-way navigation gravity model from Windows Phone motion specs:
 * Forward Into App, Backward Into App, Forward Out of App, Backward Out of App.
 */
enum class MetroNavDirection {
    ForwardIntoApp,
    BackwardIntoApp,
    ForwardOutOfApp,
    BackwardOutOfApp
}

/**
 * Authentic Windows Phone 3D touch-down perspective tilt.
 * Uses [PointerEventPass.Initial] so parent scrollable containers (Panorama/Pivot/LazyColumn)
 * and child clickables never conflict with drag or tap gestures.
 */
fun Modifier.metroTilt(
    enabled: Boolean = true,
    maxAngleDegrees: Float = 6.5f,
    pressScale: Float = 0.968f
): Modifier = composed {
    if (!enabled) return@composed this

    var size by remember { mutableStateOf(IntSize.Zero) }
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    var targetScale by remember { mutableFloatStateOf(1f) }

    val rotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = if (targetScale < 1f) {
            tween(MetroCurves.TILT_PRESS_MS, easing = MetroCurves.FastOutSlowInMetro)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "metroTiltRotX"
    )
    val rotY by animateFloatAsState(
        targetValue = targetRotY,
        animationSpec = if (targetScale < 1f) {
            tween(MetroCurves.TILT_PRESS_MS, easing = MetroCurves.FastOutSlowInMetro)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "metroTiltRotY"
    )
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (targetScale < 1f) {
            tween(MetroCurves.TILT_PRESS_MS, easing = MetroCurves.FastOutSlowInMetro)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "metroTiltScale"
    )

    this
        .onSizeChanged { size = it }
        .pointerInput(enabled) {
            val touchSlop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                while (true) {
                    val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                    val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                    val startPos = down.position

                    if (size.width > 0 && size.height > 0) {
                        val nx = ((startPos.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((startPos.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetRotX = -ny * maxAngleDegrees
                        targetRotY = nx * maxAngleDegrees
                        targetScale = pressScale
                    }

                    var released = false
                    while (!released) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed) {
                            released = true
                        } else {
                            val dist = hypot(
                                active.position.x - startPos.x,
                                active.position.y - startPos.y
                            )
                            if (dist > touchSlop) {
                                released = true
                            }
                        }
                    }

                    targetRotX = 0f
                    targetRotY = 0f
                    targetScale = 1f
                }
            }
        }
        .graphicsLayer {
            cameraDistance = 14f * density
            rotationX = rotX
            rotationY = rotY
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Staggered 3D Y-axis hinge swing ("Turnstile") along the left edge as items
 * enter a screen or list.
 */
fun Modifier.metroTurnstileEnter(
    index: Int,
    triggerKey: Any = Unit,
    staggerDelayMs: Int = 34,
    durationMs: Int = MetroCurves.TURNSTILE_DURATION_MS,
    startAngleDegrees: Float = 68f
): Modifier = composed {
    val angle = remember(triggerKey, index) { Animatable(startAngleDegrees) }
    val alpha = remember(triggerKey, index) { Animatable(0f) }

    LaunchedEffect(triggerKey, index) {
        angle.snapTo(startAngleDegrees)
        alpha.snapTo(0f)
        val clampedStagger = (index.coerceAtMost(10) * staggerDelayMs).toLong()
        if (clampedStagger > 0L) delay(clampedStagger)
        launch {
            angle.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMs, easing = MetroCurves.FastOutSlowInMetro)
            )
        }
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween((durationMs * 0.65f).toInt(), easing = MetroCurves.FastOutSlowInMetro)
            )
        }
    }

    this.graphicsLayer {
        cameraDistance = 16f * density
        transformOrigin = TransformOrigin(0f, 0.5f)
        rotationY = angle.value
        this.alpha = alpha.value
    }
}

/**
 * 4-way directional page host implementing Metro's forward/backward spatial transitions
 * under 400ms.
 */
@Composable
fun <T> MetroAnimatedPageHost(
    targetState: T,
    direction: MetroNavDirection,
    modifier: Modifier = Modifier,
    skipTransition: Boolean = false,
    contentKey: (T) -> Any = { it as Any },
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        contentKey = contentKey,
        transitionSpec = {
            if (skipTransition) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                metroPageTransitionSpec(direction)
            }
        },
        label = "MetroAnimatedPageHost"
    ) { state ->
        content(state)
    }
}

/**
 * Metro-native Android Predictive Back navigation host.
 *
 * Keeps backstack routes persistently keyed in a Z-ordered container so starting
 * or committing a back swipe performs purely GPU-accelerated graphicsLayer transforms
 * with zero recomposition, zero Turnstile re-triggering, and opaque separation
 * between incoming and outgoing screens.
 */
@Composable
fun <T> MetroPredictiveBackHost(
    backStack: List<T>,
    @Suppress("UNUSED_PARAMETER") direction: MetroNavDirection,
    onBackCommit: () -> Unit,
    modifier: Modifier = Modifier,
    contentKey: (T) -> Any = { it as Any },
    content: @Composable (T) -> Unit
) {
    val progressAnim = remember { Animatable(0f) }
    var inPredictiveSwipe by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val rootKey = remember(backStack.firstOrNull()?.let(contentKey)) {
        backStack.firstOrNull()?.let(contentKey)
    }
    val continuumController = LocalMetroContinuum.current ?: remember { MetroContinuumController() }

    if (backStack.size > 1) {
        PredictiveBackHandler(enabled = true) { progress: Flow<BackEventCompat> ->
            continuumController.cancel()
            inPredictiveSwipe = true
            try {
                progress.collect { backEvent ->
                    swipeEdge = backEvent.swipeEdge
                    progressAnim.snapTo(backEvent.progress.coerceIn(0f, 1f))
                }
                if (progressAnim.value < 0.99f) {
                    progressAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(110, easing = MetroCurves.FastOutSlowInMetro)
                    )
                }
                onBackCommit()
                inPredictiveSwipe = false
                progressAnim.snapTo(0f)
            } catch (_: CancellationException) {
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                inPredictiveSwipe = false
            }
        }
    }

    val colors = MetroTheme.colors
    val p = progressAnim.value
    val isSwiping = inPredictiveSwipe && backStack.size > 1 && p > 0f
    val edgeSign = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    val lastIdx = backStack.lastIndex
    val hasContinuumFlight = continuumController.activeFlight != null

    CompositionLocalProvider(LocalMetroContinuum provides continuumController) {
        Box(modifier = modifier.fillMaxSize()) {
            backStack.forEachIndexed { index, route ->
                val routeKey = contentKey(route)
                key(routeKey) {
                    val isTop = index == lastIdx
                    val isPrior = index == lastIdx - 1
                    val enterAnim = remember {
                        Animatable(if (routeKey == rootKey) 1f else 0f)
                    }

                    LaunchedEffect(Unit) {
                        if (enterAnim.value < 1f) {
                            enterAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = MetroCurves.PAGE_DURATION_MS,
                                    easing = MetroCurves.FastOutSlowInMetro
                                )
                            )
                        }
                    }

                    val isEntering = isTop && enterAnim.value < 1f
                    val shouldDraw = isTop || (isPrior && (isSwiping || (lastIdx >= 1 && enterAnim.value < 1f)))

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                if (shouldDraw) {
                                    drawContent()
                                }
                            }
                            .graphicsLayer {
                                cameraDistance = 18f * density
                                when {
                                    isTop && isSwiping -> {
                                        transformOrigin = TransformOrigin(
                                            pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else 0f,
                                            pivotFractionY = 0.5f
                                        )
                                        val s = 1f - 0.06f * p
                                        scaleX = s
                                        scaleY = s
                                        rotationY = -edgeSign * 14f * p
                                        translationX = edgeSign * size.width * 0.62f * p
                                        alpha = if (p > 0.88f) ((1f - p) / 0.12f).coerceIn(0f, 1f) else 1f
                                    }
                                    isTop && isEntering -> {
                                        val t = enterAnim.value
                                        translationX = if (hasContinuumFlight) 0f else size.width * 0.14f * (1f - t)
                                        alpha = (t / 0.65f).coerceIn(0f, 1f)
                                    }
                                    isPrior && isSwiping -> {
                                        val s = 0.94f + 0.06f * p
                                        scaleX = s
                                        scaleY = s
                                        translationX = -edgeSign * 26.dp.toPx() * (1f - p)
                                        alpha = 1f
                                    }
                                    else -> {
                                        alpha = if (isTop) 1f else 0f
                                    }
                                }
                            }
                            .background(colors.background)
                            .then(
                                if (isTop && isSwiping) {
                                    Modifier.border(1.dp, colors.subtleDivider)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        content(route)

                        if (!isTop) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isPrior && isSwiping) {
                                            Modifier.background(colors.background.copy(alpha = 0.42f * (1f - p)))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent().changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            MetroContinuumOverlay(controller = continuumController)
        }
    }
}

private fun metroPageTransitionSpec(direction: MetroNavDirection): ContentTransform {
    val duration = MetroCurves.PAGE_DURATION_MS
    val forward = direction == MetroNavDirection.ForwardIntoApp ||
        direction == MetroNavDirection.ForwardOutOfApp
    val enterSlideFactor = if (forward) 0.14f else -0.14f
    val exitSlideFactor = if (forward) -0.10f else 0.14f

    val enter = slideInHorizontally(
        animationSpec = tween(duration, easing = MetroCurves.FastOutSlowInMetro),
        initialOffsetX = { (it * enterSlideFactor).toInt() }
    ) + fadeIn(
        animationSpec = tween((duration * 0.8f).toInt(), easing = MetroCurves.FastOutSlowInMetro)
    )

    val exit = slideOutHorizontally(
        animationSpec = tween((duration * 0.72f).toInt(), easing = MetroCurves.TurnstileExitEasing),
        targetOffsetX = { (it * exitSlideFactor).toInt() }
    ) + fadeOut(
        animationSpec = tween((duration * 0.6f).toInt(), easing = MetroCurves.TurnstileExitEasing)
    )

    return enter togetherWith exit
}
