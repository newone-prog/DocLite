package com.doclite.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.ui.components.liquidglass.KyantLiquidButton
import com.doclite.app.ui.components.liquidglass.KyantLiquidToggle
import com.doclite.app.ui.components.liquidglass.liquidGlassCard
import com.doclite.app.ui.components.liquidglass.specularLiquidHighlight
import com.doclite.app.ui.theme.ThemeManager

/**
 * Universal Liquid Glass Container Modifier based on Kyant0/AndroidLiquidGlass:
 * - Damped shadow
 * - Translucent tinted glass body
 * - Exact 45° directional specular rim reflection computed via AGSL SDF normal gradients
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(16.dp),
    borderAlpha: Float = 0.50f,
    elevation: Dp = 4.dp
): Modifier {
    return this.liquidGlassCard(shape = shape, elevation = elevation)
}

/**
 * Liquid Glass Hero Button powered by Kyant0/AndroidLiquidGlass mathematics:
 * - Hyperbolic tangent displacement (tanh) for elastic stretch
 * - Anisotropic angle-based drag deformation (atan2)
 * - Dynamic touch radial highlight glow (AGSL smoothstep)
 * - 45° specular liquid rim highlight
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    text: String,
    shape: Shape = RoundedCornerShape(20.dp),
    height: Dp = 56.dp
) {
    val isDark = ThemeManager.isDarkMode.value
    val primary = MaterialTheme.colorScheme.primary

    KyantLiquidButton(
        onClick = onClick,
        modifier = modifier,
        isInteractive = true,
        tint = if (isDark) primary else Color(0xFF0284C7),
        shape = shape,
        height = height
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp
        )
    }
}

/**
 * Liquid Glass Icon Button tile with Kyant 45° specular reflection.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    size: Dp = 40.dp,
    content: @Composable () -> Unit
) {
    val isDark = ThemeManager.isDarkMode.value
    val surface = MaterialTheme.colorScheme.surfaceVariant

    val glassBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(surface.copy(alpha = 0.75f), surface.copy(alpha = 0.45f))
        } else {
            listOf(Color.White.copy(alpha = 0.90f), Color(0xFFE2ECF7).copy(alpha = 0.70f))
        }
    )

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 2.dp,
                shape = shape,
                spotColor = Color.Black.copy(alpha = 0.15f)
            )
            .clip(shape)
            .background(glassBrush)
            .specularLiquidHighlight(
                shape = shape,
                strokeWidth = 1.dp,
                angle = 45f,
                falloff = 1f,
                alpha = if (isDark) 0.50f else 0.70f
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Interactive Light / Dark Mode Toggle Button with Liquid Glass styling.
 * Supports both compact icon format and KyantLiquidToggle.
 */
@Composable
fun ThemeToggleButton(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = ThemeManager.isDarkMode.value

    val tintColor = animateColorAsState(
        targetValue = if (isDark) Color(0xFFFFD54F) else Color(0xFF0284C7),
        animationSpec = tween(durationMillis = 300),
        label = "themeIconColor"
    )

    LiquidGlassIconButton(
        onClick = { ThemeManager.toggle(context) },
        modifier = modifier,
        shape = CircleShape,
        size = 40.dp
    ) {
        Icon(
            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = if (isDark) "Switch to Light Liquid Glass" else "Switch to Dark Liquid Glass",
            tint = tintColor.value,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Liquid Glass Navigation Bar Modifier:
 * - Frosted translucency & blur effect with specular rim highlight
 * - Spans full width with clean edge-to-edge docking (no corner cutouts or artifacts)
 * - Supports light / dark mode dynamics
 */
@Composable
fun Modifier.liquidGlassNavBar(
    shape: Shape = RectangleShape,
    elevation: Dp = 8.dp
): Modifier {
    val isDark = ThemeManager.isDarkMode.value
    val primaryColor = MaterialTheme.colorScheme.primary

    val glassBackground = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color(0xF00F172A),
                Color(0xD91E293B),
                Color(0xEB0F172A)
            )
        } else {
            listOf(
                Color(0xF5FFFFFF),
                Color(0xE6F8FAFC),
                Color(0xEEF1F5F9)
            )
        }
    )

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            spotColor = if (isDark) primaryColor.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.12f)
        )
        .clip(shape)
        .background(glassBackground)
        .specularLiquidHighlight(
            shape = shape,
            strokeWidth = 1.dp,
            angle = 45f,
            falloff = 1f,
            alpha = if (isDark) 0.55f else 0.75f
        )
}

/**
 * Circular Liquid Glass Back Button for Fullscreen Slideshow & Navigation:
 * - 44dp circular touch target
 * - Translucent frosted glass background
 * - 45° specular rim reflection
 * - Crisp back arrow icon
 */
@Composable
fun LiquidGlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeManager.isDarkMode.value
    val shape = CircleShape

    Box(
        modifier = modifier
            .size(44.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                spotColor = Color(0xFF38BDF8).copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(
                            Color(0xDD1E293B),
                            Color(0xF00F172A)
                        )
                    } else {
                        listOf(
                            Color(0xF5FFFFFF),
                            Color(0xDDF1F5F9)
                        )
                    }
                )
            )
            .specularLiquidHighlight(
                shape = shape,
                strokeWidth = 1.2.dp,
                angle = 45f,
                falloff = 1f,
                alpha = if (isDark) 0.80f else 0.85f
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = if (isDark) Color.White else Color(0xFF0F172A),
            modifier = Modifier.size(22.dp)
        )
    }
}

