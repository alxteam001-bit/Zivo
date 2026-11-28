package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZivoDarkColorScheme = darkColorScheme(
    primary = AccentViolet,
    onPrimary = TextPrimary,
    primaryContainer = AccentVioletDark,
    onPrimaryContainer = AccentVioletLight,
    secondary = ElectricBlue,
    onSecondary = DeepSpaceNavy,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = ElectricBlue,
    tertiary = EmeraldGreen,
    onTertiary = DeepSpaceNavy,
    background = DeepSpaceNavy,
    onBackground = TextPrimary,
    surface = DarkCardNavy,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedNavy,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = GlassBorder.copy(alpha = 0.55f),
    error = RedAlert,
    onError = Color.White
)

private val ZivoLightColorScheme = lightColorScheme(
    primary = AccentViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = AccentVioletDark,
    secondary = ElectricBlueDark,
    onSecondary = Color.White,
    secondaryContainer = LightElevated,
    onSecondaryContainer = ElectricBlueDark,
    tertiary = EmeraldSoft,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.7f),
    error = RedAlert,
    onError = Color.White
)

val ZivoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZivoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ZivoDarkColorScheme else ZivoLightColorScheme,
        typography = ZivoTypography,
        shapes = ZivoShapes,
        content = content
    )
}
