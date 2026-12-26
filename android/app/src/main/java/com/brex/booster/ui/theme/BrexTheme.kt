package com.brex.booster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BrexColors {
    val Obsidian = Color(0xFF070A0F)
    val Graphite = Color(0xFF111622)
    val GraphiteElevated = Color(0xFF182031)
    val Outline = Color(0xFF243047)
    val Cyan = Color(0xFF00E5FF)
    val ElectricBlue = Color(0xFF3B82F6)
    val Purple = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Crimson = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
}

private val BrexDarkColorScheme = darkColorScheme(
    primary = BrexColors.Cyan,
    onPrimary = BrexColors.Obsidian,
    secondary = BrexColors.ElectricBlue,
    onSecondary = BrexColors.TextPrimary,
    tertiary = BrexColors.Purple,
    background = BrexColors.Obsidian,
    onBackground = BrexColors.TextPrimary,
    surface = BrexColors.Graphite,
    onSurface = BrexColors.TextPrimary,
    surfaceVariant = BrexColors.GraphiteElevated,
    onSurfaceVariant = BrexColors.TextSecondary,
    outline = BrexColors.Outline,
)

@Composable
fun BrexBoosterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrexDarkColorScheme,
        content = content,
    )
}
