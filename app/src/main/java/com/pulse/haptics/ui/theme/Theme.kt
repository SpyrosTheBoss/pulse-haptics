package com.pulse.haptics.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.pulse.haptics.data.prefs.ThemeMode

private val DarkColors = darkColorScheme(
    primary = PulseDarkTones.primary,
    onPrimary = PulseDarkTones.onPrimary,
    primaryContainer = PulseDarkTones.primaryContainer,
    onPrimaryContainer = PulseDarkTones.onPrimaryContainer,
    secondary = PulseDarkTones.secondary,
    onSecondary = PulseDarkTones.onSecondary,
    secondaryContainer = PulseDarkTones.secondaryContainer,
    onSecondaryContainer = PulseDarkTones.onSecondaryContainer,
    tertiary = PulseDarkTones.tertiary,
    onTertiary = PulseDarkTones.onTertiary,
    tertiaryContainer = PulseDarkTones.tertiaryContainer,
    onTertiaryContainer = PulseDarkTones.onTertiaryContainer,
    error = PulseDarkTones.error,
    onError = PulseDarkTones.onError,
    errorContainer = PulseDarkTones.errorContainer,
    onErrorContainer = PulseDarkTones.onErrorContainer,
    background = PulseDarkTones.background,
    onBackground = PulseDarkTones.onBackground,
    surface = PulseDarkTones.surface,
    onSurface = PulseDarkTones.onSurface,
    surfaceVariant = PulseDarkTones.surfaceVariant,
    onSurfaceVariant = PulseDarkTones.onSurfaceVariant,
    outline = PulseDarkTones.outline,
    outlineVariant = PulseDarkTones.outlineVariant,
    inverseSurface = PulseDarkTones.inverseSurface,
    inverseOnSurface = PulseDarkTones.inverseOnSurface,
    inversePrimary = PulseDarkTones.inversePrimary,
    surfaceContainerLowest = PulseDarkTones.surfaceContainerLowest,
    surfaceContainerLow = PulseDarkTones.surfaceContainerLow,
    surfaceContainer = PulseDarkTones.surfaceContainer,
    surfaceContainerHigh = PulseDarkTones.surfaceContainerHigh,
    surfaceContainerHighest = PulseDarkTones.surfaceContainerHighest,
)

private val LightColors = lightColorScheme(
    primary = PulseLightTones.primary,
    onPrimary = PulseLightTones.onPrimary,
    primaryContainer = PulseLightTones.primaryContainer,
    onPrimaryContainer = PulseLightTones.onPrimaryContainer,
    secondary = PulseLightTones.secondary,
    onSecondary = PulseLightTones.onSecondary,
    secondaryContainer = PulseLightTones.secondaryContainer,
    onSecondaryContainer = PulseLightTones.onSecondaryContainer,
    tertiary = PulseLightTones.tertiary,
    onTertiary = PulseLightTones.onTertiary,
    tertiaryContainer = PulseLightTones.tertiaryContainer,
    onTertiaryContainer = PulseLightTones.onTertiaryContainer,
    error = PulseLightTones.error,
    onError = PulseLightTones.onError,
    errorContainer = PulseLightTones.errorContainer,
    onErrorContainer = PulseLightTones.onErrorContainer,
    background = PulseLightTones.background,
    onBackground = PulseLightTones.onBackground,
    surface = PulseLightTones.surface,
    onSurface = PulseLightTones.onSurface,
    surfaceVariant = PulseLightTones.surfaceVariant,
    onSurfaceVariant = PulseLightTones.onSurfaceVariant,
    outline = PulseLightTones.outline,
    outlineVariant = PulseLightTones.outlineVariant,
    inverseSurface = PulseLightTones.inverseSurface,
    inverseOnSurface = PulseLightTones.inverseOnSurface,
    inversePrimary = PulseLightTones.inversePrimary,
    surfaceContainerLowest = PulseLightTones.surfaceContainerLowest,
    surfaceContainerLow = PulseLightTones.surfaceContainerLow,
    surfaceContainer = PulseLightTones.surfaceContainer,
    surfaceContainerHigh = PulseLightTones.surfaceContainerHigh,
    surfaceContainerHighest = PulseLightTones.surfaceContainerHighest,
)

/**
 * Analog Heat is a designed identity, not a neutral container, so this deliberately does
 * **not** use Material You dynamic color: wallpaper-derived tones on Android 12+ would
 * replace the ember palette wholesale and the app would stop looking like itself.
 */
@Composable
fun PulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content,
    )
}
