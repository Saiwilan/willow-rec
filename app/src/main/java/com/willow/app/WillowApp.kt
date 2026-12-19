package com.willow.app

import android.app.Application
import com.willow.app.ai.RambellerService
import com.willow.app.ai.RambellerSettings
import com.willow.app.audio.AudioRecorder
import com.willow.app.data.RecordingRepository
import com.willow.app.data.WillowDatabase
import com.willow.app.playback.PlaybackController
import com.willow.app.whisper.SpeechModels
import com.willow.app.whisper.VoiceModelStore
import com.willow.app.whisper.WhistleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WillowApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { WillowDatabase.build(this) }
    val repository by lazy { RecordingRepository(database.recordingDao(), filesDir) }
    val settings by lazy { RambellerSettings(this) }
    val modelStore by lazy { VoiceModelStore(this) }
    val whistleEngine by lazy { WhistleEngine(this, modelStore) }
    val rambeller by lazy { RambellerService() }
    val recorder by lazy { AudioRecorder() }
    val playback by lazy { PlaybackController(this) }

    override fun onCreate() {
        super.onCreate()
        // Warm the speech weights in the background so the first recording
        // starts transcribing immediately.
        appScope.launch { whistleEngine.ensureLoaded() }
        appScope.launch { repository.cleanupOrphans() }
        appScope.launch {
            settings.transcriptionLanguage.collect { language ->
                whistleEngine.setLanguage(language)
                // Hindi/Telugu need their Shruti model; switch when it's on disk.
                val target = SpeechModels.modelForLanguage(language)
                val available = target.source is com.willow.app.whisper.SpeechModel.Source.Bundled ||
                    modelStore.isDownloaded(target.key)
                if (available && whistleEngine.active.value.key != target.key) {
                    try {
                        whistleEngine.selectModel(target)
                    } catch (_: Exception) {
                        // Engine busy with an active recording; keep current model.
                    }
                }
            }
        }
    }
}
