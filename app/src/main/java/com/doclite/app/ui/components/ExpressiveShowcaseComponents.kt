package com.doclite.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Architectural blueprint grid overlay used in Material 3 Expressive hero banners.
 */
@Composable
fun ExpressiveBlueprintGrid(
    lineColor: Color,
    stepDp: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = stepDp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }
}

/**
 * Floating Material 3 Expressive shape tile with optional 8-lobe scalloped inner badge.
 */
@Composable
fun ExpressiveHeroTile(
    modifier: Modifier = Modifier,
    size: Dp,
    bgColor: Color,
    shape: Shape,
    icon: ImageVector,
    iconTint: Color,
    rotation: Float = 0f,
    useScallopBadge: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .rotate(rotation)
            .clip(shape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (useScallopBadge) {
            Canvas(modifier = Modifier.size(size * 0.72f)) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val baseR = this.size.minDimension * 0.43f
                val amp = this.size.minDimension * 0.06f
                val path = Path()
                val steps = 80
                for (i in 0..steps) {
                    val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
                    val r = baseR + amp * cos(8f * theta)
                    val x = cx + r * cos(theta)
                    val y = cy + r * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path = path, color = Color.Black.copy(alpha = 0.16f), style = Fill)
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.44f)
        )
    }
}
