package com.willow.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Random
import kotlin.math.sin

/**
 * A colourful, grainy, frosted mesh gradient — the record-screen backdrop.
 *
 * Soft radial colour blobs drift slowly on a canvas; a deterministic noise
 * bitmap overlays everything to give the frosted-glass grain from the design.
 *
 * @param energy 0..1 extra liveliness (driven by voice amplitude while recording).
 */
@Composable
fun GrainyGradient(modifier: Modifier = Modifier, energy: Float = 0f) {
    val drift = rememberInfiniteTransition(label = "aurora-drift")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora-phase",
    )
    val grain = rememberGrainBitmap()

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(Color(0xFF20242E))

        for (blob in auroraBlobs(w, h, phase)) {
            val radius = blob.radius * (1f + energy * 0.12f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        blob.color.copy(alpha = blob.alpha),
                        blob.color.copy(alpha = blob.alpha * 0.55f),
                        Color.Transparent,
                    ),
                    center = blob.center,
                    radius = radius,
                ),
                radius = radius,
                center = blob.center,
            )
        }

        // Frosted sheen: gentle vertical light falloff.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.10f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.12f),
                ),
            ),
        )

        // Grain overlay.
        grain?.let { bmp ->
            drawIntoCanvas { canvas ->
                val paint = Paint().apply { alpha = 0.14f }
                val step = bmp.width.toFloat()
                var x = 0f
                while (x < w) {
                    var y = 0f
                    while (y < h) {
                        canvas.drawImage(bmp, Offset(x, y), paint)
                        y += step
                    }
                    x += step
                }
            }
        }
    }
}

/** Reusable fine photographic grain overlay for blurred screenshot frosted surfaces. */
@Composable
fun GrainOverlay(modifier: Modifier = Modifier, alpha: Float = 0.16f) {
    val grain = rememberGrainBitmap()
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        grain?.let { bmp ->
            drawIntoCanvas { canvas ->
                val paint = Paint().apply { this.alpha = alpha }
                val step = bmp.width.toFloat()
                var x = 0f
                while (x < w) {
                    var y = 0f
                    while (y < h) {
                        canvas.drawImage(bmp, Offset(x, y), paint)
                        y += step
                    }
                    x += step
                }
            }
        }
    }
}

private data class Blob(val center: Offset, val radius: Float, val color: Color, val alpha: Float)

private fun auroraBlobs(w: Float, h: Float, t: Float): List<Blob> {
    val d = maxOf(w, h)
    fun sway(phase: Float, ampX: Float, ampY: Float): Offset = Offset(
        sin(t * 2f + phase) * ampX,
        sin(t * 1.4f + phase * 1.7f) * ampY,
    )
    return listOf(
        Blob(
            Offset(w * 0.16f, h * 0.14f) + sway(0f, w * 0.06f, h * 0.05f),
            d * 0.55f, Color(0xFF4A6A9C), 0.80f,
        ),
        Blob(
            Offset(w * 0.92f, h * 0.06f) + sway(1.3f, w * 0.04f, h * 0.04f),
            d * 0.5f, Color(0xFF2A3546), 0.85f,
        ),
        Blob(
            Offset(w * 0.42f, h * 0.46f) + sway(2.1f, w * 0.07f, h * 0.06f),
            d * 0.62f, Color(0xFFA06CD5), 0.62f,
        ),
        Blob(
            Offset(w * 0.10f, h * 0.72f) + sway(3.4f, w * 0.05f, h * 0.05f),
            d * 0.5f, Color(0xFFE17FAE), 0.55f,
        ),
        Blob(
            Offset(w * 0.80f, h * 0.58f) + sway(4.2f, w * 0.06f, h * 0.05f),
            d * 0.55f, Color(0xFFF0A468), 0.58f,
        ),
        Blob(
            Offset(w * 0.58f, h * 0.94f) + sway(5.5f, w * 0.05f, h * 0.04f),
            d * 0.48f, Color(0xFFF3C572), 0.42f,
        ),
    )
}

private operator fun Offset.plus(other: Offset): Offset = Offset(x + other.x, y + other.y)

/** Generates (once) a small grayscale noise tile used for the frosted grain. */
@Composable
private fun rememberGrainBitmap(): ImageBitmap? {
    var grain by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        grain = withContext(Dispatchers.Default) { makeGrain() }
    }
    return grain
}

private fun makeGrain(): ImageBitmap {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    val random = Random(0x51CA)
    for (i in pixels.indices) {
        val v = 120 + random.nextInt(135) // 120..254 luminance
        val alpha = if (random.nextFloat() < 0.60f) random.nextInt(110) else 0
        pixels[i] = (alpha shl 24) or (v shl 16) or (v shl 8) or v
    }
    bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
    return bitmap.asImageBitmap()
}
