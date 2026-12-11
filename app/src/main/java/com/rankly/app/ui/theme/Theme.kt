package com.rankly.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PoorksColorScheme = darkColorScheme(
    primary = PoorksColors.Pink,
    onPrimary = PoorksColors.OnAccent,
    primaryContainer = PoorksColors.PinkContainer,
    onPrimaryContainer = PoorksColors.PinkLight,
    secondary = PoorksColors.Sun,
    onSecondary = PoorksColors.OnAccent,
    secondaryContainer = PoorksColors.SunContainer,
    onSecondaryContainer = PoorksColors.SunLight,
    tertiary = PoorksColors.Orange,
    onTertiary = PoorksColors.OnAccent,
    background = PoorksColors.Navy,
    onBackground = PoorksColors.TextPrimary,
    surface = PoorksColors.Navy,
    onSurface = PoorksColors.TextPrimary,
    surfaceVariant = PoorksColors.Card,
    onSurfaceVariant = PoorksColors.TextSecondary,
    surfaceContainerLowest = PoorksColors.Night,
    surfaceContainerLow = PoorksColors.NavyRaised,
    surfaceContainer = PoorksColors.Card,
    surfaceContainerHigh = PoorksColors.CardHigh,
    surfaceContainerHighest = Color(0xFF1E3D88),
    outline = PoorksColors.Outline,
    outlineVariant = PoorksColors.OutlineSoft,
    error = PoorksColors.Error,
    onError = PoorksColors.OnAccent,
    errorContainer = PoorksColors.ErrorContainer,
    onErrorContainer = Color(0xFFFFB4B4),
    inverseSurface = PoorksColors.TextPrimary,
    inverseOnSurface = PoorksColors.Navy,
    scrim = Color(0xCC020718)
)

/** Card arrotondate in stile Bento (8–32 dp). */
val PoorksShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Tema dell'app: sempre scuro (Dark-First Bento UI) con i colori del logo.
 */
@Composable
fun PoorksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PoorksColorScheme,
        typography = PoorksTypography,
        shapes = PoorksShapes,
        content = content
    )
}
