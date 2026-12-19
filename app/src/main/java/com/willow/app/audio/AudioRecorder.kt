package com.willow.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/** A chunk of captured audio: ~1 s of 16 kHz mono samples plus its loudness (0..1). */
class AudioChunk(val pcm: FloatArray, val rms: Float) {
    val durationMs: Long get() = pcm.size * 1000L / WavWriter.SAMPLE_RATE
}

/**
 * Captures microphone audio as 16 kHz mono floats, writing a WAV file while
 * emitting chunks for live transcription and visual feedback.
 *
 * While paused the loop keeps reading and discarding so stale buffered audio
 * never floods the recording on resume; only actively recorded time is saved.
 */
class AudioRecorder {

    private var record: AudioRecord? = null
    private var writer: WavWriter? = null
    private var thread: Thread? = null
    private var outFile: File? = null

    private val paused = AtomicBoolean(false)
    private val running = AtomicBoolean(false)
    private val writtenSamples = AtomicLong(0)
    private val lock = Any()

    val isPaused: Boolean get() = paused.get()
    val isRunning: Boolean get() = running.get()

    /** Time actually captured (excludes paused periods), in ms. */
    fun elapsedRecordedMs(): Long = durationMs(writtenSamples.get())

    @SuppressLint("MissingPermission")
    fun start(
        file: File,
        audioSource: Int = MediaRecorder.AudioSource.MIC,
        onChunk: (AudioChunk) -> Unit,
    ) {
        synchronized(lock) {
            check(!running.get()) { "Recorder already running" }
            val minBuf = AudioRecord.getMinBufferSize(
                WavWriter.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
            )
            val record = AudioRecord(
                audioSource,
                WavWriter.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
                (minBuf * 2).coerceAtLeast(WavWriter.SAMPLE_RATE * Float.SIZE_BYTES),
            )
            this.record = record
            this.outFile = file
            this.writer = WavWriter(file)
            writtenSamples.set(0)
            paused.set(false)
            running.set(true)
            record.startRecording()

            val t = Thread {
                val samples = FloatArray(WavWriter.SAMPLE_RATE) // one second
                while (running.get()) {
                    val read = record.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
                    if (read <= 0) continue
                    if (paused.get()) continue
                    val data = samples.copyOf(read)
                    writer?.write(data)
                    writtenSamples.addAndGet(read.toLong())
                    var sum = 0.0
                    for (v in data) sum += (v * v).toDouble()
                    val rms = sqrt(sum / data.size).toFloat().coerceIn(0f, 1f)
                    onChunk(AudioChunk(data, rms))
                }
            }
            this.thread = t
            t.start()
        }
    }

    fun pause() {
        paused.set(true)
    }

    fun resume() {
        paused.set(false)
    }

    /** Stops capture and finalises the WAV; returns the recorded duration in ms. */
    fun stop(): Long {
        synchronized(lock) {
            if (!running.getAndSet(false)) return 0
        }
        thread?.join(2000)
        thread = null
        record?.stop()
        record?.release()
        record = null
        writer?.close()
        writer = null
        return durationMs(writtenSamples.get())
    }

    /** Stops capture and deletes the partial file; returns the discarded duration in ms. */
    fun discard(): Long {
        val file = outFile
        val duration = stop()
        file?.delete()
        return duration
    }

    companion object {
        fun durationMs(samples: Long): Long = samples * 1000L / WavWriter.SAMPLE_RATE
    }
}
