package com.willow.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long,
    val transcript: String? = null,
    val transcriptLanguage: String? = null,
    val transcriptionStatus: Int = STATUS_NONE,
    val formattedTranscript: String? = null,
    val formattedAt: Long? = null,
    val screenshotPath: String? = null,
) {
    companion object {
        const val STATUS_NONE = 0
        const val STATUS_OK = 1
        const val STATUS_FAILED = 2
    }
}
