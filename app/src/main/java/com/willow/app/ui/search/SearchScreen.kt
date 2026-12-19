package com.willow.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willow.app.ui.components.RecordingCard
import com.willow.app.ui.theme.WillowCard
import com.willow.app.ui.theme.WillowCardBright
import com.willow.app.ui.theme.WillowTextDim

private val SearchYellow = Color(0xFFF5B800)

@Composable
fun SearchScreen(
    onOpenRecording: (String) -> Unit,
    viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val query by viewModel.query.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val results by viewModel.results.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Search",
            color = Color.White,
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilter.entries.forEach { entry ->
                val selected = filter == entry
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setFilter(entry) },
                    label = { Text(entry.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = WillowCard,
                        labelColor = Color.White.copy(alpha = 0.8f),
                        selectedContainerColor = SearchYellow,
                        selectedLabelColor = Color.Black,
                    ),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (results.isEmpty()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (query.isBlank()) {
                        "No recordings match this filter yet."
                    } else {
                        "No memos found for \"${query.trim()}\"."
                    },
                    color = WillowTextDim,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(32.dp),
                )
            }
        } else {
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(results, key = { it.recording.id }) { result ->
                    RecordingCard(
                        recording = result.recording,
                        playing = playbackState.activeId == result.recording.id,
                        isPlaying = playbackState.isPlaying && playbackState.activeId == result.recording.id,
                        onOpen = { onOpenRecording(result.recording.id) },
                        onPlayToggle = { viewModel.togglePlayback(result.recording) },
                        matchSnippet = result.snippet,
                    )
                }
            }
        }

        // Global search input bar anchored directly above the persistent FloatingNavBar.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(WillowCardBright)
                .border(
                    width = 1.dp,
                    color = if (query.isNotEmpty()) SearchYellow.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(28.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = SearchYellow,
                modifier = Modifier.size(22.dp),
            )
            BasicTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                cursorBrush = SolidColor(SearchYellow),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth()) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search titles, transcripts, notes…",
                                color = WillowTextDim,
                                fontSize = 17.sp,
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { viewModel.setQuery("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
