package com.pulse.haptics.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulse.haptics.haptics.HapticTier
import com.pulse.haptics.ui.components.HapticIntensitySlider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val intensity by viewModel.intensity.collectAsState()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsState()
    val profile = viewModel.deviceHapticProfile

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(title = "Haptics") {
                HapticIntensitySlider(
                    value = intensity,
                    onValueChange = viewModel::previewIntensity,
                    onValueChangeFinished = viewModel::setIntensity,
                    label = "Haptic intensity",
                )
                VibrationTimingSlider(
                    valueMs = latencyOffsetMs,
                    onValueChangeFinished = viewModel::setLatencyOffsetMs,
                )
            }

            SettingsSection(title = "Device info") {
                Text(
                    text = "Haptic tier: " +
                        if (profile.hasVibrator) profile.tier.describe() else "No vibrator hardware",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Vibrator present: ${if (profile.hasVibrator) "Yes" else "No"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Amplitude control: ${if (profile.hasAmplitudeControl) "Yes" else "No"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SettingsSection(title = "About") {
                Text(text = "Pulse", style = MaterialTheme.typography.bodyMedium)
                Text(text = "Version 1.0", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun HapticTier.describe(): String = when (this) {
    HapticTier.RICH_COMPOSITION -> "Rich composition (best)"
    HapticTier.AMPLITUDE_WAVEFORM -> "Amplitude waveform"
    HapticTier.BASIC -> "Basic"
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
    }
}

/**
 * Local copy of the player screen's vibration-timing slider, styled for this screen. Kept as a
 * separate composable here (rather than importing from PlayerScreen.kt) since this unit doesn't
 * own that file.
 */
@Composable
private fun VibrationTimingSlider(valueMs: Int, onValueChangeFinished: (Int) -> Unit) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val displayedMs = dragValue?.toInt() ?: valueMs

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Vibration timing: ${if (displayedMs > 0) "+" else ""}${displayedMs}ms",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = dragValue ?: valueMs.toFloat(),
            valueRange = -200f..100f,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                val ms = dragValue
                if (ms != null) {
                    onValueChangeFinished(ms.toInt())
                    dragValue = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
