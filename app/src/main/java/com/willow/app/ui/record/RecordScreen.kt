package com.willow.app.ui.record

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willow.app.ui.components.LyricsFlow
import com.willow.app.ui.components.LyricsSheet
import com.willow.app.ui.components.RamblerBadge
import com.willow.app.ui.components.RecordingPillControls
import com.willow.app.whisper.EngineState

@Composable
fun RecordScreen(
    onSaved: (String) -> Unit,
    onCancelled: () -> Unit,
    onConfigureRambeller: () -> Unit,
    onBindControls: (RecordingPillControls?) -> Unit,
    viewModel: RecordViewModel = viewModel(factory = RecordViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()
    val rambedText by viewModel.rambedText.collectAsState()
    val rambellerConfigured by viewModel.rambellerConfigured.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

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
            viewModel.requestEngineReady()
            viewModel.startRecording()
        }
    }

    LaunchedEffect(Unit) {
        if (hasMicPermission) {
            viewModel.requestEngineReady()
            viewModel.startRecording()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is RecordViewModel.Event.Saved -> onSaved(event.recordingId)
                RecordViewModel.Event.Cancelled -> onCancelled()
                is RecordViewModel.Event.RambellerNotice -> snackbar.showSnackbar(event.message)
            }
        }
    }

    var showRambled by remember { mutableStateOf(false) }
    LaunchedEffect(rambedText) {
        if (rambedText != null) showRambled = true
    }

    BackHandler {
        if (state.phase != RecordViewModel.Phase.IDLE && state.elapsedMs > 500) {
            viewModel.stopAndSave()
        } else {
            viewModel.discard()
        }
    }

    // Stop recording immediately if the user closes or leaves the app (excluding rotation).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val activity = context as? ComponentActivity
        if (activity?.isChangingConfigurations != true &&
            state.phase != RecordViewModel.Phase.IDLE &&
            !state.saving
        ) {
            viewModel.stopOnAppClose()
            onCancelled()
        }
    }

    val engineState = state.engineState
    val unsupported = engineState is EngineState.Unsupported
    val amplitude by animateFloatAsState(
        targetValue = state.amplitude,
        animationSpec = tween(140),
        label = "screen-amplitude",
    )

    // Keep the persistent bottom pill synchronized with live recording state.
    LaunchedEffect(state.elapsedMs, amplitude, state.phase, state.saving) {
        onBindControls(
            RecordingPillControls(
                elapsedMs = state.elapsedMs,
                amplitude = amplitude,
                paused = state.phase == RecordViewModel.Phase.PAUSED,
                saving = state.saving,
                onTogglePause = viewModel::togglePause,
                onStopAndSave = viewModel::stopAndSave,
                onDiscard = viewModel::discard,
            ),
        )
    }
    DisposableEffect(Unit) {
        onDispose { onBindControls(null) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(40.dp)),
            ) {
                LyricsSheet(
                    energy = amplitude,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (showRambled && rambedText != null) {
                        Text(
                            text = rambedText.orEmpty(),
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 21.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 56.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    } else {
                        LyricsFlow(
                            committedLines = state.lines,
                            pending = state.pending,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 56.dp),
                        )
                    }
                }
                RamblerBadge(
                    rambling = state.rambling,
                    enabled = rambellerConfigured,
                    hasFormatted = rambedText != null,
                    showFormatted = showRambled,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 22.dp, bottom = 18.dp),
                    onClick = {
                        when {
                            rambedText != null -> showRambled = !showRambled
                            !rambellerConfigured -> onConfigureRambeller()
                            else -> viewModel.runRamblerOnLive()
                        }
                    },
                )
            }

            // Space occupied by the transformed persistent RecordingPillBar in FloatingNavBar.
            Spacer(Modifier.height(108.dp))
        }

        // Transcription status banner: audio is always safe; only AI state varies.
        AnimatedVisibility(
            visible = unsupported || state.transcriptionError != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp),
        ) {
            val message = when {
                engineState is EngineState.Unsupported -> engineState.reason
                engineState is EngineState.Error -> "Transcription failed: ${engineState.message} — audio still recording."
                engineState is EngineState.Loading -> "Loading transcription model…"
                else -> state.transcriptionError ?: ""
            }
            Text(
                text = message,
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .alpha(0.95f),
            )
        }

        if (!hasMicPermission) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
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

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    }
}

fun formatElapsed(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
