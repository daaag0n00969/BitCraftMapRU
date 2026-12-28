package io.bitcraftmap.ru.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.bitcraftmap.ru.data.ThemeMode

private val Green = Color(0xFF2F6B4F)
private val Sand = Color(0xFFD6E7A8)

private val LightColors = lightColorScheme(
    primary = Green,
    secondary = Color(0xFF54794B),
    tertiary = Color(0xFFB77342),
    background = Color(0xFFF4F1E8),
    surface = Color(0xFFFFFBF3),
)

private val DarkColors = darkColorScheme(
    primary = Sand,
    secondary = Color(0xFFA9B969),
    tertiary = Color(0xFFD6AD76),
    background = Color(0xFF101612),
    surface = Color(0xFF1A221C),
)

@Composable
fun BitCraftTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
