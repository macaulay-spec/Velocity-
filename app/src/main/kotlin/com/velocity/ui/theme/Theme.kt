package com.velocity.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ObsidianGlassColors = darkColorScheme(
    primary = Color(0xFF22D3EE),
    onPrimary = Color(0xFF001F24),
    primaryContainer = Color(0xFF083D49),
    onPrimaryContainer = Color(0xFFC5F6FF),
    background = Color(0xFF080C12),
    onBackground = Color(0xFFF4FAFC),
    surface = Color(0xFF111923),
    onSurface = Color(0xFFF4FAFC),
    surfaceVariant = Color(0xFF1A2532),
    onSurfaceVariant = Color(0xFF96A3B2),
    error = Color(0xFFFB7185),
)

@Composable
fun VelocityTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianGlassColors,
        content = content,
    )
}
