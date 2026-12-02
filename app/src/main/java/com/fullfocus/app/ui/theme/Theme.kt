package com.fullfocus.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fullfocus.app.model.ThemeMode

data class FullFocusPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val isLight: Boolean
)

val AmoledPalette = FullFocusPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0A),
    surfaceElevated = Color(0xFF141414),
    border = Color(0xFF222222),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFF9A9A9A),
    textMuted = Color(0xFF5C5C5C),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF000000),
    isLight = false
)

val EInkPalette = FullFocusPalette(
    background = Color(0xFFF4F1EA),
    surface = Color(0xFFEBE6DC),
    surfaceElevated = Color(0xFFE2DCD0),
    border = Color(0xFFCFC8B8),
    textPrimary = Color(0xFF141413),
    textSecondary = Color(0xFF5A574F),
    textMuted = Color(0xFF8C877B),
    accent = Color(0xFF141413),
    onAccent = Color(0xFFF4F1EA),
    isLight = true
)

val SoftDarkPalette = FullFocusPalette(
    background = Color(0xFF111317),
    surface = Color(0xFF181B21),
    surfaceElevated = Color(0xFF22262E),
    border = Color(0xFF2D323D),
    textPrimary = Color(0xFFECEEF2),
    textSecondary = Color(0xFF98A0AE),
    textMuted = Color(0xFF646B78),
    accent = Color(0xFFE6EAF0),
    onAccent = Color(0xFF111317),
    isLight = false
)

val LocalFullFocusColors = staticCompositionLocalOf { AmoledPalette }

private val FullFocusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-2.0).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.0).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun FullFocusTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        ThemeMode.AMOLED -> AmoledPalette
        ThemeMode.E_INK -> EInkPalette
        ThemeMode.SOFT_DARK -> SoftDarkPalette
    }

    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = palette.background.toArgb()
                window.navigationBarColor = palette.background.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = palette.isLight
                insetsController.isAppearanceLightNavigationBars = palette.isLight
            }
        }
    }

    CompositionLocalProvider(LocalFullFocusColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FullFocusTypography,
            content = content
        )
    }
}
