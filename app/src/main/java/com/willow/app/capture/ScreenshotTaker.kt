package com.willow.app.capture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Bitmap helpers for assistant screenshots and frosted blurred backdrops. */
object ScreenshotTaker {

    /** Saves a captured bitmap as PNG into [outFile]. */
    fun savePng(bitmap: Bitmap, outFile: File): Boolean = try {
        outFile.parentFile?.mkdirs()
        outFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        outFile.exists() && outFile.length() > 0
    } catch (_: Exception) {
        false
    }

    /** Decodes a screenshot file downsampled to roughly [maxDim] on its long edge. */
    fun decodeScaled(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDim || bounds.outHeight / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, opts)
    }

    /**
     * Produces a smooth downscaled + multi-pass box-blurred bitmap for the frosted
     * glass recording backdrop so blur renders reliably on every Android API level.
     */
    fun createFrostedBlur(source: Bitmap, targetShortEdge: Int = 220, radius: Int = 12): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val scale = targetShortEdge.toFloat() / min(w, h).toFloat()
        val dstW = max(1, (w * scale).toInt())
        val dstH = max(1, (h * scale).toInt())
        val scaled = Bitmap.createScaledBitmap(source, dstW, dstH, true)
        val mutable = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
            scaled
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                if (scaled !== source && scaled !== it) scaled.recycle()
            }
        }
        fastBoxBlur(mutable, radius)
        fastBoxBlur(mutable, radius)
        return mutable
    }

    private fun fastBoxBlur(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 1 || h <= 1 || radius < 1) return
        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val window = radius * 2 + 1
        // Horizontal pass
        for (y in 0 until h) {
            val rowOffset = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (dx in -radius..radius) {
                val px = pixels[rowOffset + dx.coerceIn(0, w - 1)]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                temp[rowOffset + x] = (0xFF shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)
                val outIdx = (x - radius).coerceIn(0, w - 1)
                val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                val pOut = pixels[rowOffset + outIdx]
                val pIn = pixels[rowOffset + inIdx]
                rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (dy in -radius..radius) {
                val py = dy.coerceIn(0, h - 1) * w + x
                val px = temp[py]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                pixels[y * w + x] = (0xFF shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)
                val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
                val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
                val pOut = temp[outIdx]
                val pIn = temp[inIdx]
                rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
