package com.shadowrocket.android.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Shared iOS-calibrated spring & easing curves (60/120Hz smooth, zero sluggishness).
 */
object IosMotion {
    val NavSlideDurationMs = 300
    val NavEasing: Easing = CubicBezierEasing(0.28f, 0.11f, 0.25f, 1.0f)

    fun <T> navSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.94f,
        stiffness = 380f
    )

    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 500f
    )

    fun <T> bouncySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.65f,
        stiffness = 460f
    )

    fun <T> swipeSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 440f
    )
}

/**
 * Authentic iOS UINavigationController container for Phone layout:
 * - Push from right with 28% parallax + subtle dim scrim + soft left-edge shadow
 * - Modal routes (e.g. QR Scanner / QR Share) slide up smoothly from the bottom
 * - Interactive left-edge swipe-back gesture with live parallax & spring settle
 */
@Composable
fun <T : Any> IosNavigationHost(
    stack: List<T>,
    isModalRoute: (T) -> Boolean,
    onPop: () -> Unit,
    rootContent: @Composable () -> Unit,
    routeContent: @Composable (route: T, onPop: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val edgeWidthPx = with(density) { 28.dp.toPx() }

        val topRoute = stack.lastOrNull()
        val isTopModal = topRoute != null && isModalRoute(topRoute)

        // Track interactive drag progress [0f..1f] for the top pushed screen
        val dragOffsetPx = remember(stack.size, topRoute) { Animatable(0f) }
        var isDraggingBack by remember(stack.size, topRoute) { mutableStateOf(false) }

        // Animate root parallax when stack is non-empty
        val targetRootProgress = if (stack.isNotEmpty() && !isTopModal) {
            (1f - (dragOffsetPx.value / widthPx)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val rootParallaxProgress by animateFloatAsState(
            targetValue = targetRootProgress,
            animationSpec = if (isDraggingBack) snap() else tween(
                durationMillis = IosMotion.NavSlideDurationMs,
                easing = IosMotion.NavEasing
            ),
            label = "rootParallax"
        )

        val modalDimProgress by animateFloatAsState(
            targetValue = if (isTopModal) 1f else 0f,
            animationSpec = tween(durationMillis = 260, easing = IosMotion.NavEasing),
            label = "modalDim"
        )

        // 1. Root layer (Main Tab Screen + iOS Tab Bar)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -widthPx * 0.26f * rootParallaxProgress
                    val modalScale = 1f - 0.03f * modalDimProgress
                    scaleX = modalScale
                    scaleY = modalScale
                }
        ) {
            rootContent()
            val scrimAlpha = (0.14f * rootParallaxProgress).coerceAtLeast(0.22f * modalDimProgress)
            if (scrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                )
            }
        }

        // 2. Underneath stack layers (when stack depth > 1, keep previous route visible during edge-swipe)
        if (stack.size >= 2) {
            val prevRoute = stack[stack.lastIndex - 1]
            val prevParallax = if (!isTopModal) {
                (1f - (dragOffsetPx.value / widthPx)).coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -widthPx * 0.26f * prevParallax
                    }
            ) {
                routeContent(prevRoute, onPop)
                if (prevParallax > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.14f * prevParallax))
                    )
                }
            }
        }

        // 3. Animated Top SubRoute with Push/Pop or Modal Slide-Up + Interactive Edge Swipe-Back
        AnimatedContent(
            targetState = topRoute,
            transitionSpec = {
                val entering = targetState
                val exiting = initialState
                when {
                    // Pushing a modal screen (QR Scanner / QR Share)
                    entering != null && isModalRoute(entering) -> {
                        (slideInVertically(
                            animationSpec = tween(300, easing = IosMotion.NavEasing),
                            initialOffsetY = { it }
                        ) + fadeIn(tween(180))) togetherWith ExitTransition.KeepUntilTransitionsFinished
                    }
                    // Dismissing a modal screen
                    exiting != null && isModalRoute(exiting) && entering == null -> {
                        EnterTransition.None togetherWith (slideOutVertically(
                            animationSpec = tween(260, easing = IosMotion.NavEasing),
                            targetOffsetY = { it }
                        ) + fadeOut(tween(200)))
                    }
                    // Pushing a standard iOS sub-screen from right
                    entering != null && (exiting == null || stack.size >= 1) -> {
                        slideInHorizontally(
                            animationSpec = tween(IosMotion.NavSlideDurationMs, easing = IosMotion.NavEasing),
                            initialOffsetX = { it }
                        ) togetherWith (slideOutHorizontally(
                            animationSpec = tween(IosMotion.NavSlideDurationMs, easing = IosMotion.NavEasing),
                            targetOffsetX = { -(it * 0.26f).roundToInt() }
                        ) + fadeOut(tween(240)))
                    }
                    // Popping back to root
                    else -> {
                        EnterTransition.None togetherWith slideOutHorizontally(
                            animationSpec = tween(260, easing = IosMotion.NavEasing),
                            targetOffsetX = { it }
                        )
                    }
                }
            },
            label = "iosNavContent"
        ) { route ->
            if (route != null) {
                val allowSwipeBack = !isModalRoute(route)
                var crossedThreshold by remember(route) { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) }
                        .then(
                            if (allowSwipeBack) {
                                Modifier.pointerInput(route, widthPx) {
                                    var startedAtEdge = false
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            startedAtEdge = offset.x <= edgeWidthPx
                                            if (startedAtEdge) {
                                                isDraggingBack = true
                                                crossedThreshold = false
                                            }
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            if (!startedAtEdge) return@detectHorizontalDragGestures
                                            val next = (dragOffsetPx.value + dragAmount).coerceIn(0f, widthPx)
                                            scope.launch { dragOffsetPx.snapTo(next) }
                                            val nowCrossed = next > widthPx * 0.32f
                                            if (nowCrossed != crossedThreshold) {
                                                crossedThreshold = nowCrossed
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            if (!startedAtEdge) return@detectHorizontalDragGestures
                                            isDraggingBack = false
                                            if (dragOffsetPx.value > widthPx * 0.32f) {
                                                scope.launch {
                                                    dragOffsetPx.animateTo(
                                                        targetValue = widthPx,
                                                        animationSpec = tween(180, easing = IosMotion.NavEasing)
                                                    )
                                                    onPop()
                                                }
                                            } else {
                                                scope.launch {
                                                    dragOffsetPx.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = IosMotion.swipeSpring()
                                                    )
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            if (!startedAtEdge) return@detectHorizontalDragGestures
                                            isDraggingBack = false
                                            scope.launch {
                                                dragOffsetPx.animateTo(0f, IosMotion.swipeSpring())
                                            }
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    routeContent(route, onPop)

                    // Subtle iOS left-edge shadow strip when sliding
                    if (allowSwipeBack) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(14.dp)
                                .offset(x = (-14).dp)
                                .alpha(0.22f)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black)
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}
