package com.vibeflow.translator.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vibeflow.translator.domain.model.ThemePreference

@Immutable
data class VibeColorTokens(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val primary: Color,
    val violet: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val glassBorderBrush: Brush,
    val navBarSurface: Color,
    val navBarBorder: Color,
    val cardBorderSolid: Color
)

private val DarkVibeTokens = VibeColorTokens(
    isDark = true,
    canvas = ObsidianCanvas,
    surface = ObsidianSurface,
    surfaceSecondary = ObsidianSurfaceSecondary,
    textPrimary = ObsidianTextPrimary,
    textSecondary = ObsidianTextSecondary,
    textMuted = ObsidianTextMuted,
    primary = ElectricIndigo,
    violet = SoftViolet,
    success = CrispEmerald,
    warning = WarmAmber,
    error = CoralRed,
    glassBorderBrush = DarkGlassBorderBrush,
    navBarSurface = Color(0xE6131318),
    navBarBorder = Color(0x28FFFFFF),
    cardBorderSolid = Color(0x1EFFFFFF)
)

private val LightVibeTokens = VibeColorTokens(
    isDark = false,
    canvas = LightCanvas,
    surface = LightSurface,
    surfaceSecondary = LightSurfaceSecondary,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    primary = LightPrimaryIndigo,
    violet = SoftViolet,
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    error = Color(0xFFE11D48),
    glassBorderBrush = Brush.verticalGradient(listOf(LightBorder, LightBorder)),
    navBarSurface = Color(0xEBFFFFFF),
    navBarBorder = LightBorder,
    cardBorderSolid = LightBorder
)

val LocalVibeColors = staticCompositionLocalOf { DarkVibeTokens }

object VibeFlowThemeTokens {
    val colors: VibeColorTokens
        @Composable get() = LocalVibeColors.current
}

private val VibeDarkColorScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = Color.White,
    secondary = SoftViolet,
    onSecondary = Color.White,
    tertiary = CrispEmerald,
    background = ObsidianCanvas,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceSecondary,
    onSurfaceVariant = ObsidianTextSecondary,
    error = CoralRed,
    onError = Color.White,
    outline = Color(0x24FFFFFF)
)

private val VibeLightColorScheme = lightColorScheme(
    primary = LightPrimaryIndigo,
    onPrimary = Color.White,
    secondary = SoftViolet,
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSecondary,
    onSurfaceVariant = LightTextSecondary,
    error = Color(0xFFE11D48),
    onError = Color.White,
    outline = LightBorder
)

@Composable
fun VibeFlowTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    updateSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val vibeTokens = if (useDark) DarkVibeTokens else LightVibeTokens
    val colorScheme = if (useDark) VibeDarkColorScheme else VibeLightColorScheme

    if (updateSystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalVibeColors provides vibeTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VibeFlowTypography,
            content = content
        )
    }
}
