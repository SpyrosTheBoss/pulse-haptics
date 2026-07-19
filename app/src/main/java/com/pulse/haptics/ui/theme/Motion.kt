package com.pulse.haptics.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Pulse motion system.
 *
 * Convention for other units:
 *  - Durations: `DurationQuickMs` (150ms) for micro-interactions (icon toggles, ripples),
 *    `DurationStandardMs` (300ms) for most enter/exit and content transitions,
 *    `DurationSlowMs` (500ms) for large surface transitions (screen-to-screen, sheets).
 *  - Prefer the expressive spring specs (`ExpressiveSpring`, `BouncySpring`) for anything
 *    tied to a beat/haptic pulse or a "hero" element (now-playing art, FAB morph) — they
 *    give Pulse its springy, musical feel instead of generic Material easing.
 *  - Use `StandardTween`/`QuickTween` for plain fades/size changes that shouldn't bounce.
 */

const val DurationQuickMs = 150
const val DurationStandardMs = 300
const val DurationSlowMs = 500

/** Generic, non-bouncy tween for quick micro-interactions (150ms). */
val QuickTween: AnimationSpec<Float> = tween(
    durationMillis = DurationQuickMs,
    easing = FastOutSlowInEasing,
)

/** Generic, non-bouncy tween for standard content transitions (300ms). */
val StandardTween: AnimationSpec<Float> = tween(
    durationMillis = DurationStandardMs,
    easing = FastOutSlowInEasing,
)

/** Slower tween for large surface transitions (500ms). */
val SlowTween: AnimationSpec<Float> = tween(
    durationMillis = DurationSlowMs,
    easing = FastOutSlowInEasing,
)

/**
 * The signature "expressive" spring — snappy with a touch of overshoot. Use for hero
 * transitions: now-playing art scale/reveal, beat-synced pulses, FAB morphs.
 */
val ExpressiveSpring: AnimationSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMedium,
)

/** A livelier, more playful spring for small celebratory accents (e.g. downbeat pop). */
val BouncySpring: AnimationSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

/** Critically damped spring for drag/gesture follow where overshoot is undesirable. */
val SnappySpring: AnimationSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessHigh,
)
