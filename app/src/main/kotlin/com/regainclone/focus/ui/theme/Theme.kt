package com.regainclone.focus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RegainDarkScheme = darkColorScheme(
    primary = FocusMint,
    onPrimary = FocusOnMint,
    primaryContainer = FocusMintContainer,
    onPrimaryContainer = FocusMint,
    secondary = FocusIndigo,
    onSecondary = ObsidianBackground,
    secondaryContainer = FocusIndigoContainer,
    onSecondaryContainer = FocusIndigo,
    tertiary = FocusAmber,
    onTertiary = ObsidianBackground,
    tertiaryContainer = FocusAmberContainer,
    onTertiaryContainer = FocusAmber,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = FocusCrimson,
    onError = ObsidianBackground,
    errorContainer = FocusCrimsonContainer,
    onErrorContainer = FocusCrimson
)

@Composable
fun RegainCloneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RegainDarkScheme,
        typography = RegainTypography,
        content = content
    )
}

