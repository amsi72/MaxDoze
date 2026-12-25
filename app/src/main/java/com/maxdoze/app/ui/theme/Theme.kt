package com.maxdoze.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MaxDozeBg = Color(0xFF121212)
val MaxDozeSurface = Color(0xFF1B1D20)
val MaxDozeSurfaceBorder = Color(0xFF2B2F34)
val MaxDozeAccent = Color(0xFF00E5A0)
val MaxDozeWarning = Color(0xFFFFB74D)
val MaxDozeError = Color(0xFFFF6B6B)
val MaxDozeTextPrimary = Color(0xFFF2F4F7)
val MaxDozeTextSecondary = Color(0xFF9AA3AE)

private val MaxDozeColorScheme = darkColorScheme(
    primary = MaxDozeAccent,
    onPrimary = Color(0xFF062016),
    secondary = Color(0xFF26C6DA),
    onSecondary = Color(0xFF002024),
    background = MaxDozeBg,
    onBackground = MaxDozeTextPrimary,
    surface = MaxDozeSurface,
    onSurface = MaxDozeTextPrimary,
    surfaceVariant = Color(0xFF24272B),
    onSurfaceVariant = MaxDozeTextSecondary,
    outline = MaxDozeSurfaceBorder,
    error = MaxDozeError
)

@Composable
fun MaxDozeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaxDozeColorScheme,
        content = content
    )
}
