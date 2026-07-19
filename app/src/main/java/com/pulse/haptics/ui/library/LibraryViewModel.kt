package com.pulse.haptics.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.audio.HapticAnalysisWorker
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val isScanning: Boolean = false,
    val hasFolder: Boolean = false,
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            locator.preferences.folderUri.collectLatest { uriString ->
                if (uriString != null) rescan(Uri.parse(uriString))
            }
        }
    }

    fun onFolderPicked(uri: Uri) {
        viewModelScope.launch {
            locator.musicLibraryRepository.takePersistablePermission(uri)
            locator.preferences.setFolderUri(uri.toString())
            rescan(uri)
        }
    }

    private suspend fun rescan(uri: Uri) {
        _ui.value = _ui.value.copy(isScanning = true, hasFolder = true)
        val songs = locator.musicLibraryRepository.scan(uri)
        _ui.value = _ui.value.copy(songs = songs, isScanning = false)
        enqueuePreAnalysis(songs)
    }

    /** Warms the haptic cache for the whole library in the background so playback rarely hits the fallback path. */
    private fun enqueuePreAnalysis(songs: List<Song>) {
        val workManager = WorkManager.getInstance(getApplication())
        songs.forEach { song ->
            val request = OneTimeWorkRequestBuilder<HapticAnalysisWorker>()
                .setInputData(HapticAnalysisWorker.inputData(song))
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .addTag(TAG_PREWARM)
                .build()
            workManager.enqueueUniqueWork("analyze_${song.id}", ExistingWorkPolicy.KEEP, request)
        }
    }

    companion object {
        /** Tag used to cancel bulk library pre-warming the instant something is actively playing. */
        const val TAG_PREWARM = "haptic_prewarm"
    }
}
