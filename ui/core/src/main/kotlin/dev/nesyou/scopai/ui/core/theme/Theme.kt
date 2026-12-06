package dev.nesyou.scopai.ui.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = NightGreen,
    onPrimary = NightOnGreen,
    primaryContainer = NightGreenContainer,
    onPrimaryContainer = NightInk,
    secondary = NightMutedInk,
    onSecondary = NightBackground,
    secondaryContainer = NightContainer,
    onSecondaryContainer = NightInk,
    tertiary = NightGreen,
    onTertiary = NightOnGreen,
    tertiaryContainer = NightGreenContainer,
    onTertiaryContainer = NightInk,
    background = NightBackground,
    onBackground = NightInk,
    surface = NightBackground,
    onSurface = NightInk,
    surfaceVariant = NightContainer,
    onSurfaceVariant = NightMutedInk,
    surfaceTint = NightGreen,
    inverseSurface = SelectedSage,
    inverseOnSurface = Ink,
    inversePrimary = ForestGreen,
    outline = NightOutline,
    outlineVariant = NightDivider,
    surfaceDim = NightBackground,
    surfaceBright = NightContainerHigh,
    surfaceContainerLowest = NightBackground,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightContainer,
    surfaceContainerHigh = NightContainerHigh,
    surfaceContainerHighest = NightDivider,
).withFixedColors()

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = SurfaceWhite,
    primaryContainer = SelectedSage,
    onPrimaryContainer = ForestGreen,
    secondary = MutedInk,
    onSecondary = SurfaceWhite,
    secondaryContainer = IconSage,
    onSecondaryContainer = Ink,
    tertiary = ForestGreen,
    onTertiary = SurfaceWhite,
    tertiaryContainer = SelectedSage,
    onTertiaryContainer = ForestGreen,
    background = WarmBackground,
    onBackground = Ink,
    surface = WarmBackground,
    onSurface = Ink,
    surfaceVariant = IconSage,
    onSurfaceVariant = MutedInk,
    surfaceTint = ForestGreen,
    inverseSurface = NightContainer,
    inverseOnSurface = WarmBackground,
    inversePrimary = NightGreen,
    outline = InputOutline,
    outlineVariant = SoftDivider,
    surfaceDim = DisabledSage,
    surfaceBright = SurfaceWhite,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = IconSage,
    surfaceContainer = SelectedSage,
    surfaceContainerHigh = SoftDivider,
    surfaceContainerHighest = DisabledSage,
).withFixedColors()

private fun ColorScheme.withFixedColors(): ColorScheme = copy(
    primaryFixed = SelectedSage,
    primaryFixedDim = NightGreen,
    onPrimaryFixed = Ink,
    onPrimaryFixedVariant = ForestGreen,
    secondaryFixed = IconSage,
    secondaryFixedDim = DisabledSage,
    onSecondaryFixed = Ink,
    onSecondaryFixedVariant = MutedInk,
    tertiaryFixed = SelectedSage,
    tertiaryFixedDim = NightGreen,
    onTertiaryFixed = Ink,
    onTertiaryFixedVariant = ForestGreen,
)

@Composable
fun GrainAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
