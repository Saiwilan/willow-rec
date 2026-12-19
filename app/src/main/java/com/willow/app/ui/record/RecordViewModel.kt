package com.willow.app.ui.record

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.ai.RambellerFormatException
import com.willow.app.audio.AudioChunk
import com.willow.app.data.RecordingEntity
import com.willow.app.whisper.EngineState
import com.willow.app.whisper.WhistleEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

class RecordViewModel(app: WillowApp) : AndroidViewModel(app) {

    private val engine = app.whistleEngine
    private val recorder = app.recorder
    private val repository = app.repository
    private val rambeller = app.rambeller
    private val settings = app.settings

    enum class Phase { IDLE, RECORDING, PAUSED }

    data class UiState(
        val phase: Phase = Phase.IDLE,
        val elapsedMs: Long = 0,
        val lines: List<String> = emptyList(),
        val pending: String = "",
        val amplitude: Float = 0f,
        val engineState: EngineState = EngineState.NotLoaded,
        val transcriptionLive: Boolean = false,
        val transcriptionError: String? = null,
        val saving: Boolean = false,
        val rambling: Boolean = false,
    )

    sealed interface Event {
        data class Saved(val recordingId: String) : Event
        data object Cancelled : Event
        data class RambellerNotice(val message: String) : Event
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val _rambledText = MutableStateFlow<String?>(null)
    val rambedText: StateFlow<String?> = _rambledText

    val rambellerConfigured: StateFlow<Boolean> = settings.rambellerConfig
        .map { it.isConfigured }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var outFile: File? = null
    private var session: WhistleEngine.StreamSession? = null
    private var chunkConsumer: Job? = null
    private var ticker: Job? = null

    private val lineBuffer = StringBuilder()
    private val lines = mutableListOf<String>()
    private var detectedLanguage: String? = null

    fun requestEngineReady() {
        viewModelScope.launch { engine.ensureLoaded() }
    }

    fun startRecording() {
        if (_state.value.phase != Phase.IDLE) return
        val file = getApplication<WillowApp>().repository.newRecordingFile()
        outFile = file
        lines.clear()
        lineBuffer.setLength(0)
        detectedLanguage = null
        _rambledText.value = null
        _state.value = UiState(phase = Phase.RECORDING, engineState = engine.state.value)

        try {
            recorder.start(file) { chunk -> onAudioChunk(chunk) }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                phase = Phase.IDLE,
                transcriptionError = e.message ?: "Could not start recording",
            )
            return
        }

        ticker = viewModelScope.launch {
            while (isActive) {
                if (_state.value.phase == Phase.RECORDING) {
                    _state.value = _state.value.copy(elapsedMs = recorder.elapsedRecordedMs())
                }
                delay(200)
            }
        }
        prepareStream()
    }

    private fun prepareStream() {
        chunkConsumer = viewModelScope.launch {
            val engineReady = engine.ensureLoaded()
            if (!engineReady) {
                _state.value = _state.value.copy(
                    engineState = engine.state.value,
                    transcriptionLive = false,
                    transcriptionError = when (val s = engine.state.value) {
                        is EngineState.Unsupported -> s.reason
                        is EngineState.Error -> s.message
                        else -> "Transcription unavailable"
                    },
                )
                return@launch
            }
            try {
                session = engine.startStreamSession()
                _state.value = _state.value.copy(
                    engineState = engine.state.value,
                    transcriptionLive = true,
                    transcriptionError = null,
                )
            } catch (e: Exception) {
                session = null
                _state.value = _state.value.copy(
                    transcriptionLive = false,
                    transcriptionError = e.message ?: "Transcription failed to start",
                )
            }
        }
    }

    private fun onAudioChunk(chunk: AudioChunk) {
        viewModelScope.launch {
            val smoothed = _state.value.amplitude * 0.65f + smoothedRms(chunk) * 0.35f
            _state.value = _state.value.copy(amplitude = smoothed)

            val activeSession = session ?: return@launch
            if (!_state.value.transcriptionLive) return@launch
            try {
                val result = activeSession.feed(chunk.pcm)
                if (detectedLanguage == null) detectedLanguage = result.language
                result.text?.takeIf { it.isNotBlank() }?.let { absorbCommitted(it) }
                _state.value = _state.value.copy(
                    lines = lines.toList(),
                    pending = result.pending.orEmpty().ifBlank { lineBuffer.currentTail() },
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    transcriptionLive = false,
                    transcriptionError = e.message ?: "Live transcription stopped",
                )
            }
        }
    }

    private fun StringBuilder.currentTail(): String = toString().takeLast(120)

    /** Buckets committed text into lyric-sized lines at sentence boundaries. */
    private fun absorbCommitted(delta: String) {
        lineBuffer.append(delta)
        while (true) {
            val current = lineBuffer.toString()
            val sentenceEnd = findSentenceEnd(current)
            val tooLong = current.length >= 48
            val cutAt = when {
                sentenceEnd != null && sentenceEnd <= 60 -> sentenceEnd
                tooLong -> current.length
                else -> null
            } ?: return
            val cut = if (cutAt < current.length && sentenceEnd != null) cutAt + 1 else cutAt
            val line = current.substring(0, cut).trim()
            if (line.isNotEmpty()) lines.add(line)
            lineBuffer.setLength(0)
            lineBuffer.append(current.substring(cut).trimStart())
        }
    }

    private fun findSentenceEnd(text: String): Int? {
        for ((index, ch) in text.withIndex()) {
            if (ch in ".!?。！？" && index < 60) return index
        }
        return null
    }

    fun pauseRecording() {
        if (_state.value.phase != Phase.RECORDING) return
        recorder.pause()
        _state.value = _state.value.copy(phase = Phase.PAUSED)
    }

    fun resumeRecording() {
        if (_state.value.phase != Phase.PAUSED) return
        recorder.resume()
        _state.value = _state.value.copy(phase = Phase.RECORDING)
    }

    fun togglePause() {
        when (_state.value.phase) {
            Phase.RECORDING -> pauseRecording()
            Phase.PAUSED -> resumeRecording()
            Phase.IDLE -> {}
        }
    }

    /** Runs Rambeller on the transcript captured so far. Explicit request only. */
    fun runRamblerOnLive() {
        if (_state.value.rambling) return
        val raw = (lines.joinToString(" ") + " " + lineBuffer.toString()).trim()
        viewModelScope.launch {
            val config = settings.rambellerConfig.first()
            if (!config.isConfigured) {
                _events.emit(Event.RambellerNotice("Set up Rambeller Format in Settings first."))
                return@launch
            }
            if (raw.isEmpty()) {
                _events.emit(Event.RambellerNotice("Nothing said yet — speak first, then tap Rambler."))
                return@launch
            }
            _state.value = _state.value.copy(rambling = true)
            try {
                _rambledText.value = rambeller.format(raw, config)
            } catch (e: RambellerFormatException) {
                _events.emit(Event.RambellerNotice(e.message ?: "Rambeller failed"))
            } catch (e: Exception) {
                _events.emit(Event.RambellerNotice("Rambeller failed: ${e.message}"))
            } finally {
                _state.value = _state.value.copy(rambling = false)
            }
        }
    }

    fun stopAndSave() {
        if (_state.value.phase == Phase.IDLE || _state.value.saving) return
        _state.value = _state.value.copy(saving = true)
        ticker?.cancel()
        val durationMs = recorder.stop()
        val file = outFile
        outFile = null
        viewModelScope.launch {
            val tail = try {
                val finished = session?.finish()
                session = null
                finished
            } catch (_: Exception) {
                session = null
                null
            }
            tail?.text?.takeIf { it.isNotBlank() }?.let { absorbCommitted(it) }
            val pendingText = tail?.pending.orEmpty()
            if (pendingText.isNotBlank()) lineBuffer.append(pendingText)

            val finalTranscript = buildString {
                lines.forEach { append(it).append(' ') }
                append(lineBuffer.toString())
            }.trim().takeIf { it.isNotEmpty() }

            _state.value = _state.value.copy(saving = false, phase = Phase.IDLE)

            if (file == null || !file.exists()) {
                _events.emit(Event.Cancelled)
                return@launch
            }

            val formatted = _rambledText.value?.trim()?.takeIf { it.isNotEmpty() }
            val entity = RecordingEntity(
                id = java.util.UUID.randomUUID().toString(),
                title = autoTitle(),
                filePath = file.absolutePath,
                durationMs = durationMs,
                createdAt = System.currentTimeMillis(),
                transcript = finalTranscript,
                transcriptLanguage = detectedLanguage,
                transcriptionStatus = when {
                    finalTranscript != null -> RecordingEntity.STATUS_OK
                    _state.value.transcriptionError != null -> RecordingEntity.STATUS_FAILED
                    else -> RecordingEntity.STATUS_NONE
                },
                formattedTranscript = formatted,
                formattedAt = formatted?.let { System.currentTimeMillis() },
            )
            repository.save(entity)
            _events.emit(Event.Saved(entity.id))
        }
    }

    /**
     * Stops recording synchronously when the app is closed or backgrounded.
     * Saves substantial captures (>500ms) in the app scope and discards empty ones.
     */
    fun stopOnAppClose() {
        if (_state.value.phase == Phase.IDLE || _state.value.saving) return
        ticker?.cancel()
        val durationMs = recorder.stop()
        val file = outFile
        outFile = null
        val activeSession = session
        session = null
        val hadError = _state.value.transcriptionError != null
        val lang = detectedLanguage
        val formatted = _rambledText.value?.trim()?.takeIf { it.isNotEmpty() }
        val linesSnapshot = lines.toList()
        val tailSnapshot = lineBuffer.toString()

        _state.value = UiState(engineState = engine.state.value)

        getApplication<WillowApp>().appScope.launch {
            val tail = try {
                activeSession?.finish()
            } catch (_: Exception) {
                null
            }
            if (file == null || !file.exists() || durationMs < 500L) {
                file?.delete()
                return@launch
            }
            val finalTranscript = buildString {
                linesSnapshot.forEach { append(it).append(' ') }
                append(tailSnapshot)
                tail?.text?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
                tail?.pending?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
            }.trim().takeIf { it.isNotEmpty() }

            repository.save(
                RecordingEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    title = autoTitle(),
                    filePath = file.absolutePath,
                    durationMs = durationMs,
                    createdAt = System.currentTimeMillis(),
                    transcript = finalTranscript,
                    transcriptLanguage = lang,
                    transcriptionStatus = when {
                        finalTranscript != null -> RecordingEntity.STATUS_OK
                        hadError -> RecordingEntity.STATUS_FAILED
                        else -> RecordingEntity.STATUS_NONE
                    },
                    formattedTranscript = formatted,
                    formattedAt = formatted?.let { System.currentTimeMillis() },
                ),
            )
        }
    }

    fun discard() {
        if (_state.value.phase == Phase.IDLE && outFile == null) {
            _events.tryEmit(Event.Cancelled)
            return
        }
        viewModelScope.launch {
            ticker?.cancel()
            try {
                session?.finish()
            } catch (_: Exception) {
            }
            session = null
            recorder.discard()
            outFile = null
            _rambledText.value = null
            _state.value = UiState(engineState = engine.state.value)
            _events.emit(Event.Cancelled)
        }
    }

    override fun onCleared() {
        stopOnAppClose()
        super.onCleared()
    }

    private fun smoothedRms(chunk: AudioChunk): Float =
        sqrt(chunk.rms * 3f).coerceIn(0f, 1f)

    private fun autoTitle(): String =
        SimpleDateFormat("EEEE 'at' h:mm a", Locale.ENGLISH).format(Date())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                RecordViewModel(app)
            }
        }
    }
}
