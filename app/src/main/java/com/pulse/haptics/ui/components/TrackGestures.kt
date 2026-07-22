package com.pulse.haptics.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Makes a composable behave as a horizontal track control -- a seek bar, an intensity or
 * cadence fader -- that supports both tap-to-set and drag, while still letting a vertical
 * drag fall through to an enclosing scroll or swipe-to-dismiss.
 *
 * That last property is the whole point, and why this isn't a bare `awaitEachGesture` that
 * consumes the first pointer move: consuming unconditionally claims *vertical* drags too,
 * so a scroll that happens to begin on the control freezes the surrounding list.
 * [awaitHorizontalTouchSlopOrCancellation] instead claims the gesture only once *horizontal*
 * intent is shown; a pure tap (pointer up before slop, unconsumed) is handled as a set, and
 * a vertical drag (consumed by the ancestor scroll before horizontal slop) is left untouched.
 *
 * [onValue] receives the touched x and the track width in px, on the initial tap and on each
 * drag sample; the caller maps that to its own value range. [onPressed] toggles any
 * pressed-state visual. [onCommit] fires once when the interaction ends (tap release or drag
 * end).
 *
 * The callbacks are captured through [rememberUpdatedState] and the gesture runs in
 * `pointerInput(Unit)`, so the loop is never torn down and restarted by unrelated state
 * changes (e.g. a track's duration resolving mid-drag) -- which would otherwise cancel an
 * in-flight drag before its commit and drop the interaction.
 */
fun Modifier.horizontalTrackInput(
    onValue: (x: Float, widthPx: Float) -> Unit,
    onPressed: (Boolean) -> Unit = {},
    onCommit: () -> Unit = {},
): Modifier = composed {
    val currentOnValue by rememberUpdatedState(onValue)
    val currentOnPressed by rememberUpdatedState(onPressed)
    val currentOnCommit by rememberUpdatedState(onCommit)

    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val widthPx = size.width.toFloat().coerceAtLeast(1f)

            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                change.consume()
            }
            if (drag != null) {
                currentOnPressed(true)
                currentOnValue(drag.position.x, widthPx)
                horizontalDrag(drag.id) { change ->
                    change.consume()
                    currentOnValue(change.position.x, widthPx)
                }
                currentOnPressed(false)
                currentOnCommit()
            } else {
                // Horizontal slop was never crossed. If the pointer simply lifted (a tap) and
                // wasn't stolen by an ancestor scroll, treat it as a tap-to-set; otherwise
                // (still pressed, or consumed by a vertical scroll) leave it alone.
                val end = currentEvent.changes.firstOrNull { it.id == down.id }
                if (end != null && !end.pressed && !end.isConsumed) {
                    currentOnValue(end.position.x, widthPx)
                    currentOnCommit()
                }
            }
        }
    }
}
