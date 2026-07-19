package com.pulse.haptics.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Pulse corner-radius scale.
 *
 * Convention for other units (match this so the app reads as one system):
 *  - xs   ( 4dp) — chips, small badges, tight controls (e.g. haptic-strength dots)
 *  - sm   (12dp) — buttons, text fields, list-row backgrounds
 *  - md   (20dp) — cards, sheets, dialogs — the default "card" radius
 *  - lg   (28dp) — hero surfaces: now-playing art, large feature cards, bottom sheets
 *  - full (50%)  — pills, avatars, play/pause FAB, fully-rounded controls
 *
 * Use [PulseShapes] wherever a Material3 component accepts a `Shapes` object,
 * and the named `Radius*` constants directly when hand-rolling a `clip(RoundedCornerShape(...))`.
 */
val RadiusXs = 4.dp
val RadiusSm = 12.dp
val RadiusMd = 20.dp
val RadiusLg = 28.dp
val RadiusFullPercent = 50 // use RoundedCornerShape(percent = RadiusFullPercent) for pill shapes

val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(RadiusXs),
    small = RoundedCornerShape(RadiusSm),
    medium = RoundedCornerShape(RadiusMd),
    large = RoundedCornerShape(RadiusLg),
    extraLarge = RoundedCornerShape(RadiusLg + 8.dp),
)
