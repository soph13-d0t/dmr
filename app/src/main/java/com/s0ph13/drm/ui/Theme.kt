package com.s0ph13.drm.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

/** Deep blue-teal scheme with bright cyan accents for dense lists. */
private val OceanColors = darkColorScheme(
    primary = Color(0xFF7ADBE8),
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF00505A),
    onPrimaryContainer = Color(0xFF9CF0FF),
    secondary = Color(0xFF8FD4C8),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF0E4F47),
    onSecondaryContainer = Color(0xFFABF0E3),
    tertiary = Color(0xFFA8C8E8),
    onTertiary = Color(0xFF103049),
    background = Color(0xFF061A20),
    onBackground = Color(0xFFD6E6EA),
    surface = Color(0xFF061A20),
    onSurface = Color(0xFFD6E6EA),
    surfaceVariant = Color(0xFF16353D),
    onSurfaceVariant = Color(0xFFB8CCD1),
    surfaceContainerLowest = Color(0xFF021014),
    surfaceContainerLow = Color(0xFF0A1F26),
    surfaceContainer = Color(0xFF0E252D),
    surfaceContainerHigh = Color(0xFF142E37),
    surfaceContainerHighest = Color(0xFF1A3943),
    outline = Color(0xFF81999F),
    outlineVariant = Color(0xFF3D555C)
)

/** Deep green scheme with warm leaf-toned accents. */
private val ForestColors = darkColorScheme(
    primary = Color(0xFFA4D982),
    onPrimary = Color(0xFF143600),
    primaryContainer = Color(0xFF2A5015),
    onPrimaryContainer = Color(0xFFBFF3A0),
    secondary = Color(0xFFB9CEA7),
    onSecondary = Color(0xFF24351C),
    secondaryContainer = Color(0xFF3A4F30),
    onSecondaryContainer = Color(0xFFD5EAC2),
    tertiary = Color(0xFFA1D0C8),
    onTertiary = Color(0xFF003731),
    background = Color(0xFF0C150B),
    onBackground = Color(0xFFDCE5D4),
    surface = Color(0xFF0C150B),
    onSurface = Color(0xFFDCE5D4),
    surfaceVariant = Color(0xFF2A3A27),
    onSurfaceVariant = Color(0xFFC2D1B8),
    surfaceContainerLowest = Color(0xFF060D05),
    surfaceContainerLow = Color(0xFF101B0E),
    surfaceContainer = Color(0xFF142112),
    surfaceContainerHigh = Color(0xFF1B2B18),
    surfaceContainerHighest = Color(0xFF22351E),
    outline = Color(0xFF8A9C80),
    outlineVariant = Color(0xFF43543B)
)

/** Warm, low-glare light scheme with burnt-orange accents. */
private val SunsetColors = lightColorScheme(
    primary = Color(0xFF8F3D1F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCF),
    onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF77574B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBCF),
    onSecondaryContainer = Color(0xFF2C160E),
    tertiary = Color(0xFF6C5D2F),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF241A16),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF241A16),
    surfaceVariant = Color(0xFFF5DED5),
    onSurfaceVariant = Color(0xFF53433D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1EA),
    surfaceContainer = Color(0xFFFCEAE2),
    surfaceContainerHigh = Color(0xFFF7E4DC),
    surfaceContainerHighest = Color(0xFFF1DED6),
    outline = Color(0xFF85736C),
    outlineVariant = Color(0xFFD8C2B9)
)

/** Non-composable check used before the composition exists, such as the window background. */
fun AppTheme.isDark(night: Boolean): Boolean = when (this) {
    AppTheme.SYSTEM, AppTheme.DYNAMIC -> night
    AppTheme.LIGHT, AppTheme.SUNSET -> false
    AppTheme.DARK, AppTheme.AMOLED, AppTheme.OCEAN, AppTheme.FOREST -> true
}

/** True when this theme renders on a dark background, so system bars should use light icons. */
@Composable
fun AppTheme.isDark(): Boolean = isDark(isSystemInDarkTheme())

fun AppTheme.colorScheme(night: Boolean): ColorScheme = when (this) {
    AppTheme.SYSTEM, AppTheme.DYNAMIC -> if (night) DarkColors else LightColors
    AppTheme.LIGHT -> LightColors
    AppTheme.DARK -> DarkColors
    AppTheme.AMOLED -> AmoledColors
    AppTheme.OCEAN -> OceanColors
    AppTheme.FOREST -> ForestColors
    AppTheme.SUNSET -> SunsetColors
}

/**
 * Non-composable preview scheme for swatches. [AppTheme.SYSTEM] and [AppTheme.DYNAMIC] resolve
 * to light because night mode is only available from a composition; pass [night] to
 * [colorScheme] when needed.
 */
fun AppTheme.colorScheme(): ColorScheme = colorScheme(night = false)

/** Resolves the active scheme, using wallpaper colors for [AppTheme.DYNAMIC] on Android 12+. */
@Composable
fun AppTheme.resolveColorScheme(): ColorScheme {
    if (this == AppTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        return if (isSystemInDarkTheme()) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
    }
    return colorScheme(isSystemInDarkTheme())
}

@Composable
fun DrmTheme(theme: AppTheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = theme.resolveColorScheme(), content = content)
}
