package com.pulse.haptics.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Pulse "Analog Heat" corner-radius scale.
 *
 * The signature is **pill-heavy**: anything interactive and standalone (buttons, chips,
 * the nav island, sliders, the search field) is fully rounded. Rectangular radii are
 * reserved for *content* — covers and cards — so shape alone tells you what you can press.
 *
 *  - xs   ( 6dp) — inline chips inside mono readouts
 *  - sm   (12dp) — cover thumbnails on 44–52dp rows
 *  - md   (16dp) — grid cover art, list highlight cards
 *  - lg   (20dp) — Settings control cards
 *  - xl   (26dp) — large glass sheets
 *  - full (50%)  — island, pills, chips, buttons, sliders, the onboarding orb
 *
 * Use [PulseShapes] wherever a Material3 component accepts a `Shapes` object, and the
 * named `Radius*` constants when hand-rolling a `clip(RoundedCornerShape(...))`.
 */
val RadiusXs = 6.dp
val RadiusSm = 12.dp
val RadiusMd = 16.dp
val RadiusLg = 20.dp
val RadiusXl = 26.dp
val RadiusFullPercent = 50 // use RoundedCornerShape(percent = RadiusFullPercent) for pill shapes

val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(RadiusXs),
    small = RoundedCornerShape(RadiusSm),
    medium = RoundedCornerShape(RadiusMd),
    large = RoundedCornerShape(RadiusLg),
    extraLarge = RoundedCornerShape(RadiusXl),
)
