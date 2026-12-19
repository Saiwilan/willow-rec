package com.willow.app.whisper

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Stores and downloads the downloadable speech models (Shruti Hindi/Telugu)
 * under filesDir/models, verifying SHA-256 while streaming to disk.
 */
class VoiceModelStore(private val context: Context) {

    private val dir: File = File(context.filesDir, "models").apply { mkdirs() }

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun modelFile(key: String): File =
        File(dir, "$key.cact")

    fun isDownloaded(key: String): Boolean {
        val file = modelFile(key)
        return file.exists() && file.length() > 0
    }

    fun downloadedKeys(): Set<String> =
        SpeechModels.ALL.filter { isDownloaded(it.key) }.map { it.key }.toSet()

    fun delete(key: String) {
        modelFile(key).delete()
    }

    /** Downloads [model] and verifies its checksum. Returns success. */
    suspend fun download(model: SpeechModel): Boolean = withContext(Dispatchers.IO) {
        val source = model.source as? SpeechModel.Source.Downloadable ?: return@withContext true
        val tmp = File(dir, "${model.key}.cact.part")
        val final = File(dir, "${model.key}.cact")
        try {
            _progress.value = _progress.value + (model.key to 0f)
            val request = Request.Builder().url(source.url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download failed: HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty download")
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                body.byteStream().use { input ->
                    tmp.outputStream().use { output ->
                        val buf = ByteArray(1 shl 16)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            total += read
                            _progress.value = _progress.value +
                                (model.key to (total.toFloat() / model.sizeBytes).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                if (!hash.equals(source.sha256, ignoreCase = true)) {
                    throw IOException("Checksum mismatch — the download is corrupt")
                }
                if (total != model.sizeBytes) {
                    throw IOException("Incomplete download ($total of ${model.sizeBytes} bytes)")
                }
            }
            if (!tmp.renameTo(final)) {
                tmp.copyTo(final, overwrite = true)
                tmp.delete()
            }
            true
        } catch (e: Exception) {
            tmp.delete()
            false
        } finally {
            _progress.value = _progress.value - model.key
        }
    }
}
