package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val YouChartDarkColorScheme = darkColorScheme(
    primary = YcAccent,
    onPrimary = YcInk,
    primaryContainer = YcAccentMuted,
    onPrimaryContainer = YcInk,
    secondary = YcPos,
    onSecondary = YcBg,
    tertiary = YcAmber,
    onTertiary = YcBg,
    background = YcBg,
    onBackground = YcInk,
    surface = YcSurface,
    onSurface = YcInk,
    surfaceVariant = YcCard,
    onSurfaceVariant = YcMuted,
    surfaceContainerLowest = YcBg,
    surfaceContainerLow = YcSurface,
    surfaceContainer = YcCard,
    surfaceContainerHigh = YcCardElevated,
    outline = YcLine,
    outlineVariant = YcLine,
    error = YcNeg,
    onError = YcInk
)

val YouChartShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun YouChartTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YouChartDarkColorScheme,
        typography = YouChartTypography,
        shapes = YouChartShapes,
        content = content
    )
}
