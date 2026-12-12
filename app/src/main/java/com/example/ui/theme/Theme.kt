package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DrishyaLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonSoftBg,
    onPrimaryContainer = CrimsonDeep,
    secondary = InkBlack,
    onSecondary = PureWhite,
    secondaryContainer = SoftChipGray,
    onSecondaryContainer = InkBlack,
    tertiary = EditorViolet,
    onTertiary = PureWhite,
    background = WarmBeigeBg,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = SoftChipGray,
    onSurfaceVariant = MutedText,
    outline = SoftBorderGray
)

private val DrishyaDarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFF471222),
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = PureWhite,
    onSecondary = InkBlack,
    secondaryContainer = EditorCardDark,
    onSecondaryContainer = PureWhite,
    tertiary = EditorViolet,
    onTertiary = PureWhite,
    background = EditorBgDark,
    onBackground = PureWhite,
    surface = EditorSurfaceDark,
    onSurface = PureWhite,
    surfaceVariant = EditorCardDark,
    onSurfaceVariant = Color(0xFFA7A6B8),
    outline = EditorBorderDark
)

val DrishyaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun DrishyaTheme(
    darkTheme: Boolean = false,
    isDevanagari: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DrishyaDarkColorScheme else DrishyaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildDrishyaTypography(isDevanagari),
        shapes = DrishyaShapes,
        content = content
    )
}
