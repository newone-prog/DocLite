package com.doclite.app.ui.components.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.doclite.app.ui.theme.ThemeManager
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Exact LiquidButton implementation from Kyant0/AndroidLiquidGlass:
 * - Tangential hyperbolic tangent displacement physics (tanh)
 * - Anisotropic drag stretching based on angle (atan2)
 * - Dynamic touch highlight glow following user's pointer
 * - Specular 45° rim reflection
 * - Color vibrancy tinting
 */
@Composable
fun KyantLiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isInteractive: Boolean = true,
    tint: Color = Color(0xFF0284C7),
    surfaceColor: Color = Color.Unspecified,
    shape: Shape = RoundedCornerShape(20.dp),
    height: Dp = 56.dp,
    content: @Composable RowScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val isDark = ThemeManager.isDarkMode.value

    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }

    val buttonShape = shape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                if (isInteractive) {
                    val width = size.width
                    val heightVal = size.height

                    val progress = interactiveHighlight.pressProgress
                    val scale = lerp(1f, 1f + 4f.dp.toPx() / size.height, progress)

                    val maxOffset = size.minDimension
                    val initialDerivative = 0.05f
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                    translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                    val maxDragScale = 4f.dp.toPx() / size.height
                    val offsetAngle = atan2(offset.y.toDouble(), offset.x.toDouble()).toFloat()
                    val dragCos = abs(cos(offsetAngle) * offset.x / size.maxDimension)
                    val dragSin = abs(sin(offsetAngle) * offset.y / size.maxDimension)
                    val aspectX = (width / heightVal).coerceAtMost(1f)
                    val aspectY = (heightVal / width).coerceAtMost(1f)

                    scaleX = scale + maxDragScale * dragCos * aspectX
                    scaleY = scale + maxDragScale * dragSin * aspectY
                }
            }
            .shadow(
                elevation = 8.dp,
                shape = buttonShape,
                spotColor = tint.copy(alpha = if (isDark) 0.5f else 0.3f)
            )
            .clip(buttonShape)
            .drawBehind {
                if (tint.isSpecified) {
                    // Vibrant liquid dual-tone gradient fill
                    val gradient = Brush.linearGradient(
                        colors = listOf(
                            tint.copy(alpha = 0.95f),
                            tint.copy(alpha = 0.80f),
                            Color(0xFF38BDF8).copy(alpha = 0.90f)
                        )
                    )
                    drawRect(gradient)
                    drawRect(tint.copy(alpha = 0.20f), blendMode = BlendMode.Plus)
                }
                if (surfaceColor.isSpecified) {
                    drawRect(surfaceColor)
                }
            }
            .specularLiquidHighlight(
                shape = buttonShape,
                strokeWidth = 1.dp,
                angle = 45f,
                falloff = 1f,
                alpha = if (isDark) 0.65f else 0.85f
            )
            .then(if (isInteractive) interactiveHighlight.modifier else Modifier)
            .then(if (isInteractive) interactiveHighlight.gestureModifier else Modifier)
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Exact LiquidToggle implementation from Kyant0/AndroidLiquidGlass:
 * - Capsule pill track with smooth dynamic theme transition
 * - Sliding liquid glass thumb with damped spring physics
 * - Dynamic press deformation & velocity stretch
 * - Specular highlight & inner refraction
 */
@Composable
fun KyantLiquidToggle(
    selected: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeManager.isDarkMode.value

    val accentColor = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val trackColor = if (isDark) Color(0xFF787880).copy(0.36f) else Color(0xFF787878).copy(0.22f)

    val density = LocalDensity.current
    val dragWidth = with(density) { 24.dp.toPx() }
    val animationScope = rememberCoroutineScope()

    val fractionAnim = remember { Animatable(if (selected) 1f else 0f) }
    val pressProgressAnim = remember { Animatable(0f) }

    LaunchedEffect(selected) {
        val target = if (selected) 1f else 0f
        if (fractionAnim.targetValue != target) {
            fractionAnim.animateTo(target, spring(0.7f, 350f))
        }
    }

    val capsuleShape = RoundedCornerShape(percent = 50)

    Box(
        modifier = modifier
            .size(width = 62.dp, height = 32.dp)
            .clip(capsuleShape)
            .drawBehind {
                val f = fractionAnim.value
                drawRect(lerp(trackColor, accentColor.copy(alpha = 0.85f), f))
            }
            .specularLiquidHighlight(
                shape = capsuleShape,
                strokeWidth = 0.75.dp,
                angle = 45f,
                falloff = 1f,
                alpha = 0.40f
            )
            .pointerInput(selected) {
                detectTapGestures(
                    onPress = {
                        animationScope.launch { pressProgressAnim.animateTo(1f, spring(0.6f, 400f)) }
                        tryAwaitRelease()
                        animationScope.launch { pressProgressAnim.animateTo(0f, spring(0.6f, 400f)) }
                        onSelect(!selected)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val fraction = fractionAnim.value
        val pressProgress = pressProgressAnim.value

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val padding = 3f.dp.toPx()
                    translationX = lerp(padding, padding + dragWidth, fraction)
                    val scale = lerp(1f, 1.15f, pressProgress)
                    scaleX = scale
                    scaleY = scale
                }
                .size(26.dp)
                .shadow(elevation = 4.dp, shape = CircleShape, spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(CircleShape)
                .drawBehind {
                    // Liquid frosted thumb fill
                    drawRect(Color.White.copy(alpha = if (isDark) 0.92f else 0.98f))
                }
                .specularLiquidHighlight(
                    shape = CircleShape,
                    strokeWidth = 1.dp,
                    angle = 45f,
                    falloff = 1f,
                    alpha = 0.85f
                )
        )
    }
}
