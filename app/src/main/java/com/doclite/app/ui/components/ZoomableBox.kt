package com.doclite.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Universal, high-performance Zoomable container for documents, slides, and sheets.
 * 
 * Features:
 * - Two-finger pinch to zoom & simultaneous pan (1.0x to maxScale).
 * - Smooth double-tap physics spring zoom (toggles between 1.0x and doubleTapScale).
 * - One-finger pan when zoomed in (clamped strictly within visual content boundaries).
 * - Edge-scroll handoff (onScrollY): when reaching top/bottom vertical boundaries while zoomed,
 *   unconsumed drag deltas seamlessly scroll underlying LazyColumn/scrollable.
 * - Safe boundary clamping: content never flies off-screen into void.
 * - Parent pager coordination via onScaleChanged (e.g. disabling pager swipe when zoomed).
 * - Automatic reset on page/slide change via onResetRequest.
 */
@Composable
fun ZoomableBox(
    modifier: Modifier = Modifier,
    minScale: Float = 1.0f,
    maxScale: Float = 4.0f,
    doubleTapScale: Float = 2.5f,
    onScaleChanged: ((Float) -> Unit)? = null,
    onResetRequest: Any? = null,
    onScrollY: ((Float) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    val scale = scaleAnim.value
    var offset by remember { mutableStateOf(Offset.Zero) }

    val isZoomed = scale > 1.02f

    // Reset zoom when requested (e.g., when slide/page/sheet changes)
    LaunchedEffect(onResetRequest) {
        if (scaleAnim.value > 1.01f) {
            scaleAnim.snapTo(1f)
            offset = Offset.Zero
            onScaleChanged?.invoke(1f)
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        fun clampOffset(proposed: Offset, currentScale: Float): Offset {
            if (currentScale <= 1.02f) return Offset.Zero
            val maxX = (widthPx * (currentScale - 1f)) / 2f
            val maxY = (heightPx * (currentScale - 1f)) / 2f
            return Offset(
                x = proposed.x.coerceIn(-maxX, maxX),
                y = proposed.y.coerceIn(-maxY, maxY)
            )
        }

        // Two-finger pinch & pan transformable state
        val transformableState = rememberTransformableState { zoomChange, offsetChange, _ ->
            val oldScale = scaleAnim.value
            val newScale = (oldScale * zoomChange).coerceIn(minScale, maxScale)
            coroutineScope.launch {
                scaleAnim.snapTo(newScale)
                if (newScale <= 1.02f) {
                    scaleAnim.snapTo(1f)
                    offset = Offset.Zero
                } else {
                    offset = clampOffset(offset + offsetChange, newScale)
                }
                onScaleChanged?.invoke(scaleAnim.value)
            }
        }

        val sizeModifier = if (constraints.hasBoundedHeight) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth()
        }

        Box(
            modifier = sizeModifier
                // 1. Double tap gesture with spring animation
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            coroutineScope.launch {
                                if (scaleAnim.value > 1.05f) {
                                    offset = Offset.Zero
                                    scaleAnim.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
                                    onScaleChanged?.invoke(1f)
                                } else {
                                    val target = doubleTapScale
                                    val center = Offset(widthPx / 2f, heightPx / 2f)
                                    val diff = center - tapOffset
                                    offset = clampOffset(diff * (target - 1f), target)
                                    scaleAnim.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
                                    onScaleChanged?.invoke(target)
                                }
                            }
                        }
                    )
                }
                // 2. Two-finger pinch & pan
                .transformable(state = transformableState)
                // 3. One-finger pan ONLY when zoomed in, with vertical edge handoff
                .pointerInput(isZoomed) {
                    if (isZoomed) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val maxX = (widthPx * (scale - 1f)) / 2f
                            val maxY = (heightPx * (scale - 1f)) / 2f

                            val targetX = (offset.x + dragAmount.x).coerceIn(-maxX, maxX)
                            val rawTargetY = offset.y + dragAmount.y
                            val targetY = rawTargetY.coerceIn(-maxY, maxY)

                            // If vertical movement hits boundary and onScrollY is provided, hand off overflow
                            if (onScrollY != null) {
                                val overflowY = rawTargetY - targetY
                                if (abs(overflowY) > 0.5f) {
                                    onScrollY(-overflowY)
                                }
                            }

                            offset = Offset(targetX, targetY)
                        }
                    }
                }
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
