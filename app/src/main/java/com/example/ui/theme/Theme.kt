package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkCockpitColorScheme = darkColorScheme(
    primary = HudCyan,
    onPrimary = HudOnCyan,
    primaryContainer = HudCyanContainer,
    onPrimaryContainer = TextPrimaryDark,
    secondary = HudAmber,
    onSecondary = Color(0xFF1F1200),
    secondaryContainer = HudAmberContainer,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = HudGreen,
    onTertiary = Color(0xFF002418),
    tertiaryContainer = HudGreenContainer,
    onTertiaryContainer = TextPrimaryDark,
    error = HudRed,
    onError = Color.White,
    errorContainer = HudRedContainer,
    onErrorContainer = TextPrimaryDark,
    background = CockpitBgDark,
    onBackground = TextPrimaryDark,
    surface = CockpitSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = CockpitCardBorder
)

private val LightCockpitColorScheme = lightColorScheme(
    primary = HudCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F1FF),
    onPrimaryContainer = Color(0xFF001E2E),
    secondary = HudAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDC7),
    onSecondaryContainer = Color(0xFF281800),
    tertiary = HudGreen,
    onTertiary = Color.White,
    error = HudRed,
    onError = Color.White,
    background = CockpitBgLight,
    onBackground = TextPrimaryLight,
    surface = CockpitSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = CockpitSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFCBD5E1)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun CarCastHudTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkCockpitColorScheme else LightCockpitColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
