package com.willow.app.whisper

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class WhistleResult(
    val text: String? = null,
    val pending: String? = null,
    val language: String? = null,
    val received: Double? = null,
    val pass_ms: Double? = null,
    val ttft_ms: Double? = null,
    val decode_tps: Double? = null,
)

object WhistleJson {
    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(bytes: ByteArray): WhistleResult? = runCatching {
        val s = String(bytes, Charsets.UTF_8).trim('\u0000', ' ', '\n')
        if (s.isEmpty()) null else json.decodeFromString<WhistleResult>(s)
    }.getOrNull()
}
