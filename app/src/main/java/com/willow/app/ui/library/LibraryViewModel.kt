package com.willow.app.ui.library

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.data.RecordingEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryViewMode(val key: String) {
    CARD("card"),
    LIST("list"),
}

class LibraryViewModel(app: WillowApp) : AndroidViewModel(app) {

    private val repository = app.repository
    private val settings = app.settings
    val playback = app.playback

    val library: StateFlow<List<RecordingEntity>> = repository.recordings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val viewMode: StateFlow<LibraryViewMode> = settings.libraryViewMode
        .map { key -> if (key == LibraryViewMode.LIST.key) LibraryViewMode.LIST else LibraryViewMode.CARD }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryViewMode.CARD)

    val playbackState get() = playback.state

    fun setViewMode(mode: LibraryViewMode) {
        viewModelScope.launch {
            settings.setLibraryViewMode(mode.key)
        }
    }

    fun togglePlayback(recording: RecordingEntity) {
        playback.toggle(recording.id, recording.filePath)
    }

    fun pausePlayback() {
        playback.pause()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                LibraryViewModel(app)
            }
        }
    }
}
