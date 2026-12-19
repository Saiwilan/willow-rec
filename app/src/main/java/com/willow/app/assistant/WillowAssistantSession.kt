package com.willow.app.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.willow.app.MainActivity
import com.willow.app.WillowApp
import com.willow.app.capture.CaptureActivity
import com.willow.app.ui.components.FrostedCaptureRecordingScreen
import com.willow.app.ui.theme.WillowTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Digital Assistant session triggered on power-button press and hold:
 * receives the current screen screenshot via [onHandleScreenshot], automatically
 * starts recording + live Whistle transcription, and renders the frosted overlay.
 */
class WillowAssistantSession(context: Context) : VoiceInteractionSession(context) {

    private val app = context.applicationContext as WillowApp
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val controller = AssistantCaptureController(app, sessionScope)
    private val lifecycleOwner = SessionLifecycleOwner()
    private var rippleTrigger by mutableIntStateOf(0)

    override fun onCreateContentView(): View {
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                WillowTheme {
                    val state by controller.state.collectAsState()
                    val ramblerConfigured by controller.ramblerConfigured.collectAsState()

                    LaunchedEffect(Unit) {
                        controller.events.collect { event ->
                            when (event) {
                                is AssistantCaptureController.Event.Saved -> {
                                    openRecordingInApp(event.recordingId)
                                    finish()
                                }
                                AssistantCaptureController.Event.Cancelled -> finish()
                            }
                        }
                    }

                    FrostedCaptureRecordingScreen(
                        screenshotBitmap = state.screenshotBitmap,
                        lines = state.lines,
                        pending = state.pending,
                        amplitude = state.amplitude,
                        elapsedMs = state.elapsedMs,
                        paused = state.paused,
                        saving = state.phase == AssistantCaptureController.Phase.Saving,
                        ramblerEnabled = ramblerConfigured,
                        rambling = state.rambling,
                        rambledText = state.rambledText,
                        showRambled = state.showRambled,
                        onToggleRambler = controller::toggleRambler,
                        onTogglePause = controller::togglePause,
                        onStopAndSave = controller::stopAndSave,
                        onDiscard = controller::discard,
                        liveTranscriptionEnabled = state.liveTranscriptionEnabled,
                        onToggleLiveTranscription = controller::toggleLiveTranscription,
                        onStopScreenCapture = controller::stopScreenCapture,
                        showPowerRipple = true,
                        rippleTrigger = rippleTrigger,
                    )
                }
            }
        }

        window?.window?.let { win ->
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            @Suppress("DEPRECATION")
            win.statusBarColor = android.graphics.Color.BLACK
            @Suppress("DEPRECATION")
            win.navigationBarColor = android.graphics.Color.BLACK
            win.decorView.setViewTreeLifecycleOwner(lifecycleOwner)
            win.decorView.setViewTreeViewModelStoreOwner(lifecycleOwner)
            win.decorView.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }

        return composeView
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        window?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        lifecycleOwner.moveTo(Lifecycle.State.RESUMED)
        rippleTrigger++

        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            val intent = Intent(context, CaptureActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(CaptureActivity.EXTRA_NEEDS_PERMISSION, true)
            try {
                startAssistantActivity(intent)
            } catch (_: Exception) {
                context.startActivity(intent)
            }
            finish()
            return
        }

        controller.startRecording(MediaRecorder.AudioSource.VOICE_RECOGNITION)
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        super.onHandleScreenshot(screenshot)
        if (screenshot != null) {
            controller.setScreenshot(screenshot)
        }
    }

    override fun onHide() {
        controller.stopOnClose()
        lifecycleOwner.moveTo(Lifecycle.State.CREATED)
        super.onHide()
        finish()
    }

    override fun onCloseSystemDialogs() {
        controller.stopOnClose()
        super.onCloseSystemDialogs()
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        controller.stopOnClose()
        finish()
    }

    override fun onDestroy() {
        controller.stopOnClose()
        lifecycleOwner.destroy()
        sessionScope.cancel()
        super.onDestroy()
    }

    private fun openRecordingInApp(recordingId: String) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                    or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
            .putExtra(MainActivity.EXTRA_OPEN_RECORDING, recordingId)
        try {
            startAssistantActivity(intent)
        } catch (_: Exception) {
            context.startActivity(intent)
        }
    }

    private class SessionLifecycleOwner :
        LifecycleOwner,
        SavedStateRegistryOwner,
        ViewModelStoreOwner {

        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        init {
            savedState.performAttach()
            savedState.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
        }

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }
}
