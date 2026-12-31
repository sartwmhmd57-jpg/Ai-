package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val CinemaDarkColorScheme = darkColorScheme(
    primary = CinemaGold,
    onPrimary = OnCinemaGold,
    primaryContainer = CinemaGoldDark,
    onPrimaryContainer = CinemaGoldLight,
    secondary = DirectorCrimson,
    onSecondary = OnDirectorCrimson,
    secondaryContainer = DirectorCrimsonDark,
    onSecondaryContainer = DirectorCrimson,
    tertiary = StudioTeal,
    onTertiary = OnStudioTeal,
    tertiaryContainer = StudioTealDark,
    onTertiaryContainer = StudioTeal,
    background = ObsidianVoid,
    onBackground = IvoryInk,
    surface = SlateSurface,
    onSurface = IvoryInk,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = SilverMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHighlight,
    surfaceContainerHighest = BorderSubtle,
    outline = BorderSubtle,
    outlineVariant = SlateElevated,
    error = ErrorCoral,
    onError = ObsidianVoid
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KhalfMashhadTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = CinemaDarkColorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
