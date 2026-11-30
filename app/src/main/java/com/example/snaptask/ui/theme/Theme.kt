package com.example.snaptask.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = SnapTaskColors.GoldenYellow,
    onPrimary = SnapTaskColors.TextDark,
    primaryContainer = SnapTaskColors.GoldenSoft,
    onPrimaryContainer = SnapTaskColors.GoldenYellowLight,
    secondary = SnapTaskColors.AmberOrange,
    onSecondary = SnapTaskColors.TextDark,
    background = SnapTaskColors.Background,
    onBackground = SnapTaskColors.TextPrimary,
    surface = SnapTaskColors.Surface,
    onSurface = SnapTaskColors.TextPrimary,
    surfaceVariant = SnapTaskColors.DarkCardElevated,
    onSurfaceVariant = SnapTaskColors.TextSecondary,
    outline = SnapTaskColors.DarkCardBorder,
)

@Composable
fun SnaptaskTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
