package com.example.vedicjyotish.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppleLightColorScheme = lightColorScheme(
    primary = AppleVedicAccent,
    secondary = AppleVedicGold,
    tertiary = AppleBlue,
    background = AppleBgLight,
    surface = AppleCardLight,
    surfaceVariant = AppleSecondaryBgLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = AppleLabelLight,
    onSurface = AppleLabelLight,
    onSurfaceVariant = AppleSecondaryLabelLight,
    outline = AppleHairlineLight,
    outlineVariant = AppleHairlineLight
)

private val AppleDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE59A3C),
    secondary = AppleVedicGold,
    tertiary = Color(0xFF0A84FF),
    background = AppleBgDark,
    surface = AppleCardDark,
    surfaceVariant = AppleSecondaryBgDark,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = AppleLabelDark,
    onSurface = AppleLabelDark,
    onSurfaceVariant = AppleSecondaryLabelDark,
    outline = AppleHairlineDark,
    outlineVariant = AppleHairlineDark
)

@Composable
fun VedicJyotishTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AppleDarkColorScheme else AppleLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
