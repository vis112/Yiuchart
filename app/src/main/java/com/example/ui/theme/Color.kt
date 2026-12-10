package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class YouChartColors(
    val bg: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentMuted: Color,
    val pos: Color,
    val posBg: Color,
    val neg: Color,
    val negBg: Color,
    val amber: Color,
    val amberSoft: Color,
    val amberBg: Color,
    val cyan: Color,
    val purple: Color,
    val pink: Color,
    val teal: Color,
    val onAmber: Color,
    val scrim: Color,
    val overlayTagBg: Color,
    val isDark: Boolean
)

val DarkYouChartColors = YouChartColors(
    bg = Color(0xFF0B0E14),
    surface = Color(0xFF131722),
    card = Color(0xFF1A1E29),
    cardElevated = Color(0xFF212635),
    line = Color(0xFF2A2E39),
    ink = Color(0xFFD1D4DC),
    muted = Color(0xFF868993),
    accent = Color(0xFF2962FF),
    accentMuted = Color(0x332962FF),
    pos = Color(0xFF089981),
    posBg = Color(0x22089981),
    neg = Color(0xFFF23645),
    negBg = Color(0x22F23645),
    amber = Color(0xFFF5A524),
    amberSoft = Color(0xFFFFD27A),
    amberBg = Color(0x1FF5A524),
    cyan = Color(0xFF26C6DA),
    purple = Color(0xFFAB47BC),
    pink = Color(0xFFEC407A),
    teal = Color(0xFF26A69A),
    onAmber = Color(0xFF16110A),
    scrim = Color(0x73000000),
    overlayTagBg = Color(0xEB212635),
    isDark = true
)

val WhiteYouChartColors = YouChartColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF8FAFC),
    card = Color(0xFFF1F4F9),
    cardElevated = Color(0xFFE7ECF4),
    line = Color(0xFFDCE2EC),
    ink = Color(0xFF131722),
    muted = Color(0xFF687082),
    accent = Color(0xFF2962FF),
    accentMuted = Color(0x1F2962FF),
    pos = Color(0xFF089981),
    posBg = Color(0x1A089981),
    neg = Color(0xFFF23645),
    negBg = Color(0x1AF23645),
    amber = Color(0xFFD97706),
    amberSoft = Color(0xFFB45309),
    amberBg = Color(0x1AF59E0B),
    cyan = Color(0xFF0097A7),
    purple = Color(0xFF8E24AA),
    pink = Color(0xFFD81B60),
    teal = Color(0xFF00897B),
    onAmber = Color(0xFFFFFFFF),
    scrim = Color(0x470F172A),
    overlayTagBg = Color(0xF2EFF3F8),
    isDark = false
)

val LocalYcColors = staticCompositionLocalOf { DarkYouChartColors }

val YcBg: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.bg
val YcSurface: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.surface
val YcCard: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.card
val YcCardElevated: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.cardElevated
val YcLine: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.line
val YcInk: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.ink
val YcMuted: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.muted
val YcAccent: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.accent
val YcAccentMuted: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.accentMuted
val YcPos: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.pos
val YcPosBg: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.posBg
val YcNeg: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.neg
val YcNegBg: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.negBg
val YcAmber: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.amber
val YcAmberSoft: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.amberSoft
val YcAmberBg: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.amberBg
val YcCyan: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.cyan
val YcPurple: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.purple
val YcPink: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.pink
val YcTeal: Color @Composable @ReadOnlyComposable get() = LocalYcColors.current.teal
