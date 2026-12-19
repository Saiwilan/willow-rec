package com.willow.app.capture

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.willow.app.MainActivity
import com.willow.app.assistant.AssistantCaptureController
import com.willow.app.ui.components.FrostedCaptureRecordingScreen
import com.willow.app.ui.theme.WillowTheme

/**
 * Fallback Digital Assistant host activity for ACTION_ASSIST / VOICE_ASSIST or
 * microphone permission handoff from [com.willow.app.assistant.WillowAssistantSession].
 */
class CaptureActivity : ComponentActivity() {

    private val viewModel: CaptureViewModel by viewModels { CaptureViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            WillowTheme {
                val controller = viewModel.controller
                val state by controller.state.collectAsState()
                val ramblerConfigured by controller.ramblerConfigured.collectAsState()
                val context = LocalContext.current

                var hasMicPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED,
                    )
                }
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    hasMicPermission = granted
                    if (granted) {
                        viewModel.startRecording()
                    } else {
                        finish()
                    }
                }

                LaunchedEffect(Unit) {
                    if (hasMicPermission) {
                        viewModel.startRecording()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                LaunchedEffect(Unit) {
                    controller.events.collect { event ->
                        when (event) {
                            is AssistantCaptureController.Event.Saved -> {
                                startActivity(
                                    Intent(this@CaptureActivity, MainActivity::class.java)
                                        .addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                                or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                                or Intent.FLAG_ACTIVITY_CLEAR_TOP,
                                        )
                                        .putExtra(MainActivity.EXTRA_OPEN_RECORDING, event.recordingId),
                                )
                                finish()
                            }
                            AssistantCaptureController.Event.Cancelled -> finish()
                        }
                    }
                }

                BackHandler {
                    if (state.phase == AssistantCaptureController.Phase.Recording && state.elapsedMs > 500) {
                        controller.stopAndSave()
                    } else {
                        controller.discard()
                    }
                }

                Box(Modifier.fillMaxSize()) {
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
                    )

                    if (!hasMicPermission) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Willow needs microphone access to record and transcribe.",
                                color = Color.White,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(32.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.stopOnClose()
            finish()
        }
    }

    companion object {
        const val EXTRA_NEEDS_PERMISSION = "needsMicPermission"
    }
}
