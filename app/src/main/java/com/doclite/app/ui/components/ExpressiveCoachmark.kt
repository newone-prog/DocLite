package com.doclite.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NudgeArrowDirection {
    TOP_RIGHT,
    BOTTOM_RIGHT
}

@Composable
fun ExpressiveArrowNudge(
    message: String,
    icon: ImageVector,
    accent: Color,
    arrowDirection: NudgeArrowDirection,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val infiniteTransition = rememberInfiniteTransition(label = "nudgeArrowBounce")
    val bounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )

    val cardBgBrush = Brush.horizontalGradient(
        colors = listOf(
            accent.copy(alpha = if (isDark) 0.22f else 0.14f),
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        )
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        if (arrowDirection == NudgeArrowDirection.TOP_RIGHT) {
            CurvedArrowGraphic(
                pointingUp = true,
                color = accent,
                modifier = Modifier
                    .padding(end = 18.dp)
                    .offset(y = (-bounce).dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 276.dp)
                .liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 14.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable { onAction() },
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Row(
                modifier = Modifier
                    .background(cardBgBrush)
                    .padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveHeroTile(
                    size = 36.dp,
                    bgColor = accent,
                    shape = CircleShape,
                    icon = icon,
                    iconTint = Color.White,
                    useScallopBadge = true
                )

                Text(
                    text = message,
                    fontSize = 12.5.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        if (arrowDirection == NudgeArrowDirection.BOTTOM_RIGHT) {
            CurvedArrowGraphic(
                pointingUp = false,
                color = accent,
                modifier = Modifier
                    .padding(end = 22.dp)
                    .offset(y = bounce.dp)
            )
        }
    }
}

@Composable
private fun CurvedArrowGraphic(
    pointingUp: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 36.dp, height = 30.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 3.2.dp.toPx()

        val stem = Path()
        val head = Path()

        if (pointingUp) {
            // Curve from bottom-left up to top-right
            stem.moveTo(w * 0.15f, h * 0.92f)
            stem.quadraticBezierTo(w * 0.65f, h * 0.72f, w * 0.72f, h * 0.14f)

            head.moveTo(w * 0.45f, h * 0.34f)
            head.lineTo(w * 0.72f, h * 0.12f)
            head.lineTo(w * 0.92f, h * 0.38f)
        } else {
            // Curve from top-left down to bottom-right
            stem.moveTo(w * 0.15f, h * 0.08f)
            stem.quadraticBezierTo(w * 0.65f, h * 0.28f, w * 0.72f, h * 0.86f)

            head.moveTo(w * 0.45f, h * 0.66f)
            head.lineTo(w * 0.72f, h * 0.88f)
            head.lineTo(w * 0.92f, h * 0.62f)
        }

        drawPath(
            path = stem,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = head,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
