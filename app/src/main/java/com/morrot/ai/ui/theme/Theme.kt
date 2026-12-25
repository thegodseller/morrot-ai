package com.morrot.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MorRotColors {
    val NavyBackground = Color(0xFF0A101E)
    val NavySurface = Color(0xFF121B2E)
    val NavyElevated = Color(0xFF1A2640)
    val CyanAccent = Color(0xFF00E5FF)
    val CyanDim = Color(0xFF0097A7)
    val GreenNormal = Color(0xFF00E676)
    val AmberCaution = Color(0xFFFFB300)
    val RedCritical = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFF0F4F8)
    val TextSecondary = Color(0xFF94A3B8)
    val Divider = Color(0xFF23324D)
}

private val DarkScheme = darkColorScheme(
    primary = MorRotColors.CyanAccent,
    onPrimary = MorRotColors.NavyBackground,
    secondary = MorRotColors.GreenNormal,
    onSecondary = MorRotColors.NavyBackground,
    background = MorRotColors.NavyBackground,
    onBackground = MorRotColors.TextPrimary,
    surface = MorRotColors.NavySurface,
    onSurface = MorRotColors.TextPrimary,
    surfaceVariant = MorRotColors.NavyElevated,
    onSurfaceVariant = MorRotColors.TextSecondary,
    error = MorRotColors.RedCritical,
    onError = Color.White
)

@Composable
fun MorRotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
