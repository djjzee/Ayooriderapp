package com.jcdevstudio.ayooriderapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// AYOO Global Design System V2 brand primitives.
// Logo pink stays separate from the contrast-safe UI primary colors.
internal val AyooBrandPrimary = Color(0xFFC000C8)
internal val AyooBrandPrimaryPressed = Color(0xFFA400AC)
internal val AyooBrandDeepPink = Color(0xFF711477)
internal val AyooBrandDarkAccent = Color(0xFFC900CE)
internal val AyooBrandDarkPressed = Color(0xFFB000B8)
internal val AyooBrandSoftPink = Color(0xFFFCEBFC)
internal val AyooBrandLogoPink = Color(0xFFEF06F1)
internal val AyooBrandHoney = Color(0xFFE7AD2B)

internal val AyooLightBackground = Color(0xFFF7F8FC)
internal val AyooLightSurface = Color(0xFFFFFFFF)
internal val AyooLightTextPrimary = Color(0xFF202134)
internal val AyooLightTextSecondary = Color(0xFF687083)
internal val AyooLightInputBorder = Color(0xFFDADCE7)
internal val AyooLightDivider = Color(0xFFE5E6EE)
internal val AyooLightDisabledForeground = Color(0xFF5C6375)
internal val AyooLightNavigationActive = Color(0xFFB000B8)

internal val AyooDarkBackground = Color(0xFF171827)
internal val AyooDarkSurface = Color(0xFF242539)
internal val AyooDarkSurfaceElevated = Color(0xFF303149)
internal val AyooDarkTextPrimary = Color(0xFFF5F3FA)
internal val AyooDarkTextSecondary = Color(0xFFB5B8CC)
internal val AyooDarkOutline = Color(0xFF666880)
internal val AyooDarkDivider = Color(0xFF414258)
internal val AyooDarkNavigationActive = Color(0xFFF0A4F1)
internal val AyooDarkDisabledBackground = Color(0xFF38394C)

@Immutable
data class AyooExtendedColors(
    val surfaceElevated: Color,
    val textOnSoft: Color,
    val navigationActive: Color,
    val navigationInactive: Color,
    val inputBackground: Color,
    val inputHint: Color,
    val inputFocusBorder: Color,
    val divider: Color,
    val iconPrimary: Color,
    val iconSecondary: Color,
    val switchChecked: Color,
    val progressActive: Color,
    val disabledBackground: Color,
    val disabledForeground: Color,
    val success: Color,
    val successSurface: Color,
    val successFilled: Color,
    val warning: Color,
    val warningSurface: Color,
    val warningFilled: Color,
    val error: Color,
    val errorSurface: Color,
    val info: Color,
    val infoSurface: Color,
    val reward: Color,
    val promotional: Color,
    val isDark: Boolean
)

internal val AyooLightExtendedColors = AyooExtendedColors(
    surfaceElevated = AyooLightSurface,
    textOnSoft = AyooBrandDeepPink,
    navigationActive = AyooLightNavigationActive,
    navigationInactive = AyooLightTextSecondary,
    inputBackground = AyooLightSurface,
    inputHint = AyooLightTextSecondary,
    inputFocusBorder = AyooBrandPrimary,
    divider = AyooLightDivider,
    iconPrimary = AyooLightTextPrimary,
    iconSecondary = AyooLightTextSecondary,
    switchChecked = AyooBrandPrimary,
    progressActive = AyooBrandPrimary,
    disabledBackground = AyooLightDivider,
    disabledForeground = AyooLightDisabledForeground,
    success = Color(0xFF237B62),
    successSurface = Color(0xFFE7F5EE),
    successFilled = Color(0xFF237B62),
    warning = Color(0xFF8C5B12),
    warningSurface = Color(0xFFFFF4DE),
    warningFilled = Color(0xFF8C5B12),
    error = Color(0xFFBD4054),
    errorSurface = Color(0xFFFCECEF),
    info = Color(0xFF3577C5),
    infoSurface = Color(0xFFEAF2FC),
    reward = Color(0xFF5F4610),
    promotional = AyooLightNavigationActive,
    isDark = false
)

internal val AyooDarkExtendedColors = AyooExtendedColors(
    surfaceElevated = AyooDarkSurfaceElevated,
    textOnSoft = AyooDarkTextPrimary,
    navigationActive = AyooDarkNavigationActive,
    navigationInactive = AyooDarkTextSecondary,
    inputBackground = AyooDarkSurfaceElevated,
    inputHint = AyooDarkTextSecondary,
    inputFocusBorder = AyooDarkNavigationActive,
    divider = AyooDarkDivider,
    iconPrimary = AyooDarkTextPrimary,
    iconSecondary = AyooDarkTextSecondary,
    switchChecked = AyooDarkNavigationActive,
    progressActive = AyooDarkNavigationActive,
    disabledBackground = AyooDarkDisabledBackground,
    disabledForeground = AyooDarkTextSecondary,
    success = Color(0xFF69D4AC),
    successSurface = Color(0xFF193E35),
    successFilled = Color(0xFF237B62),
    warning = Color(0xFFF1C36D),
    warningSurface = Color(0xFF45371F),
    warningFilled = Color(0xFF8C5B12),
    error = Color(0xFFFF8798),
    errorSurface = Color(0xFF4A2731),
    info = Color(0xFF82B9FA),
    infoSurface = Color(0xFF1D3656),
    reward = Color(0xFFE7AD2B),
    promotional = AyooDarkNavigationActive,
    isDark = true
)

internal val LocalAyooExtendedColors = staticCompositionLocalOf { AyooDarkExtendedColors }

object AyooTheme {
    val colors: AyooExtendedColors
        @Composable get() = LocalAyooExtendedColors.current
}
