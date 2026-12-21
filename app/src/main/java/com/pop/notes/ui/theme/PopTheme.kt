package com.pop.notes.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalPopColors = staticCompositionLocalOf<PopColorPalette> { PopDarkPalette }
val LocalPopTypography = staticCompositionLocalOf<PopTypography> { PopTypography() }
val LocalPopSpacing = staticCompositionLocalOf<PopSpacing> { PopSpacing() }
val LocalPopRadii = staticCompositionLocalOf<PopRadii> { PopRadii() }

object PopTheme {
    val colors: PopColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalPopColors.current

    val typography: PopTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalPopTypography.current

    val spacing: PopSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalPopSpacing.current

    val radii: PopRadii
        @Composable
        @ReadOnlyComposable
        get() = LocalPopRadii.current
}

@Composable
fun PopTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val popColors = if (darkTheme) PopDarkPalette else PopLightPalette
    val popTypography = PopTypography()
    val popSpacing = PopSpacing()
    val popRadii = PopRadii()

    val materialColorScheme: ColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = popColors.accent,
            onPrimary = popColors.onAccent,
            primaryContainer = popColors.surfaceElevated,
            onPrimaryContainer = popColors.textPrimary,
            secondary = popColors.textSecondary,
            onSecondary = popColors.background,
            secondaryContainer = popColors.badgeBackground,
            onSecondaryContainer = popColors.badgeText,
            background = popColors.background,
            onBackground = popColors.textPrimary,
            surface = popColors.surface,
            onSurface = popColors.textPrimary,
            surfaceVariant = popColors.surfaceElevated,
            onSurfaceVariant = popColors.textSecondary,
            surfaceContainerHigh = popColors.surfaceElevated,
            surfaceContainerHighest = popColors.surfacePressed,
            outline = popColors.borderStrong,
            outlineVariant = popColors.borderHairline,
            error = popColors.statusOverdue,
            onError = popColors.background
        )
    } else {
        lightColorScheme(
            primary = popColors.accent,
            onPrimary = popColors.onAccent,
            primaryContainer = popColors.surfaceElevated,
            onPrimaryContainer = popColors.textPrimary,
            secondary = popColors.textSecondary,
            onSecondary = popColors.background,
            secondaryContainer = popColors.badgeBackground,
            onSecondaryContainer = popColors.badgeText,
            background = popColors.background,
            onBackground = popColors.textPrimary,
            surface = popColors.surface,
            onSurface = popColors.textPrimary,
            surfaceVariant = popColors.surfaceElevated,
            onSurfaceVariant = popColors.textSecondary,
            surfaceContainerHigh = popColors.surfaceElevated,
            surfaceContainerHighest = popColors.surfacePressed,
            outline = popColors.borderStrong,
            outlineVariant = popColors.borderHairline,
            error = popColors.statusOverdue,
            onError = popColors.onAccent
        )
    }

    val materialTypography = Typography(
        headlineSmall = popTypography.editorTitle,
        titleMedium = popTypography.noteTitle,
        bodyLarge = popTypography.noteBody,
        bodyMedium = popTypography.bodyMedium,
        bodySmall = popTypography.caption,
        labelLarge = popTypography.buttonLabel,
        labelMedium = popTypography.sectionHeader,
        labelSmall = popTypography.badge
    )

    val materialShapes = Shapes(
        extraSmall = RoundedCornerShape(popRadii.none),
        small = RoundedCornerShape(popRadii.sharp),
        medium = RoundedCornerShape(popRadii.sharp),
        large = RoundedCornerShape(popRadii.subtle),
        extraLarge = RoundedCornerShape(popRadii.subtle)
    )

    CompositionLocalProvider(
        LocalPopColors provides popColors,
        LocalPopTypography provides popTypography,
        LocalPopSpacing provides popSpacing,
        LocalPopRadii provides popRadii
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = materialTypography,
            shapes = materialShapes,
            content = content
        )
    }
}
