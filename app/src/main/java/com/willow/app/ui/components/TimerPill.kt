package com.willow.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The white pill from the record screen: bold elapsed time on the left plus
 * the red scalloped "flower" knob on the right that pulses with the voice.
 * Tapping stops and saves recording.
 */
@Composable
fun TimerPill(
    elapsedText: String,
    amplitude: Float,
    recording: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "flower")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 6000, easing = LinearEasing), RepeatMode.Restart),
        label = "flower-spin",
    )

    val pulseTarget = if (recording) (0.12f + amplitude * 0.55f).coerceAtMost(0.38f) else 0f
    val pulse by animateFloatAsState(pulseTarget, tween(180), label = "flower-pulse")

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            )
            .padding(start = 24.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = elapsedText,
            style = TextStyle(
                color = Color.Black,
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.padding(end = 14.dp),
        )
        FlowerKnob(
            rotationDeg = spin,
            pulse = pulse,
            modifier = Modifier.size(38.dp),
        )
    }
}

/** Red scalloped flower, drawn as a rotating polar-radius modulated closed path. */
@Composable
fun FlowerKnob(
    rotationDeg: Float,
    pulse: Float,
    modifier: Modifier = Modifier,
) {
    val red = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = size.minDimension / 2f * 0.72f * (1f + pulse)
        val path = buildScallopedBurstPath(cx, cy, baseRadius)

        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            drawPath(
                path = path,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF6F61), red, Color(0xFFD62B1F)),
                    center = Offset(cx, cy),
                    radius = baseRadius * 1.6f,
                ),
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.25f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}
