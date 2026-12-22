package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerCyan = androidx.compose.ui.graphics.Color(0xFF06344A)

private val YesminDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = VoidObsidian,
    primaryContainer = ColorContainerCyan,
    onPrimaryContainer = ArcCyanSoft,
    secondary = NeuralBlue,
    onSecondary = TextPrimary,
    secondaryContainer = HudCardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusAmber,
    onTertiary = VoidObsidian,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = HudCard,
    onSurfaceVariant = TextSecondary,
    outline = HudBorder,
    outlineVariant = HudBorderBright,
    error = StatusCrimson,
    onError = VoidObsidian
)

val YesminShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun YesminAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = YesminDarkColorScheme,
        typography = YesminTypography,
        shapes = YesminShapes,
        content = content
    )
}
