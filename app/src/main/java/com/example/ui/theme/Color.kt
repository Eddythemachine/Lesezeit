package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Cozy German Reading Studio Palette
val WarmCream = Color(0xFFFBF7F0)
val SoftParchment = Color(0xFFF3ECE0)
val CardIvory = Color(0xFFFFFDF9)
val HairlineSand = Color(0xFFE5DAC8)

val ForestGreen = Color(0xFF1E3A2F)
val ForestGreenMid = Color(0xFF2D5545)
val ForestGreenMist = Color(0xFFDDE7E1)

val MutedTerracotta = Color(0xFFB85D43)
val TerracottaSoft = Color(0xFFF5E1DB)

val SoftAmber = Color(0xFFC98A2E)
val AmberSoft = Color(0xFFF8ECD4)

val DarkCharcoal = Color(0xFF1F2421)
val MutedInk = Color(0xFF5A615C)
val SoftSlate = Color(0xFF838A84)

// Dark Mode Studio Palette
val NightForest = Color(0xFF121613)
val NightSurface = Color(0xFF1A201C)
val NightCard = Color(0xFF212824)
val NightHairline = Color(0xFF2F3A33)
val NightText = Color(0xFFEDE8DF)
val NightMutedText = Color(0xFFB3ADA2)
val SageHighlight = Color(0xFF9EC5B2)
val ClayHighlight = Color(0xFFE59B84)
val WarmGold = Color(0xFFE8B96B)

val SemanticSuccess = Color(0xFF2F6F4E)
val SemanticError = Color(0xFFB33E37)
val SemanticInfo = Color(0xFF3E6278)

@Immutable
data class ReaderPalette(
    val background: Color,
    val surface: Color,
    val text: Color,
    val secondaryText: Color,
    val highlightBackground: Color,
    val accent: Color,
    val divider: Color,
)

val LightReaderPalette = ReaderPalette(
    background = Color(0xFFFBF7F0),
    surface = Color(0xFFF4EDE0),
    text = Color(0xFF1F2421),
    secondaryText = Color(0xFF5C625D),
    highlightBackground = Color(0xFFF6E3BF),
    accent = ForestGreen,
    divider = Color(0xFFE4D8C5),
)

val SepiaReaderPalette = ReaderPalette(
    background = Color(0xFFF1E5CF),
    surface = Color(0xFFE7D7BA),
    text = Color(0xFF3A2D21),
    secondaryText = Color(0xFF6B5846),
    highlightBackground = Color(0xFFE3C898),
    accent = Color(0xFF6B4226),
    divider = Color(0xFFD6C2A3),
)

val DarkReaderPalette = ReaderPalette(
    background = Color(0xFF161A17),
    surface = Color(0xFF1F2521),
    text = Color(0xFFE9E3D8),
    secondaryText = Color(0xFFA7A196),
    highlightBackground = Color(0xFF2E4337),
    accent = SageHighlight,
    divider = Color(0xFF2E3831),
)
