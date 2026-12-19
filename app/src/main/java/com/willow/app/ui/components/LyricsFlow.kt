package com.willow.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Apple-Music-lyrics style live transcript: committed lines stack vertically
 * and dim with age, the unconfirmed tail glows as the active line.
 */
@Composable
fun LyricsFlow(
    committedLines: List<String>,
    pending: String,
    modifier: Modifier = Modifier,
    placeholder: String = "Start speaking…",
) {
    val listState = rememberLazyListState()
    val lineCount = committedLines.size + if (pending.isNotBlank()) 1 else 0
    LaunchedEffect(lineCount) {
        if (lineCount > 0) listState.animateScrollToItem(index = lineCount - 1)
    }

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.28f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f,
    )

    LazyColumn(
        modifier = modifier,
        state = listState,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        if (lineCount == 0) {
            item {
                Text(
                    text = placeholder,
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 24.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                )
            }
        }
        itemsIndexed(committedLines) { index, line ->
            val isLatest = index == committedLines.lastIndex
            val targetAlpha = when {
                isLatest -> 0.85f
                index >= committedLines.size - 2 -> 0.62f
                else -> 0.42f
            }
            val alpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(durationMillis = 700),
                label = "line-alpha",
            )
            Text(
                text = line,
                style = TextStyle(
                    color = Color.White.copy(alpha = alpha),
                    fontSize = 24.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = textShadow,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (pending.isNotBlank()) {
            item(key = "pending") {
                Text(
                    text = pending,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 26.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        shadow = textShadow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Container panel: the frosted gradient sheet that holds the lyrics. */
@Composable
fun LyricsSheet(
    energy: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        GrainyGradient(modifier = Modifier.fillMaxSize(), energy = energy)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 26.dp),
        ) {
            content()
        }
    }
}
