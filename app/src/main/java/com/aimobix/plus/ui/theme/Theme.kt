package com.aimobix.plus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.aimobix.plus.data.AccentColor

private fun darkScheme(base: Color, deep: Color): ColorScheme = darkColorScheme(
    primary = base,
    onPrimary = Color.White,
    primaryContainer = base.copy(alpha = 0.28f),
    onPrimaryContainer = Color(0xFFF2EBFF),
    secondary = base.copy(alpha = 0.75f),
    onSecondary = Color.White,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkOnSurfaceVar,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVar,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.5f),
    error = Color(0xFFF87171),
    onError = Color(0xFF1B0B0B),
    errorContainer = Color(0xFF3B1414),
    onErrorContainer = Color(0xFFFCA5A5),
    inverseSurface = LightSurface,
    inverseOnSurface = LightOnSurface,
    surfaceTint = base,
    scrim = Color.Black
)

private fun lightScheme(base: Color, deep: Color): ColorScheme = lightColorScheme(
    primary = deep,
    onPrimary = Color.White,
    primaryContainer = base.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFF17093A),
    secondary = base,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightOnSurfaceVar,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVar,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.5f),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = DarkSurface,
    inverseOnSurface = DarkOnSurface,
    surfaceTint = base,
    scrim = Color.Black
)

fun accentColorScheme(accent: AccentColor, dark: Boolean): ColorScheme {
    val (base, deep) = when (accent) {
        AccentColor.PURPLE -> AccentPurple to AccentPurpleDeep
        AccentColor.BLUE -> AccentBlue to AccentBlueDeep
        AccentColor.GREEN -> AccentGreen to AccentGreenDeep
        AccentColor.RED -> AccentRed to AccentRedDeep
        AccentColor.YELLOW -> AccentYellow to AccentYellowDeep
        AccentColor.PINK -> AccentPink to AccentPinkDeep
    }
    return if (dark) darkScheme(base, deep) else lightScheme(base, deep)
}

fun accentBaseColor(accent: AccentColor): Color = when (accent) {
    AccentColor.PURPLE -> AccentPurple
    AccentColor.BLUE -> AccentBlue
    AccentColor.GREEN -> AccentGreen
    AccentColor.RED -> AccentRed
    AccentColor.YELLOW -> AccentYellow
    AccentColor.PINK -> AccentPink
}

fun accentBrush(accent: AccentColor, dark: Boolean): androidx.compose.ui.graphics.Brush {
    val (base, deep) = when (accent) {
        AccentColor.PURPLE -> AccentPurple to AccentPurpleDeep
        AccentColor.BLUE -> AccentBlue to AccentBlueDeep
        AccentColor.GREEN -> AccentGreen to AccentGreenDeep
        AccentColor.RED -> AccentRed to AccentRedDeep
        AccentColor.YELLOW -> AccentYellow to AccentYellowDeep
        AccentColor.PINK -> AccentPink to AccentPinkDeep
    }
    return androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(if (dark) base else deep, if (dark) deep else base.copy(alpha = 0.85f))
    )
}
