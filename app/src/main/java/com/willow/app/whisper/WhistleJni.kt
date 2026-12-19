package com.willow.app.whisper

/** JNI entry points for the Cactus runtime, bound in cpp/willow_jni.c. */
internal object WhistleJni {
    init {
        System.loadLibrary("willow")
    }

    external fun nativeLoadModel(cact: ByteArray): Int

    /** Returns JSON bytes of the transcription result, or null on failure. */
    external fun nativeTranscribe(
        pcm: FloatArray,
        samples: Int,
        language: String?,
        keywords: String?,
        wordTimestamps: Boolean,
        out: ByteArray,
    ): ByteArray?

    /** Streams one chunk; returns JSON bytes with committed text + pending tail, or null. */
    external fun nativeStreamProcess(
        pcm: FloatArray,
        samples: Int,
        language: String?,
        keywords: String?,
        out: ByteArray,
    ): ByteArray?

    external fun nativeStreamStop(out: ByteArray): ByteArray?

    external fun nativeReset()

    external fun nativeLastError(): String?

    external fun nativeSetThreads(threads: Int)
}
