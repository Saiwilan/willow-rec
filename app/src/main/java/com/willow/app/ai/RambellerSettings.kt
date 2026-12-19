package com.willow.app.ai

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "rambeller")

data class RambellerConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()
}

data class TranscriptionConfig(
    val language: String = "auto", // "auto" or one of WhistleEngine LANGUAGES
)

class RambellerSettings(private val context: Context) {

    private object Keys {
        val BASE_URL = stringPreferencesKey("rambeller_base_url")
        val API_KEY = stringPreferencesKey("rambeller_api_key")
        val MODEL = stringPreferencesKey("rambeller_model")
        val LANGUAGE = stringPreferencesKey("whisper_language")
        val LIBRARY_VIEW = stringPreferencesKey("library_view_mode")
    }

    val rambellerConfig: Flow<RambellerConfig> = context.dataStore.data.map { prefs ->
        RambellerConfig(
            baseUrl = prefs[Keys.BASE_URL] ?: "",
            apiKey = prefs[Keys.API_KEY] ?: "",
            model = prefs[Keys.MODEL] ?: "",
        )
    }

    val transcriptionLanguage: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.LANGUAGE] ?: "auto"
    }

    val libraryViewMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.LIBRARY_VIEW] ?: "card"
    }

    suspend fun setRambellerConfig(config: RambellerConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BASE_URL] = config.baseUrl.trim()
            prefs[Keys.API_KEY] = config.apiKey.trim()
            prefs[Keys.MODEL] = config.model.trim()
        }
    }

    suspend fun setTranscriptionLanguage(language: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language
        }
    }

    suspend fun setLibraryViewMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LIBRARY_VIEW] = mode
        }
    }

    companion object {
        /** Verified whistle languages from the model card (en/de/fr/es/it/nl/pl). */
        val WHISTLE_LANGUAGES = listOf("en", "de", "fr", "es", "it", "nl", "pl")

        /** Languages exposed in Settings; hi/te switch to the Shruti models. */
        val TRANSCRIPTION_LANGUAGES = WHISTLE_LANGUAGES + listOf("hi", "te")

        /**
         * Curated provider presets. Gemini is exposed through Google's
         * OpenAI-compatible endpoint, so the same chat-completions client works.
         */
        val PRESETS = listOf(
            ProviderPreset(
                "OpenAI",
                "https://api.openai.com/v1",
                "gpt-4o-mini",
                listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini", "gpt-4.1"),
            ),
            ProviderPreset(
                "Groq",
                "https://api.groq.com/openai/v1",
                "llama-3.3-70b-versatile",
                listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant"),
            ),
            ProviderPreset(
                "OpenRouter",
                "https://openrouter.ai/api/v1",
                "openai/gpt-4o-mini",
                listOf(
                    "openai/gpt-4o-mini",
                    "google/gemini-2.0-flash-001",
                    "meta-llama/llama-3.3-70b-instruct",
                    "deepseek/deepseek-chat",
                ),
            ),
            ProviderPreset(
                "Gemini",
                "https://generativelanguage.googleapis.com/v1beta/openai",
                "gemini-2.0-flash",
                listOf("gemini-2.0-flash", "gemini-2.5-flash", "gemini-2.5-pro", "gemini-1.5-flash"),
            ),
            ProviderPreset(
                "Mistral",
                "https://api.mistral.ai/v1",
                "ministral-8b-latest",
                listOf("ministral-8b-latest", "mistral-small-latest", "mistral-large-latest"),
            ),
            ProviderPreset("Custom", "", "", emptyList()),
        )
    }
}

data class ProviderPreset(
    val name: String,
    val baseUrl: String,
    val model: String,
    val models: List<String> = emptyList(),
)
