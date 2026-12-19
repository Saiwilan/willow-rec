package com.willow.app.audio

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile

/** Streams 16-bit mono 16 kHz PCM into a playable WAV file. */
class WavWriter(private val file: File) {
    private val out = RandomAccessFile(file, "rw").apply { setLength(0) }
    private var dataBytes = 0L

    init {
        out.seek(44)
    }

    /** appends float samples in [-1, 1]. */
    fun write(pcm: FloatArray) {
        val buf = ByteArray(pcm.size * 2)
        var b = 0
        for (sample in pcm) {
            val v = (sample.coerceIn(-1f, 1f) * 32767f).toInt()
            buf[b++] = (v and 0xFF).toByte()
            buf[b++] = ((v shr 8) and 0xFF).toByte()
        }
        out.write(buf)
        dataBytes += buf.size
    }

    fun close() {
        writeHeader()
        out.close()
    }

    private fun writeHeader() {
        val byteRate = SAMPLE_RATE * 2
        val blockAlign = 2
        out.seek(0)
        val header = ByteArray(44)
        fun put(offset: Int, s: String) = s.forEachIndexed { i, c -> header[offset + i] = c.code.toByte() }
        fun putInt(offset: Int, v: Int) {
            header[offset] = (v and 0xFF).toByte()
            header[offset + 1] = ((v shr 8) and 0xFF).toByte()
            header[offset + 2] = ((v shr 16) and 0xFF).toByte()
            header[offset + 3] = ((v shr 24) and 0xFF).toByte()
        }
        put(0, "RIFF")
        putInt(4, (36 + dataBytes).toInt())
        put(8, "WAVE")
        put(12, "fmt ")
        putInt(16, 16)
        putInt(20, 1) // PCM
        putInt(22, 1) // mono
        putInt(24, SAMPLE_RATE)
        putInt(28, byteRate)
        putInt(32, blockAlign)
        putInt(34, 16)
        put(36, "data")
        putInt(40, dataBytes.toInt())
        out.write(header)
    }

    companion object {
        const val SAMPLE_RATE = 16000
    }
}

/** Reads a mono/stereo 16-bit WAV back as float chunks, for re-transcription. */
class WavReader(private val file: File) : Closeable {
    private val stream = file.inputStream().buffered()
    private val intBuf = ByteArray(4)

    val sampleRate: Int
    val channels: Int
    val bitsPerSample: Int

    init {
        val header = ByteArray(44)
        var read = 0
        while (read < 44) {
            val n = stream.read(header, read, 44 - read)
            require(n > 0) { "Not a WAV file: ${file.name}" }
            read += n
        }
        require(String(header, 0, 4) == "RIFF" && String(header, 8, 4) == "WAVE") {
            "Not a WAV file: ${file.name}"
        }
        fun leInt(offset: Int): Int =
            (header[offset].toInt() and 0xFF) or
                ((header[offset + 1].toInt() and 0xFF) shl 8) or
                ((header[offset + 2].toInt() and 0xFF) shl 16) or
                ((header[offset + 3].toInt() and 0xFF) shl 24)
        require(leInt(20) == 1 && leInt(34) == 16) { "Unsupported WAV encoding in ${file.name}" }
        sampleRate = leInt(24)
        channels = leInt(22)
        bitsPerSample = leInt(34)
        // Skip any extra header bytes until "data" chunk.
        if (String(header, 36, 4) != "data") {
            while (true) {
                val got = stream.read(intBuf)
                if (got < 4) throw IllegalArgumentException("No data chunk in ${file.name}")
                if (String(intBuf, 0, 4) == "data") break
                val size = stream.read(intBuf).let {
                    (intBuf[0].toInt() and 0xFF) or ((intBuf[1].toInt() and 0xFF) shl 8) or
                        ((intBuf[2].toInt() and 0xFF) shl 16) or ((intBuf[3].toInt() and 0xFF) shl 24)
                }.toLong()
                var skipped = 0L
                while (skipped < size) skipped += stream.skip(size - skipped)
            }
        }
    }

    val remainingBytes: Long
        get() {
            val total = file.length() - 44
            return total.coerceAtMost(stream.available().toLong())
        }

    /** Returns the next [maxSamples] mono float samples, or null at end of stream. */
    fun readMonoFloats(maxSamples: Int): FloatArray? {
        val frameBytes = channels * 2
        val buf = ByteArray(maxSamples * frameBytes)
        var filled = 0
        while (filled < buf.size) {
            val n = stream.read(buf, filled, buf.size - filled)
            if (n <= 0) break
            filled += n
        }
        if (filled == 0) return null
        val frames = filled / frameBytes
        if (frames == 0) return null
        val result = FloatArray(frames)
        var b = 0
        for (i in 0 until frames) {
            var acc = 0
            for (ch in 0 until channels) {
                val lo = buf[b++].toInt() and 0xFF
                val hi = buf[b++].toInt()
                acc += (hi shl 8) or lo // signed 16-bit little endian
            }
            val value = (acc / channels).toShort().toFloat() / 32767f
            result[i] = value
        }
        return result
    }

    override fun close() {
        stream.close()
    }
}
