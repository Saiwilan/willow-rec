package com.willow.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Builds the 10-petal scalloped burst path shared across nav, timer, pause, and Rambler marks. */
fun buildScallopedBurstPath(
    cx: Float,
    cy: Float,
    baseRadius: Float,
    petals: Int = 10,
    steps: Int = 120,
): Path {
    val path = Path()
    for (i in 0..steps) {
        val theta = i.toFloat() / steps * 2f * PI.toFloat()
        val wobble = 1f + 0.14f * cos(theta * petals)
        val r = baseRadius * wobble
        val x = cx + cos(theta) * r
        val y = cy + sin(theta) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** The scalloped "burst" blob from the references — record accent and Rambler mark. */
@Composable
fun BurstIcon(
    color: Color,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    filled: Boolean = true,
    strokeColor: Color? = null,
    strokeWidthDp: Float = 1.5f,
) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = size.minDimension / 2f * 0.80f
        val path = buildScallopedBurstPath(cx, cy, baseRadius)

        if (filled) {
            drawPath(
                path = path,
                color = color.copy(alpha = color.alpha * alpha),
            )
            strokeColor?.let { outline ->
                drawPath(
                    path = path,
                    color = outline,
                    style = Stroke(width = strokeWidthDp.dp.toPx()),
                )
            }
        } else {
            drawPath(
                path = path,
                color = (strokeColor ?: color).let { it.copy(alpha = it.alpha * alpha) },
                style = Stroke(width = strokeWidthDp.dp.toPx()),
            )
        }
    }
}
