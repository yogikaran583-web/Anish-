package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VoicePartyDarkColorScheme = darkColorScheme(
    primary = VividViolet,
    onPrimary = Color.White,
    primaryContainer = NeonPurple,
    onPrimaryContainer = Color.White,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1D3A70),
    onSecondaryContainer = NeonCyan,
    tertiary = NeonCyan,
    onTertiary = VoidBackground,
    background = VoidBackground,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = CardSurface,
    outline = GlassStroke,
    error = DangerCrimson,
    onError = Color.White
)

val VoicePartyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val NeonGradientBrush = Brush.linearGradient(
    colors = listOf(NeonPurple, ElectricBlue, NeonCyan)
)

val PurpleBlueGradientBrush = Brush.horizontalGradient(
    colors = listOf(NeonPurple, ElectricBlue)
)

val CardGlowGradientBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF1E2448), Color(0xFF12162D))
)

@Composable
fun VoicePartyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoicePartyDarkColorScheme,
        typography = VoicePartyTypography,
        shapes = VoicePartyShapes,
        content = content
    )
}
