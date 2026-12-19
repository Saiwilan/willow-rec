package com.willow.app.capture

import android.media.MediaRecorder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.assistant.AssistantCaptureController

/** ViewModel backing [CaptureActivity] (ACTION_ASSIST fallback & permission handoff). */
class CaptureViewModel(app: WillowApp) : AndroidViewModel(app) {

    val controller = AssistantCaptureController(app, viewModelScope)

    fun startRecording() {
        controller.startRecording(MediaRecorder.AudioSource.VOICE_RECOGNITION)
    }

    fun stopOnClose() {
        controller.stopOnClose()
    }

    override fun onCleared() {
        controller.stopOnClose()
        super.onCleared()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                CaptureViewModel(app)
            }
        }
    }
}
