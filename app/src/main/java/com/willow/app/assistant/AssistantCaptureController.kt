package com.willow.app.assistant

import android.graphics.Bitmap
import android.media.MediaRecorder
import com.willow.app.WillowApp
import com.willow.app.audio.AudioChunk
import com.willow.app.capture.ScreenshotTaker
import com.willow.app.data.RecordingEntity
import com.willow.app.whisper.WhistleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.sqrt

/**
 * Shared recording, live transcription, screenshot persistence, and Rambler
 * controller used by both [WillowAssistantSession] and [com.willow.app.capture.CaptureActivity].
 */
class AssistantCaptureController(
    private val app: WillowApp,
    private val scope: CoroutineScope,
) {
    enum class Phase { Idle, Recording, Saving, Done, Error }

    data class UiState(
        val phase: Phase = Phase.Idle,
        val elapsedMs: Long = 0,
        val lines: List<String> = emptyList(),
        val pending: String = "",
        val amplitude: Float = 0f,
        val screenshotBitmap: Bitmap? = null,
        val screenshotPath: String? = null,
        val liveTranscriptionEnabled: Boolean = true,
        val liveTranscribing: Boolean = false,
        val paused: Boolean = false,
        val rambledText: String? = null,
        val rambling: Boolean = false,
        val showRambled: Boolean = false,
        val error: String? = null,
    )

    sealed interface Event {
        data class Saved(val recordingId: String) : Event
        data object Cancelled : Event
    }

    private val engine = app.whistleEngine
    private val recorder = app.recorder
    private val repository = app.repository
    private val rambeller = app.rambeller
    private val appSettings = app.settings

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    val ramblerConfigured: StateFlow<Boolean> = appSettings.rambellerConfig
        .map { it.isConfigured }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var outFile: File? = null
    private var session: WhistleEngine.StreamSession? = null
    private var ticker: Job? = null
    private var screenshotFile: File? = null

    private val lineBuffer = StringBuilder()
    private val lines = mutableListOf<String>()

    fun setScreenshot(bitmap: Bitmap?) {
        if (bitmap == null) return
        _state.value = _state.value.copy(screenshotBitmap = bitmap)
        scope.launch {
            val file = captureFile()
            val saved = withContext(Dispatchers.IO) { ScreenshotTaker.savePng(bitmap, file) }
            if (saved) {
                screenshotFile = file
                _state.value = _state.value.copy(screenshotPath = file.absolutePath)
            }
        }
    }

    fun startRecording(audioSource: Int = MediaRecorder.AudioSource.VOICE_RECOGNITION) {
        if (_state.value.phase == Phase.Recording || _state.value.phase == Phase.Saving) return
        if (recorder.isRunning) {
            _state.value = _state.value.copy(
                phase = Phase.Error,
                error = "A recording is already running — stop it first.",
            )
            return
        }

        val file = repository.newRecordingFile()
        outFile = file
        lines.clear()
        lineBuffer.setLength(0)

        try {
            try {
                recorder.start(file, audioSource) { chunk -> onAudioChunk(chunk) }
            } catch (primary: Exception) {
                if (audioSource != MediaRecorder.AudioSource.MIC) {
                    recorder.start(file, MediaRecorder.AudioSource.MIC) { chunk -> onAudioChunk(chunk) }
                } else {
                    throw primary
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                phase = Phase.Error,
                error = e.message ?: "Could not start recording",
            )
            return
        }

        _state.value = _state.value.copy(
            phase = Phase.Recording,
            elapsedMs = 0L,
            lines = emptyList(),
            pending = "",
            paused = false,
            liveTranscriptionEnabled = true,
            rambledText = null,
            showRambled = false,
            error = null,
        )

        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                if (_state.value.phase == Phase.Recording) {
                    _state.value = _state.value.copy(elapsedMs = recorder.elapsedRecordedMs())
                }
                delay(200)
            }
        }

        scope.launch {
            try {
                if (_state.value.liveTranscriptionEnabled && engine.ensureLoaded()) {
                    session = engine.startStreamSession()
                    _state.value = _state.value.copy(liveTranscribing = true)
                }
            } catch (_: Exception) {
                // Audio continues recording safely even if live stream fails.
            }
        }
    }

    /** Stops or resumes live on-device transcription while audio recording keeps running. */
    fun toggleLiveTranscription() {
        if (_state.value.phase != Phase.Recording) return
        if (_state.value.liveTranscriptionEnabled) {
            _state.value = _state.value.copy(
                liveTranscriptionEnabled = false,
                liveTranscribing = false,
            )
            scope.launch {
                val tail = try {
                    session?.finish()
                } catch (_: Exception) {
                    null
                }
                session = null
                tail?.text?.takeIf { it.isNotBlank() }?.let { absorb(it) }
                val pendingText = tail?.pending.orEmpty()
                if (pendingText.isNotBlank()) lineBuffer.append(pendingText)
                _state.value = _state.value.copy(
                    lines = lines.toList(),
                    pending = "",
                )
            }
        } else {
            _state.value = _state.value.copy(liveTranscriptionEnabled = true)
            scope.launch {
                try {
                    if (engine.ensureLoaded()) {
                        session = engine.startStreamSession()
                        _state.value = _state.value.copy(liveTranscribing = true)
                    }
                } catch (_: Exception) {
                    _state.value = _state.value.copy(liveTranscribing = false)
                }
            }
        }
    }

    /** Stops and detaches screen capture from this recording session. */
    fun stopScreenCapture() {
        val fileToDelete = screenshotFile
        screenshotFile = null
        _state.value = _state.value.copy(
            screenshotBitmap = null,
            screenshotPath = null,
        )
        if (fileToDelete != null) {
            scope.launch(Dispatchers.IO) {
                fileToDelete.delete()
            }
        }
    }

    fun togglePause() {
        if (_state.value.phase != Phase.Recording) return
        if (recorder.isPaused) {
            recorder.resume()
            _state.value = _state.value.copy(paused = false)
        } else {
            recorder.pause()
            _state.value = _state.value.copy(paused = true)
        }
    }

    fun toggleRambler() {
        val current = _state.value
        if (current.rambling) return
        if (current.rambledText != null) {
            _state.value = current.copy(showRambled = !current.showRambled)
            return
        }
        if (!ramblerConfigured.value) return
        scope.launch {
            _state.value = _state.value.copy(rambling = true)
            try {
                val raw = (lines.joinToString(" ") + " " + lineBuffer.toString()).trim()
                if (raw.isEmpty()) {
                    _state.value = _state.value.copy(rambling = false)
                    return@launch
                }
                val formatted = rambeller.format(raw, appSettings.rambellerConfig.first())
                _state.value = _state.value.copy(
                    rambling = false,
                    rambledText = formatted,
                    showRambled = formatted.isNotBlank(),
                )
            } catch (_: Exception) {
                _state.value = _state.value.copy(rambling = false)
            }
        }
    }

    fun stopAndSave() {
        if (_state.value.phase != Phase.Recording) return
        _state.value = _state.value.copy(phase = Phase.Saving)
        ticker?.cancel()
        val durationMs = recorder.stop()
        val file = outFile
        outFile = null
        scope.launch {
            val tail = try {
                session?.finish()
            } catch (_: Exception) {
                null
            }
            session = null
            tail?.text?.takeIf { it.isNotBlank() }?.let { absorb(it) }
            val pending = tail?.pending.orEmpty()
            if (pending.isNotBlank()) lineBuffer.append(pending)

            val transcript = buildString {
                lines.forEach { append(it).append(' ') }
                append(lineBuffer.toString())
            }.trim().takeIf { it.isNotEmpty() }

            val formatted = _state.value.rambledText?.trim()?.takeIf { it.isNotEmpty() }
            val entity = RecordingEntity(
                id = UUID.randomUUID().toString(),
                title = captureTitle(),
                filePath = file?.absolutePath.orEmpty(),
                durationMs = durationMs,
                createdAt = System.currentTimeMillis(),
                transcript = transcript,
                transcriptLanguage = null,
                transcriptionStatus = when {
                    transcript != null -> RecordingEntity.STATUS_OK
                    else -> RecordingEntity.STATUS_NONE
                },
                formattedTranscript = formatted,
                formattedAt = formatted?.let { System.currentTimeMillis() },
                screenshotPath = screenshotFile?.absolutePath,
            )
            repository.save(entity)
            _state.value = _state.value.copy(phase = Phase.Done)
            _events.emit(Event.Saved(entity.id))
        }
    }

    /** Synchronously stops audio capture when the overlay is dismissed/hidden/destroyed. */
    fun stopOnClose() {
        ticker?.cancel()
        if (_state.value.phase != Phase.Recording) return
        val file = outFile
        outFile = null
        val shotFile = screenshotFile
        screenshotFile = null
        val activeSession = session
        session = null
        val durationMs = if (recorder.isRunning) recorder.stop() else 0L
        val linesSnapshot = lines.toList()
        val tailSnapshot = lineBuffer.toString()
        val formattedSnapshot = _state.value.rambledText?.trim()?.takeIf { it.isNotEmpty() }

        _state.value = _state.value.copy(phase = Phase.Done, liveTranscribing = false)

        app.appScope.launch {
            val tail = try {
                activeSession?.finish()
            } catch (_: Exception) {
                null
            }
            if (file == null || !file.exists() || durationMs < 500L) {
                file?.delete()
                shotFile?.delete()
                return@launch
            }
            val transcriptSnapshot = buildString {
                linesSnapshot.forEach { append(it).append(' ') }
                append(tailSnapshot)
                tail?.text?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
                tail?.pending?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
            }.trim().takeIf { it.isNotEmpty() }

            repository.save(
                RecordingEntity(
                    id = UUID.randomUUID().toString(),
                    title = captureTitle(),
                    filePath = file.absolutePath,
                    durationMs = durationMs,
                    createdAt = System.currentTimeMillis(),
                    transcript = transcriptSnapshot,
                    transcriptionStatus = if (transcriptSnapshot != null) RecordingEntity.STATUS_OK else RecordingEntity.STATUS_NONE,
                    formattedTranscript = formattedSnapshot,
                    formattedAt = formattedSnapshot?.let { System.currentTimeMillis() },
                    screenshotPath = shotFile?.absolutePath,
                ),
            )
        }
    }

    fun discard() {
        ticker?.cancel()
        _state.value = _state.value.copy(phase = Phase.Done)
        if (recorder.isRunning) recorder.discard()
        outFile = null
        val shotFile = screenshotFile
        screenshotFile = null
        val activeSession = session
        session = null
        scope.launch {
            try {
                activeSession?.finish()
            } catch (_: Exception) {
            }
            shotFile?.delete()
            _events.emit(Event.Cancelled)
        }
    }

    fun saveIfInterrupted() {
        stopOnClose()
    }

    private fun onAudioChunk(chunk: AudioChunk) {
        scope.launch {
            val smoothed = _state.value.amplitude * 0.65f + (sqrt(chunk.rms * 3f)).coerceIn(0f, 1f) * 0.35f
            _state.value = _state.value.copy(amplitude = smoothed)
            val active = session ?: return@launch
            if (!_state.value.liveTranscriptionEnabled || !_state.value.liveTranscribing) return@launch
            try {
                val result = active.feed(chunk.pcm)
                result.text?.takeIf { it.isNotBlank() }?.let { absorb(it) }
                _state.value = _state.value.copy(
                    lines = lines.toList(),
                    pending = result.pending.orEmpty().ifBlank { lineBuffer.toString().takeLast(120) },
                )
            } catch (_: Exception) {
                _state.value = _state.value.copy(liveTranscribing = false)
            }
        }
    }

    private fun absorb(delta: String) {
        lineBuffer.append(delta)
        while (true) {
            val current = lineBuffer.toString()
            val end = current.indexOfAny(charArrayOf('.', '!', '?', '。', '！', '？')).takeIf { it in 0..60 }
            val cut = when {
                end != null -> end + 1
                current.length >= 48 -> current.length
                else -> return
            }
            val line = current.substring(0, cut).trim()
            if (line.isNotEmpty()) lines.add(line)
            lineBuffer.setLength(0)
            lineBuffer.append(current.substring(cut).trimStart())
        }
    }

    private fun captureFile(): File {
        val dir = File(app.filesDir, "captures").apply { mkdirs() }
        return File(dir, "${UUID.randomUUID()}.png")
    }

    private fun captureTitle(): String =
        SimpleDateFormat("EEEE 'at' h:mm a", Locale.ENGLISH).format(Date())
}
