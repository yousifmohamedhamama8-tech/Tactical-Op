package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TacticalDarkColorScheme = darkColorScheme(
    primary = DesertGold,
    onPrimary = TacticalOnAccent,
    primaryContainer = DesertGoldDim,
    onPrimaryContainer = TacticalTextPrimary,
    secondary = TacticalOlive,
    onSecondary = TacticalOnAccent,
    tertiary = TacticalCyan,
    onTertiary = TacticalOnAccent,
    background = TacticalBg,
    onBackground = TacticalTextPrimary,
    surface = TacticalSurfaceSolid,
    onSurface = TacticalTextPrimary,
    surfaceVariant = TacticalSurfaceElevated,
    onSurfaceVariant = TacticalTextSecondary,
    outline = TacticalBorder,
    error = TacticalAlert,
    onError = TacticalTextPrimary
)

@Composable
fun MilitaryBaseTheme(
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = if (isArabic) ArabicTypography else AppTypography,
        content = content
    )
}
