package com.maxdoze.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    AMOLED("amoled"),
    LIQUID_GLASS("liquid_glass");

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.DARK }

val MaxDozeAccent = Color(0xFF00E5A0)
val MaxDozeWarning = Color(0xFFF59E0B)
val MaxDozeError = Color(0xFFEF4444)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E5A0),
    onPrimary = Color(0xFF062016),
    secondary = Color(0xFF26C6DA),
    onSecondary = Color(0xFF002024),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF1B1D20),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF141619),
    onSurfaceVariant = Color(0xFF9AA3AE),
    surfaceContainerHigh = Color(0xFF1E2228),
    outline = Color(0xFF2B2F34),
    error = MaxDozeError,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF00896B),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = Color(0xFFF3F6FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EFF8),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    outline = Color(0xFFCBD5E1),
    error = MaxDozeError,
    onError = Color.White
)

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF00E5A0),
    onPrimary = Color(0xFF041C13),
    secondary = Color(0xFF26C6DA),
    onSecondary = Color(0xFF002024),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0A0D12),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF05070A),
    onSurfaceVariant = Color(0xFFA8B3C0),
    surfaceContainerHigh = Color(0xFF10151D),
    outline = Color(0xFF232A35),
    error = MaxDozeError,
    onError = Color.White
)

private val LiquidGlassColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF041926),
    secondary = Color(0xFF00E5A0),
    onSecondary = Color(0xFF041C13),
    background = Color(0xFF070D17),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xD9121D31),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xCC0D1626),
    onSurfaceVariant = Color(0xFFCBD5E1),
    surfaceContainerHigh = Color(0xF016243D),
    outline = Color(0x8060A5FA),
    error = MaxDozeError,
    onError = Color.White
)

@Composable
fun MaxDozeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.AMOLED -> AmoledColorScheme
        AppThemeMode.LIQUID_GLASS -> LiquidGlassColorScheme
    }

    CompositionLocalProvider(LocalAppThemeMode provides themeMode) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}
