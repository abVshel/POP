package com.pop.notes.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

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
private fun rememberAnimatedPopColors(target: PopColorPalette): PopColorPalette {
    val spec = tween<Color>(
        durationMillis = PopMotion.themeTransitionMs,
        easing = FastOutSlowInEasing
    )
    val background by animateColorAsState(target.background, spec, label = "pop_bg")
    val surface by animateColorAsState(target.surface, spec, label = "pop_surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, spec, label = "pop_surface_elevated")
    val surfacePressed by animateColorAsState(target.surfacePressed, spec, label = "pop_surface_pressed")
    val borderHairline by animateColorAsState(target.borderHairline, spec, label = "pop_border_hairline")
    val borderStrong by animateColorAsState(target.borderStrong, spec, label = "pop_border_strong")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "pop_text_primary")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "pop_text_secondary")
    val textMuted by animateColorAsState(target.textMuted, spec, label = "pop_text_muted")
    val accent by animateColorAsState(target.accent, spec, label = "pop_accent")
    val onAccent by animateColorAsState(target.onAccent, spec, label = "pop_on_accent")
    val dotGrid by animateColorAsState(target.dotGrid, spec, label = "pop_dot_grid")
    val badgeBackground by animateColorAsState(target.badgeBackground, spec, label = "pop_badge_bg")
    val badgeText by animateColorAsState(target.badgeText, spec, label = "pop_badge_text")
    val statusOverdue by animateColorAsState(target.statusOverdue, spec, label = "pop_status_overdue")
    val statusDone by animateColorAsState(target.statusDone, spec, label = "pop_status_done")
    val statusSnoozed by animateColorAsState(target.statusSnoozed, spec, label = "pop_status_snoozed")
    val danger by animateColorAsState(target.danger, spec, label = "pop_danger")
    val dangerContainer by animateColorAsState(target.dangerContainer, spec, label = "pop_danger_container")
    val scrim by animateColorAsState(target.scrim, spec, label = "pop_scrim")

    return PopColorPalette(
        isDark = target.isDark,
        background = background,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfacePressed = surfacePressed,
        borderHairline = borderHairline,
        borderStrong = borderStrong,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        accent = accent,
        onAccent = onAccent,
        dotGrid = dotGrid,
        badgeBackground = badgeBackground,
        badgeText = badgeText,
        statusOverdue = statusOverdue,
        statusDone = statusDone,
        statusSnoozed = statusSnoozed,
        danger = danger,
        dangerContainer = dangerContainer,
        scrim = scrim
    )
}

@Composable
fun PopTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val targetPalette = if (darkTheme) PopDarkPalette else PopLightPalette
    val popColors = rememberAnimatedPopColors(targetPalette)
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
        medium = RoundedCornerShape(popRadii.subtle),
        large = RoundedCornerShape(popRadii.pill),
        extraLarge = RoundedCornerShape(popRadii.pill)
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
