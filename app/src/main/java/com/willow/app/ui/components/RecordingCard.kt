package com.willow.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willow.app.capture.ScreenshotTaker
import com.willow.app.data.RecordingEntity
import com.willow.app.ui.theme.WillowCard
import com.willow.app.ui.theme.WillowCardBright
import com.willow.app.ui.theme.WillowTextDim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared recording card used by both LibraryScreen and SearchScreen. */
@Composable
fun RecordingCard(
    recording: RecordingEntity,
    playing: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlayToggle: () -> Unit,
    matchSnippet: String? = null,
) {
    val shot = recording.screenshotPath
    if (!shot.isNullOrBlank() && File(shot).exists()) {
        CaptureCard(recording, isPlaying, onOpen, onPlayToggle, shot, matchSnippet)
    } else {
        AudioRow(recording, playing, isPlaying, onOpen, onPlayToggle, matchSnippet)
    }
}

/** Capture memo: the attached screenshot, blurred, is the card background. */
@Composable
private fun CaptureCard(
    recording: RecordingEntity,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlayToggle: () -> Unit,
    screenshotPath: String,
    matchSnippet: String? = null,
) {
    var bitmap by remember(screenshotPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(screenshotPath) {
        bitmap = withContext(Dispatchers.IO) { ScreenshotTaker.decodeScaled(screenshotPath, 720) }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(if (matchSnippet != null) 136.dp else 116.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(WillowCard)
            .clickable(onClick = onOpen),
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(28.dp),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.56f),
                        ),
                    ),
                ),
        )
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = recording.title,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${dateLabel(recording.createdAt)}  |  ${durationLabel(recording.durationMs)}",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                )
                if (!matchSnippet.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = matchSnippet,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (recording.filePath.isNotBlank()) {
                Box(
                    Modifier
                        .padding(start = 12.dp)
                        .size(48.dp)
                        .background(Color.White, CircleShape)
                        .clickable(onClick = onPlayToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/** Audio-only recording: compact dark row, matching the reference list. */
@Composable
private fun AudioRow(
    recording: RecordingEntity,
    playing: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlayToggle: () -> Unit,
    matchSnippet: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(WillowCard, RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = recording.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${dateLabel(recording.createdAt)}  |  ${durationLabel(recording.durationMs)}",
                color = WillowTextDim,
                fontSize = 13.sp,
            )
            if (!matchSnippet.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = matchSnippet,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (recording.filePath.isNotBlank()) {
            Box(
                Modifier
                    .padding(start = 12.dp)
                    .size(44.dp)
                    .background(if (playing) WillowCardBright else Color(0xFF333336), CircleShape)
                    .clickable(onClick = onPlayToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

fun dateLabel(epochMs: Long): String =
    SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(epochMs))

fun durationLabel(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
