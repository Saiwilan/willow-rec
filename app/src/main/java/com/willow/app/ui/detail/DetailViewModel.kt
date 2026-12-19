package com.willow.app.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.data.RecordingEntity
import com.willow.app.whisper.EngineState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(app: WillowApp) : AndroidViewModel(app) {

    private val repository = app.repository
    private val engine = app.whistleEngine
    private val playback = app.playback
    private val rambeller = app.rambeller
    private val settings = app.settings

    data class Busy(
        val transcribing: Boolean = false,
        val formatting: Boolean = false,
    )

    private val _busy = MutableStateFlow(Busy())
    val busy: StateFlow<Busy> = _busy

    private val _notice = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notice: SharedFlow<String> = _notice.asSharedFlow()

    val engineState: StateFlow<EngineState> = engine.state

    val recording = MutableStateFlow<RecordingEntity?>(null)

    private var loadedId: String? = null

    fun load(id: String) {
        if (loadedId == id) return
        loadedId = id
        viewModelScope.launch {
            repository.recording(id).collect { entity ->
                recording.value = entity
            }
        }
    }

    val playbackState get() = playback.state

    fun togglePlayback() {
        val entity = recording.value ?: return
        playback.toggle(entity.id, entity.filePath)
    }

    fun seekTo(positionMs: Long) {
        playback.seekTo(positionMs)
    }

    fun pauseIfPlaying() {
        if (playback.state.value.activeId != null) playback.pause()
    }

    fun rename(newTitle: String) {
        val entity = recording.value ?: return
        viewModelScope.launch {
            repository.update(entity.copy(title = newTitle.trim().ifBlank { entity.title }))
        }
    }

    fun delete() {
        val entity = recording.value ?: return
        viewModelScope.launch {
            playback.stopAndClear()
            repository.delete(entity)
            _notice.emit("deleted")
        }
    }

    fun retranscribe() {
        val entity = recording.value ?: return
        if (_busy.value.transcribing) return
        _busy.value = _busy.value.copy(transcribing = true)
        viewModelScope.launch {
            val outcome = engine.transcribeFile(java.io.File(entity.filePath))
            _busy.value = _busy.value.copy(transcribing = false)
            val fresh = repository.get(entity.id) ?: return@launch
            if (outcome.ok) {
                repository.update(
                    fresh.copy(
                        transcript = outcome.text,
                        transcriptLanguage = outcome.language,
                        transcriptionStatus = RecordingEntity.STATUS_OK,
                    ),
                )
            } else {
                repository.update(
                    fresh.copy(
                        transcript = outcome.text ?: fresh.transcript,
                        transcriptionStatus = if (outcome.text != null) RecordingEntity.STATUS_OK else RecordingEntity.STATUS_FAILED,
                    ),
                )
                _notice.emit(outcome.error ?: "Transcription failed")
            }
        }
    }

    fun runRambeller() {
        val entity = recording.value ?: return
        val raw = entity.transcript ?: return
        if (_busy.value.formatting) return
        _busy.value = _busy.value.copy(formatting = true)
        viewModelScope.launch {
            try {
                val config = settings.rambellerConfig.first()
                val formatted = rambeller.format(raw, config)
                val fresh = repository.get(entity.id)
                repository.update(
                    (fresh ?: entity).copy(
                        formattedTranscript = formatted,
                        formattedAt = System.currentTimeMillis(),
                    ),
                )
                _notice.emit("formatted")
            } catch (e: com.willow.app.ai.RambellerFormatException) {
                _notice.emit(e.message ?: "Rambeller failed")
            } catch (e: Exception) {
                _notice.emit("Rambeller failed: ${e.message}")
            } finally {
                _busy.value = _busy.value.copy(formatting = false)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                DetailViewModel(app)
            }
        }
    }
}
