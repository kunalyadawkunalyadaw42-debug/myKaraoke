package com.mykaraoke.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object StudioColors {
    val BgDark = Color(0xFF0E0E12)
    val BgSurface = Color(0xFF15151C)
    val CardDark = Color(0xFF1C1C26)
    val CardElevated = Color(0xFF242432)
    val CardBorder = Color(0xFF2E2E3E)

    val NeonGreen = Color(0xFF00FF87)
    val NeonCyan = Color(0xFF00F5D4)
    val AccentPink = Color(0xFFFF2A85)
    val AccentPurple = Color(0xFF9D4EDD)
    val WarningAmber = Color(0xFFFFB703)
    val ErrorRed = Color(0xFFFF4D4D)

    val TextPrimary = Color(0xFFF5F5FA)
    val TextSecondary = Color(0xFFA0A0B2)
    val TextMuted = Color(0xFF6B6B7B)
}

private val DarkStudioColorScheme = darkColorScheme(
    primary = StudioColors.NeonGreen,
    onPrimary = StudioColors.BgDark,
    primaryContainer = Color(0xFF003820),
    onPrimaryContainer = StudioColors.NeonGreen,
    secondary = StudioColors.NeonCyan,
    onSecondary = StudioColors.BgDark,
    secondaryContainer = Color(0xFF003630),
    onSecondaryContainer = StudioColors.NeonCyan,
    tertiary = StudioColors.AccentPink,
    onTertiary = Color.White,
    background = StudioColors.BgDark,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.BgSurface,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.CardDark,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.CardBorder,
    error = StudioColors.ErrorRed,
    onError = Color.White
)

@Composable
fun MyKaraokeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkStudioColorScheme,
        content = content
    )
}
