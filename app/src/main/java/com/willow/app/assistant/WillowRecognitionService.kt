package com.willow.app.assistant

import android.content.Intent
import android.speech.RecognitionService

/**
 * Required companion RecognitionService for Android's VoiceInteractionServiceInfo
 * registration so Willow appears in Default Digital Assistant settings.
 */
class WillowRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {}
    override fun onCancel(listener: Callback?) {}
    override fun onStopListening(listener: Callback?) {}
}
