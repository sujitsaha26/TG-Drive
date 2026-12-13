package com.tgdrive.app.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** Remembers the chosen theme between launches. */
class ThemePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun load(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString("mode", null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)

    fun save(mode: ThemeMode) {
        prefs.edit().putString("mode", mode.name).apply()
    }
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B45),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEDC),
    onPrimaryContainer = Color(0xFF00311D),
    secondary = Color(0xFF4A6355),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE9E1),
    onSecondaryContainer = Color(0xFF0A2016),
    tertiary = Color(0xFF2F7FD8),
    background = Color(0xFFF4F9F6),
    onBackground = Color(0xFF131A16),
    surface = Color(0xFFF4F9F6),
    onSurface = Color(0xFF131A16),
    surfaceVariant = Color(0xFFE1EDE6),
    onSurfaceVariant = Color(0xFF3F4C44),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEEF5F1),
    surfaceContainer = Color(0xFFE8F0EC),
    surfaceContainerHigh = Color(0xFFE1EAE5),
    surfaceContainerHighest = Color(0xFFDBE4DF),
    outline = Color(0xFF6F7C74),
    outlineVariant = Color(0xFFC6D3CB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD8A8),
    onPrimary = Color(0xFF003822),
    primaryContainer = Color(0xFF1B4D36),
    onPrimaryContainer = Color(0xFFCDEEDC),
    secondary = Color(0xFFB1CCBB),
    onSecondary = Color(0xFF1C352A),
    secondaryContainer = Color(0xFF334B3F),
    onSecondaryContainer = Color(0xFFDDE9E1),
    tertiary = Color(0xFF8DB8F2),
    background = Color(0xFF0E1511),
    onBackground = Color(0xFFDEE5E0),
    surface = Color(0xFF0E1511),
    onSurface = Color(0xFFDEE5E0),
    surfaceVariant = Color(0xFF3B4840),
    onSurfaceVariant = Color(0xFFBFC9C2),
    surfaceContainerLowest = Color(0xFF0A100D),
    surfaceContainerLow = Color(0xFF141C18),
    surfaceContainer = Color(0xFF18211C),
    surfaceContainerHigh = Color(0xFF222B26),
    surfaceContainerHighest = Color(0xFF2C3630),
    outline = Color(0xFF89938C),
    outlineVariant = Color(0xFF3F4A43),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TGDriveTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = AppShapes,
        content = content,
    )
}

/** True when [mode] resolves to the dark palette (used for the status/navigation bar icons). */
@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
