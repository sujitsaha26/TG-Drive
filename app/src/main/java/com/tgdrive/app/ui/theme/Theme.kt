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
    primary = Color(0xFF3355CC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3355CC),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF5A6480),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE4F8),
    onSecondaryContainer = Color(0xFF141E3F),
    tertiary = Color(0xFF2F5DD1),
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF161B22),
    surface = Color(0xFFF2F5FA),
    onSurface = Color(0xFF161B22),
    surfaceVariant = Color(0xFFE1E6F0),
    onSurfaceVariant = Color(0xFF454C5C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEEF2F9),
    surfaceContainer = Color(0xFFE8EDF6),
    surfaceContainerHigh = Color(0xFFE1E7F2),
    surfaceContainerHighest = Color(0xFFD9E0EC),
    outline = Color(0xFF737B8C),
    outlineVariant = Color(0xFFC5CCDA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB9F0),
    onPrimary = Color(0xFF0B2A66),
    primaryContainer = Color(0xFF3355CC),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFCBC2DB),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFF6E9AF0),
    background = Color(0xFF121A19),
    onBackground = Color(0xFFE3E8E6),
    surface = Color(0xFF121A19),
    onSurface = Color(0xFFE3E8E6),
    surfaceVariant = Color(0xFF3A4240),
    onSurfaceVariant = Color(0xFFB9C2BF),
    surfaceContainerLowest = Color(0xFF1B2220),
    surfaceContainerLow = Color(0xFF1B2220),
    surfaceContainer = Color(0xFF202826),
    surfaceContainerHigh = Color(0xFF2E3234),
    surfaceContainerHighest = Color(0xFF383D3F),
    outline = Color(0xFF8A9390),
    outlineVariant = Color(0xFF3B4442),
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
