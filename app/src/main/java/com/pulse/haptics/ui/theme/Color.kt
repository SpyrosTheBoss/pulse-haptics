package com.pulse.haptics.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Pulse "Analog Heat" color system.
 *
 * Warmth over neutrality: every "black" and "white" carries a red-brown undertone,
 * and ember orange is the emotional primary — heat reads as vibration, which is what
 * this app is actually about. (The previous violet/teal scheme read as generic tech.)
 *
 * Convention: reference `MaterialTheme.colorScheme.*` rather than these constants
 * directly wherever possible, so light/dark switching stays free. Reach for the raw
 * seeds below only when a gradient or custom paint needs an on-brand color outside
 * the ColorScheme roles (see GradientArt.kt).
 *
 * Two usage rules that keep the system legible:
 *  - `primary` (ember) is reserved for haptic-related UI (status pill, equalizer bars,
 *    intensity fill), the active nav state, and live progress. Never a generic button color.
 *  - Big CTAs are `onBackground`-filled pills (cream on dark, warm-black on light), not
 *    primary-filled — that's what keeps ember meaning "haptics / live".
 */

// ---- Brand seeds -----------------------------------------------------------
val SeedEmber = Color(0xFFFF8A5C) // primary — heat/vibration
val SeedRose = Color(0xFFD14D72) // secondary
val SeedAmber = Color(0xFFE8B04B) // tertiary

// ---- Dark scheme tones (primary target) -------------------------------------
private val PrimaryDark = Color(0xFFFF8A5C)
private val OnPrimaryDark = Color(0xFF3A1508)
private val PrimaryContainerDark = Color(0xFF5C2812)
private val OnPrimaryContainerDark = Color(0xFFFFD9C2)

private val SecondaryDark = Color(0xFFD14D72)
private val OnSecondaryDark = Color(0xFF3C0A1C)
private val SecondaryContainerDark = Color(0xFF5E1A33)
private val OnSecondaryContainerDark = Color(0xFFFFD3DF)

private val TertiaryDark = Color(0xFFE8B04B)
private val OnTertiaryDark = Color(0xFF3B2705)
private val TertiaryContainerDark = Color(0xFF574012)
private val OnTertiaryContainerDark = Color(0xFFFFE5B0)

private val ErrorDark = Color(0xFFFF6E5E)
private val OnErrorDark = Color(0xFF400A05)
private val ErrorContainerDark = Color(0xFF5F1710)
private val OnErrorContainerDark = Color(0xFFFFD6CF)

private val BackgroundDark = Color(0xFF141010)
private val OnBackgroundDark = Color(0xFFF5EDE6)
private val SurfaceDark = Color(0xFF141010)
private val OnSurfaceDark = Color(0xFFF5EDE6)
private val SurfaceVariantDark = Color(0xFF2A201E)
private val OnSurfaceVariantDark = Color(0xFFC9BAB3)
private val OutlineDark = Color(0xFF8F7F78)
private val OutlineVariantDark = Color(0xFF3B2F2C)
private val InverseSurfaceDark = Color(0xFFF5EDE6)
private val InverseOnSurfaceDark = Color(0xFF2A201E)
private val InversePrimaryDark = Color(0xFFA34A26)

private val SurfaceContainerLowestDark = Color(0xFF0E0B0B)
private val SurfaceContainerLowDark = Color(0xFF1A1514)
private val SurfaceContainerDark = Color(0xFF1E1817)
private val SurfaceContainerHighDark = Color(0xFF28211F)
private val SurfaceContainerHighestDark = Color(0xFF332A28)

// ---- Light scheme tones (faithful inversion — same personality) --------------
private val PrimaryLight = Color(0xFFA34A26)
private val OnPrimaryLight = Color(0xFFFFFFFF)
private val PrimaryContainerLight = Color(0xFFFFDBCA)
private val OnPrimaryContainerLight = Color(0xFF380D00)

private val SecondaryLight = Color(0xFFA13056)
private val OnSecondaryLight = Color(0xFFFFFFFF)
private val SecondaryContainerLight = Color(0xFFFFD9E1)
private val OnSecondaryContainerLight = Color(0xFF3F0019)

private val TertiaryLight = Color(0xFF7A5817)
private val OnTertiaryLight = Color(0xFFFFFFFF)
private val TertiaryContainerLight = Color(0xFFFFDEA6)
private val OnTertiaryContainerLight = Color(0xFF271900)

private val ErrorLight = Color(0xFFB3271E)
private val OnErrorLight = Color(0xFFFFFFFF)
private val ErrorContainerLight = Color(0xFFFFDAD5)
private val OnErrorContainerLight = Color(0xFF410001)

private val BackgroundLight = Color(0xFFFBF3ED)
private val OnBackgroundLight = Color(0xFF211A17)
private val SurfaceLight = Color(0xFFFBF3ED)
private val OnSurfaceLight = Color(0xFF211A17)
private val SurfaceVariantLight = Color(0xFFF0DFD8)
private val OnSurfaceVariantLight = Color(0xFF52443F)
private val OutlineLight = Color(0xFF85736C)
private val OutlineVariantLight = Color(0xFFD7C2BA)
private val InverseSurfaceLight = Color(0xFF372F2C)
private val InverseOnSurfaceLight = Color(0xFFFCEEE7)
private val InversePrimaryLight = Color(0xFFFF8A5C)

private val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
private val SurfaceContainerLowLight = Color(0xFFF5EDE6)
private val SurfaceContainerLight = Color(0xFFEFE7E0)
private val SurfaceContainerHighLight = Color(0xFFEAE1DA)
private val SurfaceContainerHighestLight = Color(0xFFE4DBD4)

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
    val inverseSurface = InverseSurfaceDark
    val inverseOnSurface = InverseOnSurfaceDark
    val inversePrimary = InversePrimaryDark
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
    val inverseSurface = InverseSurfaceLight
    val inverseOnSurface = InverseOnSurfaceLight
    val inversePrimary = InversePrimaryLight
    val surfaceContainerLowest = SurfaceContainerLowestLight
    val surfaceContainerLow = SurfaceContainerLowLight
    val surfaceContainer = SurfaceContainerLight
    val surfaceContainerHigh = SurfaceContainerHighLight
    val surfaceContainerHighest = SurfaceContainerHighestLight
}

/**
 * Raw gradient palette (not tied to light/dark) for use in [GradientArt.kt].
 *
 * Ordered around the hue wheel rather than grouped by role, because the cover-art
 * generator only ever pairs a color with its circular neighbor here. That guarantees
 * every generated cover is an analogous duotone — teal bleeding into blue, violet into
 * magenta, coral into amber, amber back into teal (a warm/cool "sunset" pairing,
 * deliberate and still harmonious) — and never a clashing pair like amber directly
 * against magenta.
 */
val GradientPalette = listOf(
    Color(0xFF00D3B4), // teal
    Color(0xFF4B6AB8), // blue
    Color(0xFF8A4BB8), // violet
    Color(0xFFC94B9E), // magenta
    Color(0xFFFF6F91), // pink
    Color(0xFFD14D72), // rose
    Color(0xFFFF8A5C), // coral / ember
    Color(0xFFE8B04B), // amber
)
