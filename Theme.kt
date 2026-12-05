package com.bakir.adhan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2B84B),
    onPrimary = Color(0xFF1B1400),
    primaryContainer = Color(0xFF3A2E10),
    onPrimaryContainer = Color(0xFFFFE2A8),
    secondary = Color(0xFF9FB0FF),
    background = Color(0xFF0E1330),
    onBackground = Color(0xFFEDEBFF),
    surface = Color(0xFF151B40),
    onSurface = Color(0xFFEDEBFF),
    surfaceVariant = Color(0xFF1F2756),
    onSurfaceVariant = Color(0xFFB9BEE6),
    outline = Color(0xFF5B65A8),
    errorContainer = Color(0xFF4A1F2A),
    onErrorContainer = Color(0xFFFFD9DE)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6B0),
    onPrimaryContainer = Color(0xFF3A2500),
    secondary = Color(0xFF3B4A9E),
    background = Color(0xFFFBF7EE),
    onBackground = Color(0xFF1A1830),
    surface = Color.White,
    onSurface = Color(0xFF1A1830),
    surfaceVariant = Color(0xFFF2EBDA),
    onSurfaceVariant = Color(0xFF55506A),
    outline = Color(0xFFB8AE95),
    errorContainer = Color(0xFFFFDADF),
    onErrorContainer = Color(0xFF5A0F1D)
)

val AlignedGreen = Color(0xFF3DBE8B)

@Composable
fun BakirTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
