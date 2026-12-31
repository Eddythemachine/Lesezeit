package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LesezeitLightColors = lightColorScheme(
    primary = ForestGreen,
    onPrimary = WarmCream,
    primaryContainer = ForestGreenMist,
    onPrimaryContainer = ForestGreen,
    secondary = MutedTerracotta,
    onSecondary = Color.White,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = Color(0xFF6B2D1C),
    tertiary = SoftAmber,
    onTertiary = Color(0xFF2B1C06),
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = Color(0xFF5D3B09),
    background = WarmCream,
    onBackground = DarkCharcoal,
    surface = WarmCream,
    onSurface = DarkCharcoal,
    surfaceVariant = SoftParchment,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = CardIvory,
    surfaceContainerLow = Color(0xFFF8F2E8),
    surfaceContainer = SoftParchment,
    surfaceContainerHigh = Color(0xFFEDE3D4),
    surfaceContainerHighest = Color(0xFFE5D9C6),
    outline = Color(0xFFC5B9A6),
    outlineVariant = HairlineSand,
    error = SemanticError,
    onError = Color.White,
)

private val LesezeitDarkColors = darkColorScheme(
    primary = SageHighlight,
    onPrimary = Color(0xFF10251C),
    primaryContainer = Color(0xFF254235),
    onPrimaryContainer = Color(0xFFDCEBE3),
    secondary = ClayHighlight,
    onSecondary = Color(0xFF3E190E),
    secondaryContainer = Color(0xFF542D22),
    onSecondaryContainer = Color(0xFFF9DDD4),
    tertiary = WarmGold,
    onTertiary = Color(0xFF332206),
    tertiaryContainer = Color(0xFF4A3716),
    onTertiaryContainer = Color(0xFFFBE7C1),
    background = NightForest,
    onBackground = NightText,
    surface = NightForest,
    onSurface = NightText,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightMutedText,
    surfaceContainerLowest = Color(0xFF101411),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightCard,
    surfaceContainerHigh = Color(0xFF28312C),
    surfaceContainerHighest = Color(0xFF313B35),
    outline = Color(0xFF4B574F),
    outlineVariant = NightHairline,
    error = Color(0xFFE8867F),
    onError = Color(0xFF3E1210),
)

val LesezeitShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LesezeitTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LesezeitDarkColors else LesezeitLightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LesezeitTypography,
        shapes = LesezeitShapes,
        content = content,
    )
}
