package com.pulse.haptics.ui.workout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.Song
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How far off the target cadence a song may be (after half/double-time folding) and still match. */
private const val CADENCE_TOLERANCE = 0.05f

/**
 * A song whose analyzed tempo lines up with the target cadence. [factor] is the
 * steps-per-beat fold that made it fit: 1 = step every beat, 2 = double-time (song is
 * half the cadence, step twice per beat), 0.5 = half-time (song is twice the cadence,
 * step every other beat). [effectiveSpm] = songBpm * factor.
 */
data class WorkoutMatch(
    val song: Song,
    val songBpm: Float,
    val factor: Float,
    val effectiveSpm: Float,
)

/** Everything the Workout screen renders below the cadence control, derived in one pass. */
data class WorkoutUiState(
    val matches: List<WorkoutMatch> = emptyList(),
    /** Songs that can't be matched yet because their analysis hasn't landed. */
    val pendingCount: Int = 0,
)

/**
 * Backs the Workout screen: pick a target cadence (steps per minute) and get the songs
 * whose analyzed BPM -- straight, half-time, or double-time -- lands on it. Runs entirely
 * off the tempo column of the haptic cache; songs still awaiting analysis simply aren't
 * candidates yet and flow in live as the background pre-warm finishes them.
 */
class WorkoutViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    private val _cadence = MutableStateFlow(170)
    val cadence: StateFlow<Int> = _cadence.asStateFlow()

    // One combine over librarySongs + the songBpms() Room flow: the matches and the
    // still-pending count are both derived in the same pass, so there's a single DB observer
    // rather than two independent subscriptions recomputing over the whole library twice.
    val uiState: StateFlow<WorkoutUiState> = combine(
        locator.librarySongs,
        locator.hapticTimelineRepository.songBpms(),
        _cadence,
    ) { songs, bpms, cadence ->
        WorkoutUiState(
            matches = buildMatches(songs, bpms, cadence),
            pendingCount = songs.count { it.id !in bpms },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState())

    init {
        viewModelScope.launch {
            locator.preferences.workoutCadence.collectLatest { _cadence.value = it }
        }
    }

    /** Live UI feedback while the cadence control is being dragged; nothing persisted yet. */
    fun previewCadence(value: Int) {
        _cadence.value = value.coerceIn(CadenceMin, CadenceMax)
    }

    /** Commit-on-release write, mirroring the intensity fader's preview/commit split. */
    fun setCadence(value: Int) {
        val clamped = value.coerceIn(CadenceMin, CadenceMax)
        _cadence.value = clamped
        viewModelScope.launch { locator.preferences.setWorkoutCadence(clamped) }
    }

    private fun buildMatches(
        songs: List<Song>,
        bpms: Map<String, Float>,
        cadence: Int,
    ): List<WorkoutMatch> = songs
        .mapNotNull { song ->
            val bpm = bpms[song.id] ?: return@mapNotNull null
            if (bpm <= 0f) return@mapNotNull null
            // Fold the tempo toward the cadence: whichever of straight/double/half-time
            // lands closest is how a runner would naturally step to this song.
            val (factor, spm) = listOf(1f, 2f, 0.5f)
                .map { factor -> factor to bpm * factor }
                .minBy { abs(it.second - cadence) }
            if (abs(spm - cadence) / cadence > CADENCE_TOLERANCE) return@mapNotNull null
            WorkoutMatch(song = song, songBpm = bpm, factor = factor, effectiveSpm = spm)
        }
        .sortedBy { abs(it.effectiveSpm - cadence) }

    companion object {
        const val CadenceMin = 100
        const val CadenceMax = 220
    }
}
