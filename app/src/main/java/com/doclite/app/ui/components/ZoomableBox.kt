package com.doclite.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

class ZoomableController internal constructor() {
    var currentScale by mutableFloatStateOf(1f)
        internal set

    internal var onAnimateToScale: ((Float) -> Unit)? = null
    internal var minScale: Float = 1f
    internal var maxScale: Float = 4f
    internal var doubleTapScale: Float = 2f

    fun zoomIn(step: Float = 0.25f) {
        val next = (currentScale + step).coerceIn(minScale, maxScale)
        onAnimateToScale?.invoke(next)
    }

    fun zoomOut(step: Float = 0.25f) {
        val next = (currentScale - step).coerceIn(minScale, maxScale)
        onAnimateToScale?.invoke(if (minScale >= 1f && next <= 1.05f) 1f else next)
    }

    fun reset() {
        onAnimateToScale?.invoke(1f)
    }

    fun toggleDoubleTap() {
        val target = if (currentScale > 1.05f) 1f else doubleTapScale
        onAnimateToScale?.invoke(target)
    }
}

@Composable
fun rememberZoomableController(): ZoomableController {
    return remember { ZoomableController() }
}

/**
 * Universal, high-performance Zoomable container for documents, slides, sheets, and PDFs.
 *
 * - Synchronous scale/offset state during pinch & pan (no coroutine snap races).
 * - Uses transformable(canPan = { scale > 1.01f }) so 1-finger scrolls pass through
 *   to LazyColumn / HorizontalPager at 1.0x, while 1-finger pan and 2-finger pinch+pan
 *   work seamlessly when zoomed in.
 * - Smooth spring double-tap zoom centered on the tapped point.
 * - Vertical edge-scroll handoff (onScrollY) when panning hits top/bottom bounds.
 * - Clipped to bounds so zoomed content never bleeds over toolbars.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZoomableBox(
    modifier: Modifier = Modifier,
    minScale: Float = 1.0f,
    maxScale: Float = 4.0f,
    doubleTapScale: Float = 2.5f,
    controller: ZoomableController? = null,
    onScaleChanged: ((Float) -> Unit)? = null,
    onResetRequest: Any? = null,
    onScrollY: ((Float) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var activeAnimationJob by remember { mutableStateOf<Job?>(null) }
    var measuredSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(scale) {
        controller?.currentScale = scale
    }

    // Reset zoom when requested (e.g., when slide/page/sheet changes)
    LaunchedEffect(onResetRequest) {
        if (abs(scale - 1f) > 0.01f || offset != Offset.Zero) {
            activeAnimationJob?.cancel()
            scale = 1f
            offset = Offset.Zero
            controller?.currentScale = 1f
            onScaleChanged?.invoke(1f)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { measuredSize = it },
        contentAlignment = Alignment.Center
    ) {
        val widthPx = (if (measuredSize.width > 0) measuredSize.width else constraints.maxWidth)
            .toFloat()
            .coerceAtLeast(1f)
        val heightPx = (if (measuredSize.height > 0) measuredSize.height else if (constraints.hasBoundedHeight) constraints.maxHeight else 1)
            .toFloat()
            .coerceAtLeast(1f)

        fun clampOffset(proposed: Offset, targetScale: Float): Offset {
            if (targetScale <= 1.01f) return Offset.Zero
            val maxX = (widthPx * (targetScale - 1f)) / 2f
            val maxY = (heightPx * (targetScale - 1f)) / 2f
            return Offset(
                x = proposed.x.coerceIn(-maxX, maxX),
                y = proposed.y.coerceIn(-maxY, maxY)
            )
        }

        fun animateScaleTo(targetScale: Float, focalOffset: Offset? = null) {
            activeAnimationJob?.cancel()
            activeAnimationJob = coroutineScope.launch {
                val startScale = scale
                val startOffset = offset
                val clampedTarget = targetScale.coerceIn(minScale, maxScale)
                val targetOffset = if (clampedTarget <= 1.01f) {
                    Offset.Zero
                } else if (focalOffset != null) {
                    val center = Offset(widthPx / 2f, heightPx / 2f)
                    val diff = center - focalOffset
                    clampOffset(diff * (clampedTarget - 1f), clampedTarget)
                } else {
                    val ratio = if (startScale > 0.01f) clampedTarget / startScale else 1f
                    clampOffset(startOffset * ratio, clampedTarget)
                }

                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) { fraction, _ ->
                    scale = startScale + (clampedTarget - startScale) * fraction
                    offset = Offset(
                        x = startOffset.x + (targetOffset.x - startOffset.x) * fraction,
                        y = startOffset.y + (targetOffset.y - startOffset.y) * fraction
                    )
                    controller?.currentScale = scale
                    onScaleChanged?.invoke(scale)
                }
            }
        }

        if (controller != null) {
            controller.minScale = minScale
            controller.maxScale = maxScale
            controller.doubleTapScale = doubleTapScale
            controller.onAnimateToScale = { target -> animateScaleTo(target) }
        }

        val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
            activeAnimationJob?.cancel()
            val oldScale = if (scale < 0.05f && zoomChange > 1f) 0.05f else scale
            val newScale = (oldScale * zoomChange).coerceIn(minScale, maxScale)

            if (newScale <= 1.01f) {
                scale = if (minScale >= 1f) 1f else newScale
                offset = Offset.Zero
            } else {
                val scaleRatio = if (oldScale > 0.01f) newScale / oldScale else 1f
                val rawOffset = (offset * scaleRatio) + panChange
                val clamped = clampOffset(rawOffset, newScale)

                // Hand off vertical boundary overflow to underlying scrollable list if present
                if (onScrollY != null) {
                    val overflowY = rawOffset.y - clamped.y
                    if (abs(overflowY) > 0.5f) {
                        onScrollY(-overflowY)
                    }
                }

                scale = newScale
                offset = clamped
            }
            onScaleChanged?.invoke(scale)
            controller?.currentScale = scale
        }

        val sizeModifier = if (constraints.hasBoundedHeight) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth()
        }

        Box(
            modifier = sizeModifier
                .pointerInput(widthPx, heightPx, doubleTapScale) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            activeAnimationJob?.cancel()
                            activeAnimationJob = coroutineScope.launch {
                                val startScale = scale
                                val startOffset = offset
                                val isCurrentlyZoomed = startScale > 1.05f
                                val targetScale = if (isCurrentlyZoomed) 1f else doubleTapScale
                                val targetOffset = if (isCurrentlyZoomed) {
                                    Offset.Zero
                                } else {
                                    val center = Offset(widthPx / 2f, heightPx / 2f)
                                    val diff = center - tapOffset
                                    clampOffset(diff * (targetScale - 1f), targetScale)
                                }

                                animate(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                ) { fraction, _ ->
                                    scale = startScale + (targetScale - startScale) * fraction
                                    offset = Offset(
                                        x = startOffset.x + (targetOffset.x - startOffset.x) * fraction,
                                        y = startOffset.y + (targetOffset.y - startOffset.y) * fraction
                                    )
                                    onScaleChanged?.invoke(scale)
                                }
                            }
                        }
                    )
                }
                .transformable(
                    state = transformableState,
                    canPan = { scale > 1.01f }
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
