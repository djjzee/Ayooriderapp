package com.jcdevstudio.ayooriderapp.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AyooThemeMode(val storageValue: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromStorage(value: String?): AyooThemeMode = entries.firstOrNull { it.storageValue == value } ?: DARK
    }
}

private val AyooLightColorScheme = lightColorScheme(
    primary = AyooBrandPrimary,
    onPrimary = Color.White,
    primaryContainer = AyooBrandSoftPink,
    onPrimaryContainer = AyooBrandDeepPink,
    secondary = AyooLightNavigationActive,
    onSecondary = Color.White,
    secondaryContainer = AyooBrandSoftPink,
    onSecondaryContainer = AyooBrandDeepPink,
    tertiary = AyooBrandHoney,
    onTertiary = AyooLightTextPrimary,
    background = AyooLightBackground,
    onBackground = AyooLightTextPrimary,
    surface = AyooLightSurface,
    onSurface = AyooLightTextPrimary,
    surfaceVariant = AyooBrandSoftPink,
    onSurfaceVariant = AyooLightTextSecondary,
    surfaceTint = AyooBrandPrimary,
    surfaceDim = AyooLightBackground,
    surfaceBright = AyooLightSurface,
    surfaceContainerLowest = AyooLightSurface,
    surfaceContainerLow = AyooLightSurface,
    surfaceContainer = AyooLightSurface,
    surfaceContainerHigh = AyooLightSurface,
    surfaceContainerHighest = AyooBrandSoftPink,
    outline = AyooLightInputBorder,
    outlineVariant = AyooLightDivider,
    error = Color(0xFFBD4054),
    onError = Color.White,
    errorContainer = Color(0xFFFCECEF),
    onErrorContainer = Color(0xFFBD4054),
    scrim = Color(0x66000000),
    inverseSurface = AyooDarkSurface,
    inverseOnSurface = AyooDarkTextPrimary,
    inversePrimary = AyooDarkNavigationActive
)

private val AyooDarkColorScheme = darkColorScheme(
    primary = AyooBrandDarkAccent,
    onPrimary = Color.White,
    primaryContainer = AyooDarkSurfaceElevated,
    onPrimaryContainer = AyooDarkTextPrimary,
    secondary = AyooDarkNavigationActive,
    onSecondary = AyooDarkBackground,
    secondaryContainer = AyooDarkSurfaceElevated,
    onSecondaryContainer = AyooDarkTextPrimary,
    tertiary = Color(0xFFF1C36D),
    onTertiary = AyooDarkBackground,
    background = AyooDarkBackground,
    onBackground = AyooDarkTextPrimary,
    surface = AyooDarkSurface,
    onSurface = AyooDarkTextPrimary,
    surfaceVariant = AyooDarkSurfaceElevated,
    onSurfaceVariant = AyooDarkTextSecondary,
    surfaceTint = AyooBrandDarkAccent,
    surfaceDim = AyooDarkBackground,
    surfaceBright = AyooDarkSurfaceElevated,
    surfaceContainerLowest = AyooDarkBackground,
    surfaceContainerLow = AyooDarkSurface,
    surfaceContainer = AyooDarkSurface,
    surfaceContainerHigh = AyooDarkSurfaceElevated,
    surfaceContainerHighest = AyooDarkSurfaceElevated,
    outline = AyooDarkOutline,
    outlineVariant = AyooDarkDivider,
    error = Color(0xFFFF8798),
    onError = Color.White,
    errorContainer = Color(0xFF4A2731),
    onErrorContainer = Color(0xFFFF8798),
    scrim = Color(0x99000000),
    inverseSurface = AyooLightSurface,
    inverseOnSurface = AyooLightTextPrimary,
    inversePrimary = AyooBrandPrimary
)

private val AyooShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun AyooriderappTheme(
    themeMode: AyooThemeMode = AyooThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AyooThemeMode.LIGHT -> false
        AyooThemeMode.DARK -> true
        AyooThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) AyooDarkColorScheme else AyooLightColorScheme
    val extendedColors = if (darkTheme) AyooDarkExtendedColors else AyooLightExtendedColors
    val view = LocalView.current

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = colorScheme.background.toArgb()
        window.navigationBarColor = colorScheme.surface.toArgb()
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalAyooExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AyooShapes,
            content = content
        )
    }
}
