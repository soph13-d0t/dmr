package com.s0ph13.drm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.s0ph13.drm.data.AppTheme

private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

/** True black background with near-black surfaces, for OLED panels. */
private val AmoledColors = darkColorScheme(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF141414),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF0F0F0F),
    surfaceContainerHigh = Color(0xFF141414),
    surfaceContainerHighest = Color(0xFF1A1A1A)
)

/** True when [theme] renders on a dark background, so system bars should use light icons. */
@Composable
fun AppTheme.isDark(): Boolean = when (this) {
    AppTheme.SYSTEM -> isSystemInDarkTheme()
    AppTheme.LIGHT -> false
    AppTheme.AMOLED -> true
}

@Composable
fun DrmTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val colors = when {
        theme == AppTheme.AMOLED -> AmoledColors
        theme.isDark() -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
