package com.pop.notes.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single Source of Truth for ALL colors, typography, spacing, radii, and motion timings in POP.
 * Do NOT declare hardcoded hex Color(0x...) values outside this file.
 */
@Immutable
data class PopColorPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfacePressed: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val dotGrid: Color,
    val badgeBackground: Color,
    val badgeText: Color,
    val statusOverdue: Color,
    val statusDone: Color,
    val statusSnoozed: Color,
    val danger: Color,
    val dangerContainer: Color,
    val scrim: Color
)

val PopDarkPalette = PopColorPalette(
    isDark = true,
    background = Color(0xFF141514),
    surface = Color(0xFF1A1B19),
    surfaceElevated = Color(0xFF222421),
    surfacePressed = Color(0xFF2B2D29),
    borderHairline = Color(0xFF2F312D),
    borderStrong = Color(0xFF4E524B),
    textPrimary = Color(0xFFF2F2ED),
    textSecondary = Color(0xFFC6C7C0),
    textMuted = Color(0xFF858880),
    accent = Color(0xFFF2F2ED),
    onAccent = Color(0xFF141514),
    dotGrid = Color(0xFF3A3D38),
    badgeBackground = Color(0xFF242622),
    badgeText = Color(0xFFE6E6E1),
    statusOverdue = Color(0xFFD98A7A),
    statusDone = Color(0xFF92A68E),
    statusSnoozed = Color(0xFFC8BE94),
    danger = Color(0xFFE05252),
    dangerContainer = Color(0xFF2B1C1C),
    scrim = Color(0xB80A0B0A)
)

val PopLightPalette = PopColorPalette(
    isDark = false,
    background = Color(0xFFE6E6E1),
    surface = Color(0xFFEFEFE9),
    surfaceElevated = Color(0xFFF7F7F2),
    surfacePressed = Color(0xFFDCDCD5),
    borderHairline = Color(0xFFC8C9C1),
    borderStrong = Color(0xFF8F928A),
    textPrimary = Color(0xFF141514),
    textSecondary = Color(0xFF3B3D39),
    textMuted = Color(0xFF686B63),
    accent = Color(0xFF141514),
    onAccent = Color(0xFFF2F2ED),
    dotGrid = Color(0xFFB5B7AF),
    badgeBackground = Color(0xFFDCDCD5),
    badgeText = Color(0xFF141514),
    statusOverdue = Color(0xFF9E4335),
    statusDone = Color(0xFF3F5E3B),
    statusSnoozed = Color(0xFF7A6930),
    danger = Color(0xFFB83232),
    dangerContainer = Color(0xFFEDDDDD),
    scrim = Color(0x88141514)
)

@Immutable
data class PopSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp
)

@Immutable
data class PopRadii(
    val none: Dp = 0.dp,
    val sharp: Dp = 4.dp,
    val subtle: Dp = 6.dp,
    val pill: Dp = 8.dp,
    val borderWidth: Dp = 1.dp
)

object PopMotion {
    const val microMs: Int = 120
    const val standardMs: Int = 240
    const val themeTransitionMs: Int = 320
    const val disintegrationMs: Int = 400
    const val splashMs: Int = 850
    const val shakeMs: Int = 340
}

@Immutable
data class PopTypography(
    val masthead: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 3.sp,
        fontFeatureSettings = "tnum"
    ),
    val greeting: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    val sectionHeader: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    val timestamp: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum"
    ),
    val badge: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    val codeLine: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum"
    ),
    val buttonLabel: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    val noteTitle: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    val editorTitle: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    val noteBody: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp
    ),
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    val caption: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)
