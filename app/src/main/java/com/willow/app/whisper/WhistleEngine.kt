package com.willow.app.whisper

import android.content.Context
import android.os.Build
import com.willow.app.audio.WavReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface EngineState {
    data object NotLoaded : EngineState
    data object Loading : EngineState
    data object Ready : EngineState
    data class Error(val message: String) : EngineState
    data class Unsupported(val reason: String) : EngineState
}

/**
 * Owns the singleton speech model (Whistle bundled, or a downloaded Shruti
 * model): loaded once, then used for streaming (live) and file
 * (re-)transcription. All native calls are serialised because the Cactus
 * runtime keeps a single global model.
 */
class WhistleEngine(
    private val context: Context,
    private val modelStore: VoiceModelStore,
) {

    private val mutex = Mutex()
    private var streamActive = false
    private var loaded = false

    private var activeModel: SpeechModel = SpeechModels.WHISTLE
    private val _activeModel = MutableStateFlow(SpeechModels.WHISTLE)
    val active: StateFlow<SpeechModel> = _activeModel

    private val _state = MutableStateFlow<EngineState>(initialState())
    val state: StateFlow<EngineState> = _state

    private var languageCode: String? = null // null = auto-detect

    fun setLanguage(code: String?) {
        languageCode = code?.takeIf { it != "auto" }
    }

    private fun initialState(): EngineState {
        if (!Build.SUPPORTED_ABIS.contains("arm64-v8a")) {
            return EngineState.Unsupported("arm64 CPU required (found: ${Build.SUPPORTED_ABIS.firstOrNull()})")
        }
        return EngineState.NotLoaded
    }

    /** Loads the active model's weights; safe to call repeatedly. */
    suspend fun ensureLoaded(): Boolean = mutex.withLock {
        when (_state.value) {
            is EngineState.Ready -> true
            is EngineState.Unsupported, is EngineState.Error -> false
            else -> loadLocked()
        }
    }

    /**
     * Switches the runtime to [model] (Whistle or a downloaded Shruti model),
     * reloading the native weights. Throws if a stream session is in flight.
     */
    suspend fun selectModel(model: SpeechModel): Boolean = mutex.withLock {
        if (streamActive) {
            throw TranscriptionException("Finish the current recording before switching models.")
        }
        if (model.key == activeModel.key && _state.value is EngineState.Ready) return@withLock true
        if (model.source is SpeechModel.Source.Downloadable && !modelStore.isDownloaded(model.key)) {
            throw TranscriptionException("${model.displayName} isn't downloaded yet — get it in Settings.")
        }
        activeModel = model
        _activeModel.value = model
        loaded = false
        _state.value = EngineState.NotLoaded
        loadLocked()
    }

    /** Caller must hold [mutex]. */
    private suspend fun loadLocked(): Boolean = withContext(Dispatchers.IO) {
        try {
            _state.value = EngineState.Loading
            val bytes = when (val source = activeModel.source) {
                is SpeechModel.Source.Bundled ->
                    context.assets.open(source.asset).use { it.readBytes() }
                is SpeechModel.Source.Downloadable ->
                    modelStore.modelFile(activeModel.key).readBytes()
            }
            val rc = WhistleJni.nativeLoadModel(bytes)
            bytes.fill(0)
            if (rc < 0) {
                val err = WhistleJni.nativeLastError() ?: "cactus_load failed ($rc)"
                _state.value = EngineState.Error(err)
                false
            } else {
                loaded = true
                _state.value = EngineState.Ready
                true
            }
        } catch (e: Exception) {
            _state.value = EngineState.Error(e.message ?: "Failed to load ${activeModel.displayName}")
            false
        }
    }

    /**
     * A streaming session. Feed ~1 s chunks of 16 kHz mono floats; each feed
     * returns the text committed by that chunk plus the unconfirmed tail.
     */
    inner class StreamSession {
        // The runtime writes only the chunk's own output (~4 KB/s of audio);
        // 256 KiB matches the reference runtime's initial reservation.
        private val out = ByteArray(OUT_CAPACITY)

        suspend fun feed(pcm: FloatArray): WhistleResult = mutex.withLock {
            require(streamActive) { "Stream session not started" }
            val bytes = WhistleJni.nativeStreamProcess(
                pcm, pcm.size, languageCode, null, out,
            ) ?: throw TranscriptionException(WhistleJni.nativeLastError() ?: "stream process failed")
            WhistleJson.parse(bytes) ?: throw TranscriptionException("Unparseable stream result")
        }

        suspend fun finish(): WhistleResult = mutex.withLock {
            check(streamActive) { "Stream session not started" }
            val bytes = WhistleJni.nativeStreamStop(out)
                ?: throw TranscriptionException(WhistleJni.nativeLastError() ?: "stream stop failed")
            streamActive = false
            WhistleJson.parse(bytes) ?: WhistleResult()
        }
    }

    suspend fun startStreamSession(): StreamSession = mutex.withLock {
        if (_state.value !is EngineState.Ready && !loadLocked()) {
            throw TranscriptionException("${activeModel.displayName} model not available")
        }
        WhistleJni.nativeReset()
        streamActive = true
        StreamSession()
    }

    /**
     * Transcribes a WAV file by streaming through it in chunks (bounded memory,
     * progress reporting). Returns the full committed text.
     */
    suspend fun transcribeFile(
        file: File,
        onProgress: (fraction: Float) -> Unit = {},
    ): TranscriptionOutcome = withContext(Dispatchers.IO) {
        if (_state.value is EngineState.Unsupported || _state.value is EngineState.Error) {
            return@withContext TranscriptionOutcome(
                ok = false, text = null, language = null, error = "${activeModel.displayName} model not available",
            )
        }
        val reader = try {
            WavReader(file)
        } catch (e: Exception) {
            return@withContext TranscriptionOutcome(
                ok = false, text = null, language = null, error = "Cannot read audio: ${e.message}",
            )
        }
        reader.use { r ->
            val totalBytes = r.remainingBytes.coerceAtLeast(1)
            val committed = StringBuilder()
            var detected: String? = null
            try {
                val session = startStreamSession()
                while (true) {
                    val chunk = r.readMonoFloats(CHUNK_SAMPLES) ?: break
                    val result = session.feed(chunk)
                    result.text?.let { committed.append(it).append(' ') }
                    if (detected == null) detected = result.language
                    onProgress(1f - r.remainingBytes.toFloat() / totalBytes)
                }
                val tail = session.finish()
                tail.text?.let { committed.append(it) }
                tail.pending?.let { committed.append(' ').append(it) }
            } catch (e: Exception) {
                return@withContext TranscriptionOutcome(
                    ok = false,
                    text = committed.toString().trim().takeIf { it.isNotEmpty() },
                    language = detected,
                    error = e.message ?: "Transcription failed",
                )
            }
            onProgress(1f)
            TranscriptionOutcome(
                ok = true,
                text = committed.toString().trim().takeIf { it.isNotEmpty() },
                language = detected,
                error = null,
            )
        }
    }

    data class TranscriptionOutcome(
        val ok: Boolean,
        val text: String?,
        val language: String?,
        val error: String?,
    )

    class TranscriptionException(message: String) : Exception(message)

    companion object {
        private const val CHUNK_SAMPLES = 16000 // 1 second
        private const val OUT_CAPACITY = 256 * 1024
    }
}
