package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

private val YouChartDarkColorScheme = darkColorScheme(
    primary = DarkYouChartColors.accent,
    onPrimary = Color.White,
    primaryContainer = DarkYouChartColors.accentMuted,
    onPrimaryContainer = DarkYouChartColors.ink,
    secondary = DarkYouChartColors.pos,
    onSecondary = DarkYouChartColors.bg,
    tertiary = DarkYouChartColors.amber,
    onTertiary = DarkYouChartColors.bg,
    background = DarkYouChartColors.bg,
    onBackground = DarkYouChartColors.ink,
    surface = DarkYouChartColors.surface,
    onSurface = DarkYouChartColors.ink,
    surfaceVariant = DarkYouChartColors.card,
    onSurfaceVariant = DarkYouChartColors.muted,
    surfaceContainerLowest = DarkYouChartColors.bg,
    surfaceContainerLow = DarkYouChartColors.surface,
    surfaceContainer = DarkYouChartColors.card,
    surfaceContainerHigh = DarkYouChartColors.cardElevated,
    outline = DarkYouChartColors.line,
    outlineVariant = DarkYouChartColors.line,
    error = DarkYouChartColors.neg,
    onError = Color.White
)

private val YouChartWhiteColorScheme = lightColorScheme(
    primary = WhiteYouChartColors.accent,
    onPrimary = Color.White,
    primaryContainer = WhiteYouChartColors.accentMuted,
    onPrimaryContainer = WhiteYouChartColors.ink,
    secondary = WhiteYouChartColors.pos,
    onSecondary = Color.White,
    tertiary = WhiteYouChartColors.amber,
    onTertiary = Color.White,
    background = WhiteYouChartColors.bg,
    onBackground = WhiteYouChartColors.ink,
    surface = WhiteYouChartColors.surface,
    onSurface = WhiteYouChartColors.ink,
    surfaceVariant = WhiteYouChartColors.card,
    onSurfaceVariant = WhiteYouChartColors.muted,
    surfaceContainerLowest = WhiteYouChartColors.bg,
    surfaceContainerLow = WhiteYouChartColors.surface,
    surfaceContainer = WhiteYouChartColors.card,
    surfaceContainerHigh = WhiteYouChartColors.cardElevated,
    outline = WhiteYouChartColors.line,
    outlineVariant = WhiteYouChartColors.line,
    error = WhiteYouChartColors.neg,
    onError = Color.White
)

val YouChartShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun YouChartTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode == AppThemeMode.WHITE) WhiteYouChartColors else DarkYouChartColors
    val colorScheme = if (themeMode == AppThemeMode.WHITE) YouChartWhiteColorScheme else YouChartDarkColorScheme
    CompositionLocalProvider(LocalYcColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = YouChartTypography,
            shapes = YouChartShapes,
            content = content
        )
    }
}
