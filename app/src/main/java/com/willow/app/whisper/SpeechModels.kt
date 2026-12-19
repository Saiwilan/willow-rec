package com.willow.app.whisper

import androidx.annotation.DrawableRes
import com.willow.app.R

/**
 * A speech model loadable by the Cactus runtime. Whistle (bundled) covers
 * European languages; the downloadable Shruti models cover Hindi and Telugu.
 * All are `.cact` bundles loaded through the same `cactus_load` path.
 */
data class SpeechModel(
    val key: String,
    val displayName: String,
    val provider: String,
    val languageSummary: String,
    val languages: List<String>,
    val sizeBytes: Long,
    @DrawableRes val artwork: Int,
    val source: Source,
) {
    sealed interface Source {
        /** Shipped inside the APK's assets. */
        data class Bundled(val asset: String) : Source

        /** Fetched once from Hugging Face, stored under filesDir/models. */
        data class Downloadable(val url: String, val sha256: String) : Source
    }

    val isDownloadable: Boolean get() = source is Source.Downloadable
}

object SpeechModels {

    val WHISTLE = SpeechModel(
        key = "whistle",
        displayName = "Whistle",
        provider = "Cactus Compute",
        languageSummary = "English · German · French · Spanish · Italian · Dutch · Polish",
        languages = listOf("en", "de", "fr", "es", "it", "nl", "pl"),
        sizeBytes = 16_919_407,
        artwork = R.drawable.engine_whistle,
        source = SpeechModel.Source.Bundled("whistle.cact"),
    )

    val SHRUTI_HINDI = SpeechModel(
        key = "shruti-hi",
        displayName = "Shruti · हिन्दी",
        provider = "udgamlabs",
        languageSummary = "Hindi + English (handles Hinglish)",
        languages = listOf("hi", "en"),
        sizeBytes = 29_546_527,
        artwork = R.drawable.engine_shruti_hindi,
        source = SpeechModel.Source.Downloadable(
            url = "https://huggingface.co/udgamlabs/Shruti/resolve/main/shruti.cact",
            sha256 = "b189e954aaed4a9fd41acbad3ac05e486381e96325b22a4c695b9ea5153d7065",
        ),
    )

    val SHRUTI_TELUGU = SpeechModel(
        key = "shruti-te",
        displayName = "Shruti · తెలుగు",
        provider = "udgamlabs",
        languageSummary = "Telugu + English",
        languages = listOf("te", "en"),
        sizeBytes = 29_742_633,
        artwork = R.drawable.engine_shruti_telugu,
        source = SpeechModel.Source.Downloadable(
            url = "https://huggingface.co/udgamlabs/shruti-telugu/resolve/main/shruti-telugu.cact",
            sha256 = "197166720f32163bc2102ebf9dc0374d51ec9928175649071da92d943cca0d9e",
        ),
    )

    val ALL = listOf(WHISTLE, SHRUTI_HINDI, SHRUTI_TELUGU)

    fun byKey(key: String): SpeechModel = ALL.firstOrNull { it.key == key } ?: WHISTLE

    /** Hindi/Telugu transcription requires their Shruti model; the rest use Whistle. */
    fun modelForLanguage(code: String): SpeechModel = when (code) {
        "hi" -> SHRUTI_HINDI
        "te" -> SHRUTI_TELUGU
        else -> WHISTLE
    }
}
