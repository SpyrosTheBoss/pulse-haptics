package com.pulse.haptics.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import kotlin.math.abs

/**
 * Deterministic "generated cover art" gradients.
 *
 * Pulse has no image loading library and does not extract embedded album art.
 * Instead, every song gets a stable, attractive gradient derived purely from a
 * hash of its [seed] (song id or title) — same seed always produces the same
 * brush, so art stays stable across recompositions/process death without any
 * caching layer.
 *
 * This file is a standalone utility: it only depends on [GradientPalette] from
 * Color.kt and the Compose UI graphics API, so other units can import
 * [gradientArtBrush] without pulling in anything else from this package.
 */

/**
 * Returns a deterministic linear gradient [Brush] for the given [seed].
 *
 * Picks two or three colors out of [GradientPalette] and a diagonal direction,
 * both derived from [seed]'s hash, so the same seed always renders identically.
 */
fun gradientArtBrush(seed: String): Brush {
    val hash = stableHash(seed)
    val palette = GradientPalette
    val size = palette.size

    // Colors are only ever paired with their circular neighbor (see the ordering
    // comment on GradientPalette), never picked independently -- that keeps every
    // generated cover an analogous, on-brand duotone (teal-into-violet,
    // violet-into-magenta, coral-into-amber, ...) instead of the clashing
    // combinations a fully random pairing produces (e.g. amber directly against
    // magenta). The direction of the pair still varies with the hash for variety.
    val startIndex = Math.floorMod(hash, size)
    val step = if ((hash and 1) == 0) 1 else -1
    val endIndex = Math.floorMod(startIndex + step, size)

    // Derive a pseudo-random diagonal direction from the hash so gradients aren't
    // all rendered top-left-to-bottom-right.
    val angleBucket = Math.floorMod(hash / size, 4)
    val (start, end) = when (angleBucket) {
        0 -> Offset(0f, 0f) to Offset(1f, 1f)
        1 -> Offset(1f, 0f) to Offset(0f, 1f)
        2 -> Offset(0f, 1f) to Offset(1f, 0f)
        else -> Offset(0.5f, 0f) to Offset(0.5f, 1f)
    }

    return Brush.linearGradient(
        colors = listOf(palette[startIndex], palette[endIndex]),
        start = start,
        end = end,
    )
}

/**
 * Returns a deterministic radial gradient [Brush] variant, useful for circular
 * surfaces (avatars, mini-player art) where a linear gradient would look flat.
 */
fun gradientArtBrushRadial(seed: String): Brush {
    val hash = stableHash(seed)
    val palette = GradientPalette
    val centerIndex = Math.floorMod(hash, palette.size)
    val edgeIndex = Math.floorMod(hash / palette.size, palette.size).let {
        if (it == centerIndex) (it + 1) % palette.size else it
    }
    return Brush.radialGradient(
        colors = listOf(palette[centerIndex], palette[edgeIndex]),
    )
}

/**
 * A stable string hash (unlike [String.hashCode], which is not guaranteed
 * consistent across JVM versions/platforms) so gradients are reproducible
 * across app updates and Kotlin/JVM versions.
 */
private fun stableHash(seed: String): Int {
    var hash = 0
    for (ch in seed) {
        hash = (hash * 31 + ch.code)
    }
    return abs(hash)
}
