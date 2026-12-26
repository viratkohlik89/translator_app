package com.vibeflow.translator.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// --- Dark Mode (Default: OLED Obsidian) ---
val ObsidianCanvas = Color(0xFF09090B)
val ObsidianSurface = Color(0xFF131318)
val ObsidianSurfaceSecondary = Color(0xFF1B1B22)
val ObsidianGlassBorderTop = Color(0x24FFFFFF)
val ObsidianGlassBorderBottom = Color(0x08FFFFFF)
val ObsidianTextPrimary = Color(0xFFFAFAFA)
val ObsidianTextSecondary = Color(0xFFA1A1AA)
val ObsidianTextMuted = Color(0xFF63636E)

// --- Light Mode ---
val LightCanvas = Color(0xFFF8F9FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceSecondary = Color(0xFFF1F2F6)
val LightBorder = Color(0xFFE4E4E7)
val LightPrimaryIndigo = Color(0xFF4F46E5)
val LightTextPrimary = Color(0xFF09090B)
val LightTextSecondary = Color(0xFF52525B)
val LightTextMuted = Color(0xFF8B8B95)

// --- Brand & Semantic Accents ---
val ElectricIndigo = Color(0xFF6366F1)
val SoftViolet = Color(0xFF8B5CF6)
val CrispEmerald = Color(0xFF10B981)
val WarmAmber = Color(0xFFF59E0B)
val CoralRed = Color(0xFFF43F5E)

val AccentGradientBrush = Brush.linearGradient(
    colors = listOf(ElectricIndigo, SoftViolet)
)

val DarkGlassBorderBrush = Brush.verticalGradient(
    colors = listOf(ObsidianGlassBorderTop, ObsidianGlassBorderBottom)
)

val HeroAccentBorderBrush = Brush.linearGradient(
    colors = listOf(
        ElectricIndigo.copy(alpha = 0.72f),
        SoftViolet.copy(alpha = 0.45f),
        Color(0x18FFFFFF)
    )
)
