package com.willow.app.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class RecordingRepository(private val dao: RecordingDao, private val filesDir: File) {

    fun recordings(): Flow<List<RecordingEntity>> = dao.observeAll()

    fun recording(id: String): Flow<RecordingEntity?> = dao.observeById(id)

    fun search(query: String): Flow<List<RecordingEntity>> =
        if (query.isBlank()) recordings() else dao.search(query)

    suspend fun get(id: String): RecordingEntity? = dao.getById(id)

    suspend fun save(recording: RecordingEntity) = dao.insert(recording)

    suspend fun update(recording: RecordingEntity) = dao.update(recording)

    suspend fun delete(recording: RecordingEntity) {
        dao.deleteById(recording.id)
        if (recording.filePath.isNotBlank()) File(recording.filePath).delete()
        recording.screenshotPath?.takeIf { it.isNotBlank() }?.let { File(it).delete() }
    }

    fun newRecordingFile(): File {
        val dir = File(filesDir, "recordings").apply { mkdirs() }
        return File(dir, "${java.util.UUID.randomUUID()}.wav")
    }

    /** Removes WAV and screenshot files that no longer reference a database row (crash leftovers). */
    suspend fun cleanupOrphans() {
        val referenced = dao.getAllFilePaths().toSet()
        File(filesDir, "recordings").listFiles()?.forEach { file ->
            if (file.name.endsWith(".wav") && file.absolutePath !in referenced) file.delete()
        }
        val referencedShots = dao.getAllScreenshotPaths().toSet()
        File(filesDir, "captures").listFiles()?.forEach { file ->
            if (file.name.endsWith(".png") && file.absolutePath !in referencedShots) file.delete()
        }
    }
}
