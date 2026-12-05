package com.doclite.app.ui.components.liquidglass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.doclite.app.ui.theme.ThemeManager
import kotlin.math.PI

/**
 * Liquid Glass Effects engine implementing exact settings from Kyant0/AndroidLiquidGlass.
 * - Directional 45° specular rim reflection computed via AGSL SDF normal gradients
 * - Frosted vibrancy tinting
 * - Ultra-lightweight: zero external libraries, zero memory leaks
 */
object LiquidGlassEffects {

    val isRuntimeShaderSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun getCornerRadii(
        shape: Shape,
        size: Size,
        density: Density,
        layoutDirection: LayoutDirection
    ): FloatArray {
        val maxRadius = size.minDimension / 2f
        val cornerShape = shape as? CornerBasedShape
            ?: return floatArrayOf(0f, 0f, 0f, 0f)
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val topLeft = if (isLtr) cornerShape.topStart.toPx(size, density) else cornerShape.topEnd.toPx(size, density)
        val topRight = if (isLtr) cornerShape.topEnd.toPx(size, density) else cornerShape.topStart.toPx(size, density)
        val bottomRight = if (isLtr) cornerShape.bottomEnd.toPx(size, density) else cornerShape.bottomStart.toPx(size, density)
        val bottomLeft = if (isLtr) cornerShape.bottomStart.toPx(size, density) else cornerShape.bottomEnd.toPx(size, density)
        return floatArrayOf(
            topLeft.coerceAtMost(maxRadius),
            topRight.coerceAtMost(maxRadius),
            bottomRight.coerceAtMost(maxRadius),
            bottomLeft.coerceAtMost(maxRadius)
        )
    }
}

/**
 * Exact specular rim highlight modifier following Kyant's Highlight.Default:
 * angle = 45°, falloff = 1.0f, alpha = 0.5f, blendMode = BlendMode.Plus.
 */
fun Modifier.specularLiquidHighlight(
    shape: Shape = RoundedCornerShape(16.dp),
    strokeWidth: Dp = 1.dp,
    angle: Float = 45f,
    falloff: Float = 1.0f,
    alpha: Float = 0.5f
): Modifier = this.drawWithContent {
    drawContent()

    val outline = shape.createOutline(size, layoutDirection, this)
    val widthPx = strokeWidth.toPx()

    if (LiquidGlassEffects.isRuntimeShaderSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            val shader = android.graphics.RuntimeShader(LiquidGlassShaders.DefaultHighlightShader)
            val radii = LiquidGlassEffects.getCornerRadii(shape, size, this, layoutDirection)

            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("cornerRadii", radii)
            shader.setColorUniform("color", Color.White.copy(alpha = alpha).toArgb())
            shader.setFloatUniform("angle", angle * (PI / 180f).toFloat())
            shader.setFloatUniform("falloff", falloff)

            drawOutline(
                outline = outline,
                brush = ShaderBrush(shader),
                style = Stroke(width = widthPx),
                blendMode = BlendMode.Plus
            )
            return@drawWithContent
        } catch (_: Throwable) {
            // Graceful fallback to gradient
        }
    }

    // High performance fallback for pre-API 33
    val fallbackBrush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = alpha * 0.9f),
        0.4f to Color.White.copy(alpha = alpha * 0.4f),
        1.0f to Color.Transparent
    )
    drawOutline(
        outline = outline,
        brush = fallbackBrush,
        style = Stroke(width = widthPx),
        blendMode = BlendMode.Plus
    )
}

/**
 * Universal Liquid Glass Container Modifier based on Kyant0/AndroidLiquidGlass:
 * - Damped shadow
 * - Translucent tinted glass body
 * - Exact 45° directional specular rim reflection
 */
@Composable
fun Modifier.liquidGlassCard(
    shape: Shape = RoundedCornerShape(16.dp),
    elevation: Dp = 4.dp
): Modifier {
    val isDark = ThemeManager.isDarkMode.value
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    val glassBackground = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                surfaceColor.copy(alpha = 0.88f),
                surfaceColor.copy(alpha = 0.65f)
            )
        } else {
            listOf(
                surfaceColor.copy(alpha = 0.94f),
                surfaceColor.copy(alpha = 0.78f)
            )
        }
    )

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            spotColor = if (isDark) primaryColor.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.12f)
        )
        .clip(shape)
        .background(glassBackground)
        .specularLiquidHighlight(
            shape = shape,
            strokeWidth = 1.dp,
            angle = 45f,
            falloff = 1f,
            alpha = if (isDark) 0.50f else 0.75f
        )
}

/**
 * Camera Cutout Blur & Noise Modifier:
 * Hardware-accelerated AGSL effect that softly blurs and adds liquid glass film grain/noise
 * to any document content as it scrolls under the top camera punch-hole / cutout zone.
 */
fun Modifier.cameraCutoutBlurNoise(
    cutoutHeight: Dp = 56.dp,
    enabled: Boolean = true,
    isDark: Boolean = true
): Modifier {
    if (!enabled) return this

    return this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && size.width > 0f && size.height > 0f) {
            try {
                val shader = android.graphics.RuntimeShader(LiquidGlassShaders.CutoutBlurNoiseShader)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("cutoutHeight", cutoutHeight.toPx())
                shader.setFloatUniform("isDark", if (isDark) 1.0f else 0.0f)

                val renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
                this.renderEffect = renderEffect.asComposeRenderEffect()
            } catch (_: Throwable) {
                // Fallback to overlay
            }
        }
    }
}

