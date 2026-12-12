package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Drishya Brand Palette
val CrimsonPrimary = Color(0xFFE0284F)
val CrimsonDeep = Color(0xFFC9184A)
val CrimsonBright = Color(0xFFFF3B6B)
val CrimsonSoftBg = Color(0xFFFDECEF)

val WarmBeigeBg = Color(0xFFF2F0EC)
val WarmCreamSurface = Color(0xFFFBF9F6)
val PureWhite = Color(0xFFFFFFFF)
val SoftChipGray = Color(0xFFF1EFEA)
val SoftBorderGray = Color(0xFFE5E2DC)

val InkBlack = Color(0xFF141419)
val CharcoalText = Color(0xFF2B2A33)
val MutedText = Color(0xFF706E78)

// Dark Mode & Video Editor Palette
val EditorBgDark = Color(0xFF0E0E14)
val EditorSurfaceDark = Color(0xFF171721)
val EditorCardDark = Color(0xFF21212E)
val EditorBorderDark = Color(0xFF323244)
val EditorViolet = Color(0xFF8B5CF6)
val CaptionYellow = Color(0xFFFFD60A)
val AccentGreen = Color(0xFF22C55E)
val AccentBlue = Color(0xFF3B82F6)
val AccentAmber = Color(0xFFF59E0B)
val LavenderTint = Color(0xFFEDE9FE)
val LavenderText = Color(0xFF6D28D9)

val DrishyaPrimaryGradient = Brush.horizontalGradient(
    colors = listOf(CrimsonBright, CrimsonPrimary, CrimsonDeep)
)

val DrishyaAudioGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFDF2962), Color(0xFFC9184A), Color(0xFF9D174D))
)

val EditorActionGradient = Brush.horizontalGradient(
    colors = listOf(EditorViolet, CrimsonPrimary)
)
