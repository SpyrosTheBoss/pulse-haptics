package com.pulse.haptics.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val hapticStatus by viewModel.hapticStatus.collectAsState()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playback.currentSong?.title ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(0.35f),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Text(
                text = playback.currentSong?.artist ?: "",
                style = MaterialTheme.typography.bodyLarge,
            )

            HapticStatusLabel(hapticStatus)

            // Track the drag position locally and only commit a seek on release --
            // calling seekTo() on every drag delta was spamming the player with
            // real seeks (and rebuffering) for every pixel moved.
            var dragFraction by remember { mutableStateOf<Float?>(null) }
            val committedFraction = if (playback.durationMs > 0) {
                playback.positionMs.toFloat() / playback.durationMs
            } else {
                0f
            }
            Slider(
                value = dragFraction ?: committedFraction,
                onValueChange = { fraction -> dragFraction = fraction },
                onValueChangeFinished = {
                    val fraction = dragFraction
                    if (fraction != null) {
                        viewModel.seekTo((fraction * playback.durationMs).toLong())
                        dragFraction = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::skipPrevious) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = null, modifier = Modifier.fillMaxSize(0.6f))
                }
                IconButton(onClick = viewModel::togglePlayPause) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(0.8f),
                    )
                }
                IconButton(onClick = viewModel::skipNext) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.fillMaxSize(0.6f))
                }
            }

            com.pulse.haptics.ui.components.HapticIntensitySlider(
                value = intensity,
                onValueChange = viewModel::setIntensity,
                label = "Haptic intensity",
            )

            VibrationTimingSlider(
                valueMs = latencyOffsetMs,
                onValueChangeFinished = viewModel::setLatencyOffsetMs,
            )
        }
    }
}

/**
 * Actual actuator rise time varies by device, so the schedule-ahead compensation is tuned
 * by ear here rather than hardcoded: negative moves pulses earlier, positive moves them later.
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

@Composable
private fun HapticStatusLabel(status: HapticStatus) {
    val text = when (status) {
        HapticStatus.IDLE -> ""
        HapticStatus.ANALYZING -> "Tuning haptics to this track…"
        HapticStatus.READY -> "Haptics locked to the beat"
    }
    if (text.isNotEmpty()) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
    }
}
