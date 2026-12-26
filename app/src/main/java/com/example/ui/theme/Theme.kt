package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RacingDarkColorScheme = darkColorScheme(
    primary = RacingOrange,
    onPrimary = TextPrimary,
    primaryContainer = RacingOrangeDark,
    onPrimaryContainer = TextPrimary,
    secondary = NitroCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = NitroCyanDark,
    onSecondaryContainer = TextPrimary,
    tertiary = GoldCoin,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = DangerRed,
    onError = TextPrimary,
)

private val RacingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SpeedLightningTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RacingDarkColorScheme,
        typography = RacingTypography,
        shapes = RacingShapes,
        content = content,
    )
}
