package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/**
 * One app-wide Material typography scale.
 *
 * FontFamily.Default deliberately keeps the native Android sans-serif rather
 * than introducing a bundled font that could change the approved NotesHome
 * appearance. Explicit sizes, line heights and weights prevent Material3
 * defaults from drifting between screens and components.
 */
internal val AppMaterialTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light),
    displayMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Light),
    displaySmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal),
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    headlineSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

internal data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val accent: Color,
    val inProgress: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val divider: Color
)

internal fun appColorsForTheme(dark: Boolean, themeColors: CustomThemeColors): AppColors {
    val secondary = Color(0xFF8E8E93)
    val background = appBackgroundColor(dark)
    return AppColors(
        background = background,
        surface = background,
        surfaceVariant = themeColors.topBar,
        primaryText = if (dark) Color.White else Color.Black,
        secondaryText = secondary,
        mutedText = secondary.copy(alpha = 0.65f),
        accent = themeColors.addButton,
        inProgress = Color(0xFF4CAF50),
        success = if (dark) Color(0xFF86C99A) else Color(0xFF26734D),
        warning = Color(0xFFFF9800),
        error = if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E),
        divider = if (dark) Color(0xFF282828) else Color(0xFFC4C4CA)
    )
}

internal fun recordStatusColor(status: RecordStatus, colors: AppColors): Color = when (status) {
    RecordStatus.WAITING -> colors.secondaryText
    RecordStatus.IN_PROGRESS -> colors.inProgress
    RecordStatus.PAUSED -> colors.warning
    RecordStatus.COMPLETED -> colors.success
    RecordStatus.CANCELLED -> colors.mutedText
    RecordStatus.MISSED -> colors.error
}

internal val LocalAppBaseDensity = androidx.compose.runtime.staticCompositionLocalOf { Density(1f, 1f) }

internal val LocalAppColors = androidx.compose.runtime.staticCompositionLocalOf {
    appColorsForTheme(dark = false, themeColors = defaultCustomThemeColors)
}

@Composable
internal fun NotesTheme(dark: Boolean, themeColors: CustomThemeColors, content: @Composable () -> Unit) {
    val appColors = androidx.compose.runtime.remember(dark, themeColors) {
        appColorsForTheme(dark, themeColors)
    }
    val scheme = if (dark) darkColorScheme(
        primary = appColors.accent, onPrimary = noteTextColor(appColors.accent),
        background = appColors.background, onBackground = appColors.primaryText,
        surface = appColors.surface, onSurface = appColors.primaryText,
        surfaceVariant = appColors.surfaceVariant, onSurfaceVariant = appColors.secondaryText,
        outline = appColors.divider, error = appColors.error
    ) else lightColorScheme(
        primary = appColors.accent, onPrimary = noteTextColor(appColors.accent),
        background = appColors.background, onBackground = appColors.primaryText,
        surface = appColors.surface, onSurface = appColors.primaryText,
        surfaceVariant = appColors.surfaceVariant, onSurfaceVariant = appColors.secondaryText,
        outline = appColors.divider, error = appColors.error
    )
    val baseDensity = LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppColors provides appColors,
        LocalAppBaseDensity provides baseDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppMaterialTypography,
            content = content
        )
    }
}
