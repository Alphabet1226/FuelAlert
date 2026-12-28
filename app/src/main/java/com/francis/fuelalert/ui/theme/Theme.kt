package com.francis.fuelalert.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.francis.fuelalert.data.ThemeMode

@Immutable
data class YouxiColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceRecessed: Color,
    val segmentTrack: Color,
    val segmentThumb: Color,
    val segmentThumbBorder: Color,
    val border: Color,
    val borderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val rise: Color,
    val riseSoft: Color,
    val drop: Color,
    val dropSoft: Color,
    val hold: Color,
    val holdSoft: Color,
    val accentPillBg: Color,
    val accentPillInk: Color
)

val LightYouxiColors = YouxiColors(
    isDark = false,
    canvas = Color(0xFFF6F5F1),
    surface = Color(0xFFFFFFFF),
    surfaceRecessed = Color(0xFFECEAE2),
    segmentTrack = Color(0xFFECEAE2),
    segmentThumb = Color(0xFFFFFFFF),
    segmentThumbBorder = Color(0xFFE3E0D7),
    border = Color(0xFFE6E3DA),
    borderSubtle = Color(0xFFF0EEE7),
    inkPrimary = Color(0xFF151618),
    inkSecondary = Color(0xFF5F6167),
    inkTertiary = Color(0xFF94969D),
    rise = Color(0xFFD6453A),
    riseSoft = Color(0xFFFCECEB),
    drop = Color(0xFF1D8859),
    dropSoft = Color(0xFFE6F4EC),
    hold = Color(0xFF8C6B2E),
    holdSoft = Color(0xFFF5EFE2),
    accentPillBg = Color(0xFF151618),
    accentPillInk = Color(0xFFF6F5F1)
)

val DarkYouxiColors = YouxiColors(
    isDark = true,
    canvas = Color(0xFF0D0E10),
    surface = Color(0xFF16181C),
    surfaceRecessed = Color(0xFF1F2229),
    segmentTrack = Color(0xFF14161A),
    segmentThumb = Color(0xFF282C35),
    segmentThumbBorder = Color(0xFF383D4A),
    border = Color(0xFF262A32),
    borderSubtle = Color(0xFF1E2128),
    inkPrimary = Color(0xFFF4F3EE),
    inkSecondary = Color(0xFF989CA6),
    inkTertiary = Color(0xFF656A75),
    rise = Color(0xFFF26D61),
    riseSoft = Color(0xFF2D1B1A),
    drop = Color(0xFF3CC488),
    dropSoft = Color(0xFF14281F),
    hold = Color(0xFFD6A852),
    holdSoft = Color(0xFF292317),
    accentPillBg = Color(0xFFF4F3EE),
    accentPillInk = Color(0xFF14161A)
)

val LocalYouxiColors = staticCompositionLocalOf { LightYouxiColors }

object YouxiTheme {
    val colors: YouxiColors
        @Composable
        get() = LocalYouxiColors.current
}

private val YouxiTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-2.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun YouxiFuelTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val youxiColors = if (useDark) DarkYouxiColors else LightYouxiColors
    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = youxiColors.accentPillBg,
            onPrimary = youxiColors.accentPillInk,
            background = youxiColors.canvas,
            onBackground = youxiColors.inkPrimary,
            surface = youxiColors.surface,
            onSurface = youxiColors.inkPrimary,
            surfaceVariant = youxiColors.surfaceRecessed,
            onSurfaceVariant = youxiColors.inkSecondary,
            outline = youxiColors.border
        )
    } else {
        lightColorScheme(
            primary = youxiColors.accentPillBg,
            onPrimary = youxiColors.accentPillInk,
            background = youxiColors.canvas,
            onBackground = youxiColors.inkPrimary,
            surface = youxiColors.surface,
            onSurface = youxiColors.inkPrimary,
            surfaceVariant = youxiColors.surfaceRecessed,
            onSurfaceVariant = youxiColors.inkSecondary,
            outline = youxiColors.border
        )
    }

    CompositionLocalProvider(LocalYouxiColors provides youxiColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = YouxiTypography,
            content = content
        )
    }
}
