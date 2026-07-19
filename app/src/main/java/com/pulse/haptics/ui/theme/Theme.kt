package com.pulse.haptics.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Static fallback palettes (pre-API31 / dynamic-color-unavailable devices), built
 * from the full expressive tonal scheme defined in Color.kt.
 */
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
    surfaceContainerLowest = PulseLightTones.surfaceContainerLowest,
    surfaceContainerLow = PulseLightTones.surfaceContainerLow,
    surfaceContainer = PulseLightTones.surfaceContainer,
    surfaceContainerHigh = PulseLightTones.surfaceContainerHigh,
    surfaceContainerHighest = PulseLightTones.surfaceContainerHighest,
)

/**
 * Material You: dynamic color on Android 12+ (leverages the wallpaper-derived
 * palette both Pixel and One UI expose), falling back to a fixed brand seed
 * on older devices.
 */
@Composable
fun PulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content,
    )
}
