package com.pulse.haptics.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic "generated cover art".
 *
 * Pulse has no image loading library and does not extract embedded album art. Every song
 * instead gets a stable, designed-looking cover derived purely from a hash of its [seed]
 * (song id or title) — the same seed always produces the same art, so covers stay stable
 * across recompositions and process death without any caching layer.
 *
 * Three layers, in order:
 *  1. **Duotone gradient** between two *neighboring* hues on [GradientPalette]'s wheel, at a
 *     hashed 120–160° angle. Neighbor-only pairing is what keeps every cover harmonious —
 *     see the ordering note on [GradientPalette].
 *  2. **Radial light**: an off-center white highlight, giving each cover its own light source.
 *     Never dead-center, which is what would make it read as a generated blob.
 *  3. **Grain**: static 1px scanlines. The single cheapest thing that stops a flat gradient
 *     from looking like a CSS demo.
 *
 * Layer 1 is available on its own as [gradientArtBrush] for small surfaces (thumbnails,
 * chips) where the highlight and grain would be invisible anyway. Use [gradientArt] — the
 * full three-layer treatment — for anything 100dp or larger.
 */

/** The two neighboring wheel hues this seed resolves to. Shared by every layer and by the Player. */
fun gradientArtHues(seed: String): Pair<Color, Color> {
    val hash = stableHash(seed)
    val palette = GradientPalette
    val startIndex = Math.floorMod(hash, palette.size)
    val step = if ((hash and 1) == 0) 1 else -1
    val endIndex = Math.floorMod(startIndex + step, palette.size)
    return palette[startIndex] to palette[endIndex]
}

/**
 * Layer 1 only: the duotone linear gradient, angled 120–160° from the seed's hash.
 *
 * Kept as a plain [Brush] (rather than folded into [gradientArt]) so small surfaces can
 * pass it straight to `Modifier.background(...)`.
 */
fun gradientArtBrush(seed: String): Brush {
    val (from, to) = gradientArtHues(seed)
    val hash = stableHash(seed)

    // 120-160 degrees, in 5 hashed steps. Shallow enough that the gradient always reads as
    // roughly top-left to bottom-right, varied enough that a grid of covers isn't uniform.
    val angleDeg = 120f + (Math.floorMod(hash / 7, 5) * 10f)
    val angleRad = Math.toRadians(angleDeg.toDouble())
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()

    // Compose needs pixel offsets, and the brush is built before layout knows the real size.
    // A large nominal span works because linearGradient extrapolates along the vector -- the
    // gradient direction is what matters here, not its absolute length.
    val span = 1000f
    return Brush.linearGradient(
        colors = listOf(from, to),
        start = Offset(0f, 0f),
        end = Offset(dx * span, dy * span),
    )
}

/**
 * All three layers. Apply to a sized, clipped surface:
 * `Modifier.clip(RoundedCornerShape(16.dp)).gradientArt(song.id)`
 */
fun Modifier.gradientArt(seed: String, grainAlpha: Float = 0.11f): Modifier = this.drawWithCache {
    val (from, to) = gradientArtHues(seed)
    val hash = stableHash(seed)

    val angleDeg = 120f + (Math.floorMod(hash / 7, 5) * 10f)
    val angleRad = Math.toRadians(angleDeg.toDouble())
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val span = size.maxDimension
    val base = Brush.linearGradient(
        colors = listOf(from, to),
        start = Offset(0f, 0f),
        end = Offset(dx * span, dy * span),
    )

    // Six candidate light positions around the edges and corners -- never (0.5, 0.5), which
    // would read as a symmetric generated blob rather than a lit surface.
    val lightSpots = listOf(
        Offset(0.22f, 0.20f), Offset(0.78f, 0.18f), Offset(0.18f, 0.72f),
        Offset(0.82f, 0.74f), Offset(0.50f, 0.16f), Offset(0.28f, 0.50f),
    )
    val spot = lightSpots[Math.floorMod(hash / 3, lightSpots.size)]
    val lightAlpha = 0.20f + (Math.floorMod(hash / 11, 5) * 0.02f) // 0.20 - 0.28
    val light = Brush.radialGradient(
        colors = listOf(Color.White.copy(alpha = lightAlpha), Color.Transparent),
        center = Offset(size.width * spot.x, size.height * spot.y),
        radius = size.minDimension * 0.55f,
    )

    val grain = Color.Black.copy(alpha = grainAlpha)
    val lineGap = 3f

    onDrawBehind {
        drawRect(brush = base)
        drawRect(brush = light)
        // Static horizontal scanlines. Drawn as thin rects rather than a shader so this
        // works identically on every supported API level.
        var y = 0f
        while (y < size.height) {
            drawRect(color = grain, topLeft = Offset(0f, y), size = Size(size.width, 1f))
            y += lineGap
        }
    }
}

/**
 * Radial duotone variant for circular surfaces (the island's cover chip, avatars) where a
 * linear gradient reads as flat. Same neighbor-pairing contract as [gradientArtBrush].
 */
fun gradientArtBrushRadial(seed: String): Brush {
    val (from, to) = gradientArtHues(seed)
    return Brush.radialGradient(colors = listOf(from, to))
}

/**
 * A stable string hash (unlike [String.hashCode], which is not guaranteed consistent across
 * JVM versions/platforms) so covers are reproducible across app updates.
 */
private fun stableHash(seed: String): Int {
    var hash = 0
    for (ch in seed) {
        hash = (hash * 31 + ch.code)
    }
    return abs(hash)
}
