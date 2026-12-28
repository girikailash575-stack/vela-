package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VelaLightColorScheme = lightColorScheme(
    primary = VelaAzure,
    onPrimary = Color.White,
    primaryContainer = VelaAzureSoft,
    onPrimaryContainer = SlateInk,
    secondary = VelaIris,
    onSecondary = Color.White,
    secondaryContainer = VelaIrisSoft,
    onSecondaryContainer = SlateInk,
    tertiary = VelaTeal,
    onTertiary = Color.White,
    tertiaryContainer = VelaTealSoft,
    onTertiaryContainer = SlateInk,
    background = PearlCanvas,
    onBackground = SlateInk,
    surface = PearlElevated,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFEDF2F8),
    onSurfaceVariant = SteelSecondary,
    outline = GlassBorderEdge,
    outlineVariant = SubtleDivider,
    error = VelaRose,
    onError = Color.White,
    errorContainer = VelaRoseSoft,
    onErrorContainer = VelaRose
)

val VelaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VelaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VelaLightColorScheme,
        typography = VelaTypography,
        shapes = VelaShapes,
        content = content
    )
}
