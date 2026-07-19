package com.pulse.haptics.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Pulse expressive color system.
 *
 * Built from two brand seeds — a violet primary and a teal secondary — expanded
 * into a full Material3 tonal scheme with a warm coral/amber tertiary accent for
 * energetic highlights (beat markers, waveform peaks, record/live indicators).
 *
 * Convention for other units: reference `MaterialTheme.colorScheme.*` rather than
 * these constants directly wherever possible, so light/dark switching stays free.
 * Reach for the raw seeds below only when a gradient or custom paint needs an
 * on-brand color outside the ColorScheme roles (see GradientArt.kt).
 */

// ---- Brand seeds -----------------------------------------------------------
val SeedPrimary = Color(0xFF7C5CFF) // violet
val SeedSecondary = Color(0xFF00D3B4) // teal
val SeedTertiary = Color(0xFFFF6F91) // warm coral/pink accent

// ---- Dark scheme tones ------------------------------------------------------
private val PrimaryDark = Color(0xFFB9A6FF)
private val OnPrimaryDark = Color(0xFF381E85)
private val PrimaryContainerDark = Color(0xFF4F359E)
private val OnPrimaryContainerDark = Color(0xFFE3D9FF)

private val SecondaryDark = Color(0xFF6FF5DE)
private val OnSecondaryDark = Color(0xFF00382F)
private val SecondaryContainerDark = Color(0xFF005143)
private val OnSecondaryContainerDark = Color(0xFF8CFFE9)

private val TertiaryDark = Color(0xFFFFB1C2)
private val OnTertiaryDark = Color(0xFF5E1129)
private val TertiaryContainerDark = Color(0xFF7D2A41)
private val OnTertiaryContainerDark = Color(0xFFFFD9E1)

private val ErrorDark = Color(0xFFFFB4AB)
private val OnErrorDark = Color(0xFF690005)
private val ErrorContainerDark = Color(0xFF93000A)
private val OnErrorContainerDark = Color(0xFFFFDAD6)

private val BackgroundDark = Color(0xFF141218)
private val OnBackgroundDark = Color(0xFFE6E1E9)
private val SurfaceDark = Color(0xFF141218)
private val OnSurfaceDark = Color(0xFFE6E1E9)
private val SurfaceVariantDark = Color(0xFF49454E)
private val OnSurfaceVariantDark = Color(0xFFCAC4CF)
private val OutlineDark = Color(0xFF948F99)
private val OutlineVariantDark = Color(0xFF49454E)

private val SurfaceContainerLowestDark = Color(0xFF0F0D13)
private val SurfaceContainerLowDark = Color(0xFF1D1B21)
private val SurfaceContainerDark = Color(0xFF211F25)
private val SurfaceContainerHighDark = Color(0xFF2B2930)
private val SurfaceContainerHighestDark = Color(0xFF36333B)

// ---- Light scheme tones ------------------------------------------------------
private val PrimaryLight = Color(0xFF6247C6)
private val OnPrimaryLight = Color(0xFFFFFFFF)
private val PrimaryContainerLight = Color(0xFFE7DEFF)
private val OnPrimaryContainerLight = Color(0xFF1E0060)

private val SecondaryLight = Color(0xFF006C5B)
private val OnSecondaryLight = Color(0xFFFFFFFF)
private val SecondaryContainerLight = Color(0xFF7FF8DE)
private val OnSecondaryContainerLight = Color(0xFF00201A)

private val TertiaryLight = Color(0xFFA83A54)
private val OnTertiaryLight = Color(0xFFFFFFFF)
private val TertiaryContainerLight = Color(0xFFFFD9E1)
private val OnTertiaryContainerLight = Color(0xFF3F0018)

private val ErrorLight = Color(0xFFBA1A1A)
private val OnErrorLight = Color(0xFFFFFFFF)
private val ErrorContainerLight = Color(0xFFFFDAD6)
private val OnErrorContainerLight = Color(0xFF410002)

private val BackgroundLight = Color(0xFFFFFBFF)
private val OnBackgroundLight = Color(0xFF1D1B20)
private val SurfaceLight = Color(0xFFFFFBFF)
private val OnSurfaceLight = Color(0xFF1D1B20)
private val SurfaceVariantLight = Color(0xFFE7E0EB)
private val OnSurfaceVariantLight = Color(0xFF49454E)
private val OutlineLight = Color(0xFF7A757F)
private val OutlineVariantLight = Color(0xFFCAC4CF)

private val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
private val SurfaceContainerLowLight = Color(0xFFF7F1FA)
private val SurfaceContainerLight = Color(0xFFF1ECF4)
private val SurfaceContainerHighLight = Color(0xFFEBE6EE)
private val SurfaceContainerHighestLight = Color(0xFFE5DFE9)

/** Grouped tonal roles for the dark scheme, consumed by [Theme.kt]. */
object PulseDarkTones {
    val primary = PrimaryDark
    val onPrimary = OnPrimaryDark
    val primaryContainer = PrimaryContainerDark
    val onPrimaryContainer = OnPrimaryContainerDark
    val secondary = SecondaryDark
    val onSecondary = OnSecondaryDark
    val secondaryContainer = SecondaryContainerDark
    val onSecondaryContainer = OnSecondaryContainerDark
    val tertiary = TertiaryDark
    val onTertiary = OnTertiaryDark
    val tertiaryContainer = TertiaryContainerDark
    val onTertiaryContainer = OnTertiaryContainerDark
    val error = ErrorDark
    val onError = OnErrorDark
    val errorContainer = ErrorContainerDark
    val onErrorContainer = OnErrorContainerDark
    val background = BackgroundDark
    val onBackground = OnBackgroundDark
    val surface = SurfaceDark
    val onSurface = OnSurfaceDark
    val surfaceVariant = SurfaceVariantDark
    val onSurfaceVariant = OnSurfaceVariantDark
    val outline = OutlineDark
    val outlineVariant = OutlineVariantDark
    val surfaceContainerLowest = SurfaceContainerLowestDark
    val surfaceContainerLow = SurfaceContainerLowDark
    val surfaceContainer = SurfaceContainerDark
    val surfaceContainerHigh = SurfaceContainerHighDark
    val surfaceContainerHighest = SurfaceContainerHighestDark
}

/** Grouped tonal roles for the light scheme, consumed by [Theme.kt]. */
object PulseLightTones {
    val primary = PrimaryLight
    val onPrimary = OnPrimaryLight
    val primaryContainer = PrimaryContainerLight
    val onPrimaryContainer = OnPrimaryContainerLight
    val secondary = SecondaryLight
    val onSecondary = OnSecondaryLight
    val secondaryContainer = SecondaryContainerLight
    val onSecondaryContainer = OnSecondaryContainerLight
    val tertiary = TertiaryLight
    val onTertiary = OnTertiaryLight
    val tertiaryContainer = TertiaryContainerLight
    val onTertiaryContainer = OnTertiaryContainerLight
    val error = ErrorLight
    val onError = OnErrorLight
    val errorContainer = ErrorContainerLight
    val onErrorContainer = OnErrorContainerLight
    val background = BackgroundLight
    val onBackground = OnBackgroundLight
    val surface = SurfaceLight
    val onSurface = OnSurfaceLight
    val surfaceVariant = SurfaceVariantLight
    val onSurfaceVariant = OnSurfaceVariantLight
    val outline = OutlineLight
    val outlineVariant = OutlineVariantLight
    val surfaceContainerLowest = SurfaceContainerLowestLight
    val surfaceContainerLow = SurfaceContainerLowLight
    val surfaceContainer = SurfaceContainerLight
    val surfaceContainerHigh = SurfaceContainerHighLight
    val surfaceContainerHighest = SurfaceContainerHighestLight
}

/**
 * Raw gradient palette (not tied to light/dark) for use in [GradientArt.kt].
 *
 * Ordered around the hue wheel (teal -> violet -> magenta -> coral -> amber ->
 * back to teal) rather than grouped by role, because [gradientArtBrush] only ever
 * pairs a color with its circular neighbor here. That guarantees every generated
 * cover is an analogous duotone -- teal bleeding into violet, magenta into coral,
 * amber into teal (a warm/cool "sunset" pairing, deliberate and still harmonious)
 * -- and never a clashing pair like amber directly against magenta.
 */
val GradientPalette = listOf(
    SeedSecondary, // teal
    Color(0xFF00877A), // deep teal
    Color(0xFF4F359E), // deep violet
    SeedPrimary, // violet
    Color(0xFFB9497C), // muted magenta
    SeedTertiary, // coral/pink
    Color(0xFFFFA357), // amber highlight
)
