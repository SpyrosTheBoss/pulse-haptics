package com.pulse.haptics.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width

/**
 * [onValueChange] still fires continuously while dragging -- the player screen relies on that
 * for a live haptic-strength preview as the finger moves. [onValueChangeFinished] is optional and
 * fires once per gesture with the settled value, so a caller that doesn't need live updates (e.g.
 * to avoid writing to disk on every dragged pixel) can defer its own expensive work until release,
 * matching the "commit on release, not every pixel" pattern used by the vibration-timing sliders
 * elsewhere in the app.
 */
@Composable
fun HapticIntensitySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
) {
    // Tracked locally rather than reading the `value` parameter when the gesture ends: if the
    // caller's onValueChange only updates its own state asynchronously (e.g. via a StateFlow that
    // round-trips through recomposition), `value` may not yet reflect the last drag update by the
    // time onValueChangeFinished fires. The local copy is always in sync with what was just set.
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val displayedValue = (dragValue ?: value).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Vibration, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = displayedValue,
                onValueChange = {
                    dragValue = it
                    onValueChange(it)
                },
                onValueChangeFinished = {
                    val finalValue = dragValue
                    if (finalValue != null) {
                        onValueChangeFinished?.invoke(finalValue)
                        dragValue = null
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
            )
        }
    }
}
