package com.brex.booster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BrexColors = darkColorScheme(
    primary = Color(0xFF38D9FF),
    onPrimary = Color(0xFF00131A),
    secondary = Color(0xFF9B8CFF),
    onSecondary = Color(0xFF17102E),
    background = Color(0xFF080B12),
    onBackground = Color(0xFFEAF4FF),
    surface = Color(0xFF111826),
    onSurface = Color(0xFFEAF4FF),
    surfaceVariant = Color(0xFF1A2637),
    onSurfaceVariant = Color(0xFFB5C6D9),
    outline = Color(0xFF33465B)
)

@Composable
fun BrexTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrexColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
