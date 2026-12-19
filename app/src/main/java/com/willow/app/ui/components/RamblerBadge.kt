package com.willow.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willow.app.ui.theme.GoogleSansFlex

/**
 * The "RAMBLER FORMAT" mark from the reference: scalloped burst beside a stacked
 * bold-italic label in Google Sans Flex.
 * - Disabled / Raw: hollow white outline burst
 * - Enabled / Rambled: vibrant green filled burst with a crisp white outline
 */
@Composable
fun RamblerBadge(
    rambling: Boolean,
    enabled: Boolean,
    hasFormatted: Boolean,
    showFormatted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(0xFF6CF26C)
    val isActiveGreen = if (hasFormatted) showFormatted else enabled
    val labelShadow = Shadow(color = Color.Black.copy(alpha = 0.45f), offset = Offset(0f, 1.5f), blurRadius = 5f)

    Row(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (rambling) {
            CircularProgressIndicator(
                color = accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp),
            )
        } else {
            BurstIcon(
                color = if (isActiveGreen) accent else Color.White,
                filled = isActiveGreen,
                strokeColor = Color.White.copy(alpha = 0.94f),
                strokeWidthDp = 1.6f,
                modifier = Modifier.size(32.dp),
            )
        }
        Column {
            val lineStyle = TextStyle(
                fontFamily = GoogleSansFlex,
                color = Color.White,
                fontSize = 15.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                letterSpacing = 0.9.sp,
                shadow = labelShadow,
            )
            Text(
                text = if (hasFormatted) {
                    if (showFormatted) "RAMBLED" else "RAW"
                } else {
                    "RAMBLER"
                },
                style = lineStyle,
            )
            if (!hasFormatted) {
                Text(
                    text = "FORMAT",
                    style = lineStyle.copy(color = Color.White.copy(alpha = 0.94f)),
                )
            }
        }
    }
}

/** Scalloped white burst control button (used for Pause/Resume in the recording pill). */
@Composable
fun ScallopedControlButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(68.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val path = buildScallopedBurstPath(
                cx = size.width / 2f,
                cy = size.height / 2f,
                baseRadius = size.minDimension / 2f * 0.84f,
            )
            drawPath(path = path, color = containerColor)
        }
        content()
    }
}

/** White circle control kept for simple circular actions. */
@Composable
fun RoundControlButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
