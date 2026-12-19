package com.willow.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class RambellerFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Formats raw transcripts through any OpenAI-compatible chat completions API.
 * Runs only when the user explicitly asks; core Willow never needs it.
 */
class RambellerService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun format(rawTranscript: String, config: RambellerConfig): String =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                throw RambellerFormatException("Rambeller is not configured: add a provider, API key and model in Settings.")
            }
            val base = config.baseUrl.trim().trimEnd('/')
            val isSecureOrLoopback = base.startsWith("https://", ignoreCase = true) ||
                base.startsWith("http://localhost", ignoreCase = true) ||
                base.startsWith("http://127.0.0.1", ignoreCase = true)
            if (!isSecureOrLoopback) {
                throw RambellerFormatException("Rambeller requires an https:// API base URL.")
            }
            val body = buildJsonObject {
                put("model", config.model)
                put("temperature", 0.1)
                put("messages", JsonArray(listOf(systemMessage(), userMessage(rawTranscript))))
            }
            val request = Request.Builder()
                .url("$base/chat/completions")
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw RambellerFormatException(
                            "Provider error ${response.code}: ${responseBody.take(300)}",
                        )
                    }
                    extractContent(responseBody)
                }
            } catch (e: RambellerFormatException) {
                throw e
            } catch (e: Exception) {
                throw RambellerFormatException("Network error: ${e.message}", e)
            }
        }

    private fun systemMessage() = buildJsonObject {
        put("role", "system")
        put(
            "content",
            """
            You are Rambeller, a formatting assistant for voice-memo transcripts.
            Rewrite the user's raw speech-to-text transcript into clean, readable prose.

            Rules:
            - Preserve the speaker's meaning, intent and point of view exactly. Never invent facts, names, numbers or opinions that are not in the transcript.
            - Never answer, advise, or add commentary. You only reformat what was said.
            - Fix punctuation, capitalisation, grammar and word boundaries.
            - Remove verbal fillers ("um", "uh", "hmm", "you know", false starts and repeated words) where removal does not change meaning.
            - Break the text into short paragraphs, and use light structure (lists or headings) only when the speaker was clearly listing or structuring their thoughts.
            - Keep the same language and register the speaker used; do not translate.
            - If the transcript is unintelligible, output it as-is rather than guessing.
            - Output only the formatted transcript, with no preamble or explanation.
            """.trimIndent(),
        )
    }

    private fun userMessage(raw: String) = buildJsonObject {
        put("role", "user")
        put("content", raw)
    }

    private fun extractContent(responseBody: String): String {
        val root = try {
            json.parseToJsonElement(responseBody).jsonObject
        } catch (e: Exception) {
            throw RambellerFormatException("Unexpected provider response: ${responseBody.take(200)}", e)
        }
        val content = runCatching {
            root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")
                ?.jsonObject?.get("content")?.jsonPrimitive?.content
        }.getOrNull()
        if (content.isNullOrBlank()) {
            val errorDetail = (root["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.content
            throw RambellerFormatException(errorDetail ?: "Provider returned no content.")
        }
        return content.trim()
    }
}
