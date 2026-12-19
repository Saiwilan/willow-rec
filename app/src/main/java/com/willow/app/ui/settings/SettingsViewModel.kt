package com.willow.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.ai.ProviderPreset
import com.willow.app.ai.RambellerConfig
import com.willow.app.assistant.WillowAssistantService
import com.willow.app.whisper.SpeechModel
import com.willow.app.whisper.SpeechModels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class SettingsViewModel(private val willowApp: WillowApp) : AndroidViewModel(willowApp) {

    data class UiState(
        val config: RambellerConfig = RambellerConfig(),
        val language: String = "auto",
        val activeModelKey: String = SpeechModels.WHISTLE.key,
        val downloaded: Set<String> = setOf(SpeechModels.WHISTLE.key),
        val downloadProgress: Map<String, Float> = emptyMap(),
        val busyModelKey: String? = null,
        val assistantEnabled: Boolean = false,
        val notice: String? = null,
    )

    private val settings = willowApp.settings
    private val engine = willowApp.whistleEngine
    private val modelStore = willowApp.modelStore

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            settings.rambellerConfig.collect { config ->
                _state.value = _state.value.copy(config = config)
            }
        }
        viewModelScope.launch {
            settings.transcriptionLanguage.collect { language ->
                _state.value = _state.value.copy(language = language)
            }
        }
        viewModelScope.launch {
            engine.active.collect { model ->
                _state.value = _state.value.copy(activeModelKey = model.key)
            }
        }
        viewModelScope.launch {
            modelStore.progress.collect { progress ->
                _state.value = _state.value.copy(downloadProgress = progress)
            }
        }
        refreshDownloaded()
        refreshAssistantStatus()
    }

    fun refreshDownloaded() {
        _state.value = _state.value.copy(downloaded = modelStore.downloadedKeys() + SpeechModels.WHISTLE.key)
    }

    fun refreshAssistantStatus() {
        _state.value = _state.value.copy(assistantEnabled = WillowAssistantService.isAssistantEnabled(willowApp))
    }

    fun applyPreset(preset: ProviderPreset) {
        updateConfig(_state.value.config.copy(baseUrl = preset.baseUrl, model = preset.model))
    }

    fun updateConfig(config: RambellerConfig) {
        _state.value = _state.value.copy(config = config)
        viewModelScope.launch { settings.setRambellerConfig(config) }
    }

    fun setLanguage(language: String) {
        _state.value = _state.value.copy(language = language)
        viewModelScope.launch {
            settings.setTranscriptionLanguage(language)
            // Hindi/Telugu require the matching Shruti model; fetch it on demand.
            val target = SpeechModels.modelForLanguage(language)
            if (target.key != SpeechModels.WHISTLE.key && !modelStore.isDownloaded(target.key)) {
                downloadModel(target)
            }
        }
    }

    fun selectModel(model: SpeechModel) {
        viewModelScope.launch {
            try {
                engine.selectModel(model)
            } catch (e: Exception) {
                _state.value = _state.value.copy(notice = e.message)
            }
        }
    }

    fun downloadModel(model: SpeechModel) {
        if (_state.value.busyModelKey != null) return
        _state.value = _state.value.copy(busyModelKey = model.key)
        viewModelScope.launch {
            val ok = modelStore.download(model)
            refreshDownloaded()
            _state.value = _state.value.copy(busyModelKey = null)
            if (ok) {
                try {
                    engine.selectModel(model)
                } catch (_: Exception) {
                }
            } else {
                _state.value = _state.value.copy(notice = "Could not download ${model.displayName}. Check your connection and try again.")
            }
        }
    }

    fun deleteModel(model: SpeechModel) {
        if (model.key == _state.value.activeModelKey) return
        modelStore.delete(model.key)
        refreshDownloaded()
    }

    fun consumeNotice() {
        _state.value = _state.value.copy(notice = null)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                SettingsViewModel(app)
            }
        }
    }
}
