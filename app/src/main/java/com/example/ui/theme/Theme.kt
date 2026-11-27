package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
    outlineVariant = GlassBorder.copy(alpha = 0.5f),
    error = RedAlert,
    onError = TextPrimary
)

val ZivoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZivoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZivoDarkColorScheme,
        typography = ZivoTypography,
        shapes = ZivoShapes,
        content = content
    )
}
