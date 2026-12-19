package com.willow.app.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willow.app.data.RecordingEntity
import com.willow.app.ui.components.durationLabel
import com.willow.app.ui.theme.WillowCard
import com.willow.app.ui.theme.WillowCardBright
import com.willow.app.ui.theme.WillowRed
import com.willow.app.ui.theme.WillowTextDim
import com.willow.app.whisper.EngineState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    recordingId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onConfigureRambeller: () -> Unit,
    viewModel: DetailViewModel = viewModel(factory = DetailViewModel.Factory, key = recordingId),
) {
    val recording by viewModel.recording.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val engineState by viewModel.engineState.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(recordingId) { viewModel.load(recordingId) }
    LaunchedEffect(Unit) {
        viewModel.notice.collect { notice ->
            if (notice == "deleted") {
                onDeleted()
            } else {
                snackbar.showSnackbar(notice)
            }
        }
    }

    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showFormatted by remember { mutableStateOf(false) }
    var expandScreenshot by remember { mutableStateOf(false) }

    val entity = recording
    val activeHere = playbackState.activeId == recordingId
    val isPlaying = activeHere && playbackState.isPlaying
    val positionMs = if (activeHere) playbackState.positionMs else 0L
    val durationMs = entity?.durationMs ?: 0L

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Top bar aligned with Settings header placement (64dp height, 48dp Back button).
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (entity != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = { showRename = true },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = WillowCard,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = { showDelete = true },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = WillowCard,
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            entity ?: run {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                return@Column
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Header + metadata pills
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        text = entity.title,
                        color = Color.White,
                        style = MaterialTheme.typography.displayMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MetaPill(
                            SimpleDateFormat("EEE d MMM · h:mm a", Locale.ENGLISH).format(Date(entity.createdAt)),
                        )
                        if (entity.durationMs > 0) {
                            MetaPill(durationLabel(entity.durationMs))
                        }
                        entity.transcriptLanguage?.takeIf { it.isNotBlank() }?.let { lang ->
                            MetaPill(lang.uppercase(Locale.ENGLISH))
                        }
                        if (!entity.screenshotPath.isNullOrBlank()) {
                            MetaPill("Screen capture", icon = Icons.Filled.Screenshot)
                        }
                    }
                }

                // Hero expressive audio player card
                if (entity.filePath.isNotBlank()) {
                    ExpressiveAudioPlayerCard(
                        isPlaying = isPlaying,
                        activeHere = activeHere,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onTogglePlayback = viewModel::togglePlayback,
                        onSeekTo = viewModel::seekTo,
                    )
                }

                // Attached screenshot preview (tap to expand)
                entity.screenshotPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { path ->
                    var bitmap by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
                    LaunchedEffect(path) {
                        bitmap = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(path) }
                    }
                    bitmap?.let { bmp ->
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = WillowCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandScreenshot = true },
                        ) {
                            Box {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Attached screenshot",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(28.dp)),
                                )
                                Row(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .padding(14.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.Black.copy(alpha = 0.58f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Screenshot,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Captured screen · Tap to view",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        if (expandScreenshot) {
                            Dialog(
                                onDismissRequest = { expandScreenshot = false },
                                properties = DialogProperties(usePlatformDefaultWidth = false),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.94f))
                                        .clickable { expandScreenshot = false },
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Full screenshot",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                    )
                                    FilledTonalIconButton(
                                        onClick = { expandScreenshot = false },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .statusBarsPadding()
                                            .padding(16.dp),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = WillowCardBright,
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close")
                                    }
                                }
                            }
                        }
                    }
                }

                // Transcript & Rambeller Expressive Container
                TranscriptExpressiveCard(
                    entity = entity,
                    busy = busy,
                    engineState = engineState,
                    showFormatted = showFormatted,
                    onToggleFormatted = { showFormatted = it },
                    onRetranscribe = viewModel::retranscribe,
                    onRunRambeller = viewModel::runRambeller,
                    onConfigureRambeller = onConfigureRambeller,
                    onCopyText = { text ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Willow transcript", text))
                        scope.launch { snackbar.showSnackbar("Transcript copied") }
                    },
                )

                Spacer(Modifier.height(112.dp))
            }
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    }

    if (showRename) {
        var nameValue by remember { mutableStateOf(entity?.title.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Rename recording", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = nameValue,
                    onValueChange = { nameValue = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rename(nameValue)
                        showRename = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Cancel") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete recording?", color = Color.White) },
            text = {
                Text(
                    "This permanently removes the audio and its transcripts.",
                    color = WillowTextDim,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDelete = false
                        viewModel.delete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun MetaPill(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(WillowCard)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = WillowTextDim, modifier = Modifier.size(13.dp))
        }
        Text(text = text, color = WillowTextDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ExpressiveAudioPlayerCard(
    isPlaying: Boolean,
    activeHere: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlayback: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else 36.dp,
        animationSpec = spring(stiffness = 380f),
        label = "play-morph-corner",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPlaying) WillowRed.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(250),
        label = "player-border",
    )

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = WillowCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(32.dp)),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Morphing M3 Expressive play/pause surface
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(playCorner))
                        .background(WillowRed)
                        .clickable(onClick = onTogglePlayback),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Column(Modifier.weight(1f)) {
                    Slider(
                        value = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                        onValueChange = { fraction -> onSeekTo((fraction * durationMs).toLong()) },
                        enabled = activeHere && durationMs > 0,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = WillowRed,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = durationLabel(if (activeHere) positionMs else 0L),
                            style = TextStyle(
                                color = if (activeHere) Color.White else WillowTextDim,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = durationLabel(durationMs),
                            style = TextStyle(
                                color = WillowTextDim,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }

            if (activeHere && durationMs > 0) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    FilledTonalIconButton(
                        onClick = { onSeekTo((positionMs - 10_000L).coerceAtLeast(0L)) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = WillowCardBright,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Back 10 seconds")
                    }
                    FilledTonalIconButton(
                        onClick = { onSeekTo((positionMs + 10_000L).coerceAtMost(durationMs)) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = WillowCardBright,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TranscriptExpressiveCard(
    entity: RecordingEntity,
    busy: DetailViewModel.Busy,
    engineState: EngineState,
    showFormatted: Boolean,
    onToggleFormatted: (Boolean) -> Unit,
    onRetranscribe: () -> Unit,
    onRunRambeller: () -> Unit,
    onConfigureRambeller: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val activeText = if (showFormatted && entity.formattedTranscript != null) {
        entity.formattedTranscript
    } else {
        entity.transcript
    }

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = WillowCard,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Transcript",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (!activeText.isNullOrBlank()) {
                    FilledTonalIconButton(
                        onClick = { onCopyText(activeText) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = WillowCardBright,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copy transcript",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (entity.filePath.isNotBlank()) {
                    FilledTonalButton(
                        onClick = onRetranscribe,
                        enabled = !busy.transcribing,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = WillowCardBright,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (busy.transcribing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Transcribing…", fontSize = 13.sp)
                        } else {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Transcribe", fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Rambeller Format controls
            if (entity.formattedTranscript != null) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showFormatted,
                        onClick = { onToggleFormatted(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = WillowRed,
                            activeContentColor = Color.White,
                            inactiveContainerColor = WillowCardBright,
                            inactiveContentColor = Color.White.copy(alpha = 0.8f),
                        ),
                    ) { Text("Raw") }
                    SegmentedButton(
                        selected = showFormatted,
                        onClick = { onToggleFormatted(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            SegmentedButtonDefaults.Icon(active = showFormatted) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.secondary,
                            activeContentColor = Color.Black,
                            inactiveContainerColor = WillowCardBright,
                            inactiveContentColor = Color.White.copy(alpha = 0.8f),
                        ),
                    ) { Text("Rambled") }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onRunRambeller,
                        enabled = entity.transcript != null && !busy.formatting,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.Black,
                        ),
                    ) {
                        if (busy.formatting) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Format with Rambeller")
                    }
                    TextButton(onClick = onConfigureRambeller) { Text("Configure") }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(Modifier.height(16.dp))

            when {
                activeText != null -> Text(
                    text = activeText,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 18.sp,
                    lineHeight = 29.sp,
                )

                engineState is EngineState.Unsupported -> Text(
                    text = "Transcription needs an arm64 device. Your audio is safely saved — you can move this recording to an arm64 phone and transcribe it there.",
                    color = WillowTextDim,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )

                else -> Text(
                    text = if (busy.transcribing) "Transcribing…" else "No transcript yet for this recording.",
                    color = WillowTextDim,
                    fontSize = 15.sp,
                )
            }
        }
    }
}
