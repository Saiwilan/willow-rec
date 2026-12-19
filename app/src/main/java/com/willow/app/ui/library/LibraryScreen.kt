package com.willow.app.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willow.app.data.RecordingEntity
import com.willow.app.ui.components.RecordingCard
import com.willow.app.ui.components.dateLabel
import com.willow.app.ui.components.durationLabel
import com.willow.app.ui.theme.WillowCard
import com.willow.app.ui.theme.WillowCardBright
import com.willow.app.ui.theme.WillowTextDim
import java.util.Calendar

@Composable
fun LibraryScreen(
    onOpenRecording: (String) -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val library by viewModel.library.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "Willow\nRecordings",
                color = Color.White,
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.weight(1f),
            )
            ViewModeToggle(
                mode = viewMode,
                onSelect = viewModel::setViewMode,
            )
        }

        val grouped = remember(library) { groupByMonth(library) }

        if (library.isEmpty()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 100.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No recordings yet.\nTap the red button to start.",
                    color = WillowTextDim,
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                    modifier = Modifier.padding(32.dp),
                )
            }
        } else {
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (viewMode == LibraryViewMode.LIST) {
                    grouped.forEach { (monthLabel, recordings) ->
                        item(key = "month-list-$monthLabel") {
                            Column(Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = monthLabel,
                                    color = WillowTextDim,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                                )
                                GroupedMonthListCard(
                                    recordings = recordings,
                                    activeId = playbackState.activeId,
                                    isPlaying = playbackState.isPlaying,
                                    onOpen = onOpenRecording,
                                    onPlayToggle = viewModel::togglePlayback,
                                )
                            }
                        }
                    }
                } else {
                    grouped.forEach { (monthLabel, recordings) ->
                        item(key = "month-$monthLabel") {
                            Text(
                                text = monthLabel,
                                color = WillowTextDim,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp),
                            )
                        }
                        items(recordings, key = { it.id }) { recording ->
                            RecordingCard(
                                recording = recording,
                                playing = playbackState.activeId == recording.id,
                                isPlaying = playbackState.isPlaying && playbackState.activeId == recording.id,
                                onOpen = { onOpenRecording(recording.id) },
                                onPlayToggle = { viewModel.togglePlayback(recording) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    mode: LibraryViewMode,
    onSelect: (LibraryViewMode) -> Unit,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(WillowCard)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewModeChip(
            selected = mode == LibraryViewMode.CARD,
            icon = Icons.Filled.ViewAgenda,
            label = "Card view",
            onClick = { onSelect(LibraryViewMode.CARD) },
        )
        ViewModeChip(
            selected = mode == LibraryViewMode.LIST,
            icon = Icons.AutoMirrored.Filled.ViewList,
            label = "List view",
            onClick = { onSelect(LibraryViewMode.LIST) },
        )
    }
}

@Composable
private fun ViewModeChip(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        animationSpec = tween(180),
        label = "view-chip-bg-$label",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) Color.Black else WillowTextDim,
        animationSpec = tween(180),
        label = "view-chip-tint-$label",
    )
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Grouped month list matching the reference image:
 * all memos for a month sit in one dark rounded container separated by crisp hairline dividers.
 */
@Composable
private fun GroupedMonthListCard(
    recordings: List<RecordingEntity>,
    activeId: String?,
    isPlaying: Boolean,
    onOpen: (String) -> Unit,
    onPlayToggle: (RecordingEntity) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = WillowCard,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            recordings.forEachIndexed { index, recording ->
                val activeHere = activeId == recording.id
                val playingHere = activeHere && isPlaying
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(recording.id) }
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = recording.title,
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${dateLabel(recording.createdAt)}  |  ${durationLabel(recording.durationMs)}",
                            color = WillowTextDim,
                            fontSize = 13.sp,
                        )
                    }
                    if (recording.filePath.isNotBlank()) {
                        Box(
                            Modifier
                                .padding(start = 12.dp)
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (activeHere) WillowCardBright else Color(0xFF2C2C2E))
                                .clickable { onPlayToggle(recording) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (playingHere) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playingHere) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (index < recordings.lastIndex) {
                    HorizontalDivider(
                        color = Color.Black.copy(alpha = 0.72f),
                        thickness = 1.dp,
                    )
                }
            }
        }
    }
}

/** Month buckets in recency order with reference-style labels ("Dec", "Oct", "Sept"). */
fun groupByMonth(recordings: List<RecordingEntity>): List<Pair<String, List<RecordingEntity>>> {
    val calendar = Calendar.getInstance()
    val thisYear = calendar.get(Calendar.YEAR)
    val labels = mapOf(
        Calendar.JANUARY to "Jan", Calendar.FEBRUARY to "Feb", Calendar.MARCH to "Mar",
        Calendar.APRIL to "Apr", Calendar.MAY to "May", Calendar.JUNE to "June",
        Calendar.JULY to "July", Calendar.AUGUST to "Aug", Calendar.SEPTEMBER to "Sept",
        Calendar.OCTOBER to "Oct", Calendar.NOVEMBER to "Nov", Calendar.DECEMBER to "Dec",
    )
    return recordings
        .groupBy { recording ->
            calendar.timeInMillis = recording.createdAt
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val label = labels.getValue(month)
            val header = if (year == thisYear) label else "$label $year"
            "%04d-%02d".format(year, month + 1) to header
        }
        .toList()
        .sortedByDescending { (_, recordingsInMonth) ->
            recordingsInMonth.maxOf { it.createdAt }
        }
        .map { (_, recordingsInMonth) ->
            val header = recordingsInMonth.first().let { first ->
                calendar.timeInMillis = first.createdAt
                val label = labels.getValue(calendar.get(Calendar.MONTH))
                if (calendar.get(Calendar.YEAR) == thisYear) label else "$label ${calendar.get(Calendar.YEAR)}"
            }
            header to recordingsInMonth.sortedByDescending { it.createdAt }
        }
}
