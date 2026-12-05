package com.doclite.app.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Global Theme Manager for Instant Light & Dark Liquid Glass Mode Toggling.
 * Persists user preference via lightweight SharedPreferences (0 RAM / 0 cloud).
 */
object ThemeManager {
    val isDarkMode = mutableStateOf(true)
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            val prefs = context.getSharedPreferences("doclite_theme", Context.MODE_PRIVATE)
            isDarkMode.value = prefs.getBoolean("is_dark_mode", true)
            initialized = true
        }
    }

    fun toggle(context: Context) {
        val next = !isDarkMode.value
        isDarkMode.value = next
        val prefs = context.getSharedPreferences("doclite_theme", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("is_dark_mode", next).apply()
    }
}

val DarkLiquidGlassColorScheme = darkColorScheme(
    primary = DarkLiquidCyan,
    onPrimary = Color(0xFF021B2B),
    primaryContainer = DarkLiquidCyanContainer,
    onPrimaryContainer = DarkLiquidCyanGlow,
    secondary = DarkLiquidCyanGlow,
    onSecondary = DarkLiquidCyanDeep,
    secondaryContainer = Color(0xFF102538),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = DarkLiquidViolet,
    onTertiary = DarkLiquidVioletDeep,
    tertiaryContainer = DarkLiquidVioletContainer,
    onTertiaryContainer = Color(0xFFE0E7FF),
    background = DarkLiquidGlassBackground,
    onBackground = DarkLiquidGlassOnBackground,
    surface = DarkLiquidGlassSurface,
    onSurface = DarkLiquidGlassOnSurface,
    surfaceVariant = DarkLiquidGlassSurfaceVariant,
    onSurfaceVariant = DarkLiquidGlassOnSurfaceVariant,
    outline = DarkLiquidGlassOutline,
    outlineVariant = DarkLiquidGlassOutlineVariant
)

val LightLiquidGlassColorScheme = lightColorScheme(
    primary = LightLiquidCyan,
    onPrimary = Color.White,
    primaryContainer = LightLiquidCyanContainer,
    onPrimaryContainer = Color(0xFF034168),
    secondary = LightLiquidCyanGlow,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = LightLiquidViolet,
    onTertiary = Color.White,
    tertiaryContainer = LightLiquidVioletContainer,
    onTertiaryContainer = Color(0xFF312E81),
    background = LightLiquidGlassBackground,
    onBackground = LightLiquidGlassOnBackground,
    surface = LightLiquidGlassSurface,
    onSurface = LightLiquidGlassOnSurface,
    surfaceVariant = LightLiquidGlassSurfaceVariant,
    onSurfaceVariant = LightLiquidGlassOnSurfaceVariant,
    outline = LightLiquidGlassOutline,
    outlineVariant = LightLiquidGlassOutlineVariant
)

@Composable
fun DocLiteTheme(
    darkTheme: Boolean = ThemeManager.isDarkMode.value,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    SideEffect {
        ThemeManager.init(context)
    }

    val colorScheme = if (darkTheme) DarkLiquidGlassColorScheme else LightLiquidGlassColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.surface.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
