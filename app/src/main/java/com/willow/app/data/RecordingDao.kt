package com.willow.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: RecordingEntity)

    @Update
    suspend fun update(recording: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun observeById(id: String): Flow<RecordingEntity?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: String): RecordingEntity?

    @Query(
        """
        SELECT * FROM recordings
        WHERE title LIKE '%' || :query || '%'
           OR transcript LIKE '%' || :query || '%'
           OR formattedTranscript LIKE '%' || :query || '%'
           OR transcriptLanguage LIKE '%' || :query || '%'
        ORDER BY createdAt DESC
        """,
    )
    fun search(query: String): Flow<List<RecordingEntity>>

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT filePath FROM recordings")
    suspend fun getAllFilePaths(): List<String>

    @Query("SELECT screenshotPath FROM recordings WHERE screenshotPath IS NOT NULL")
    suspend fun getAllScreenshotPaths(): List<String>
}
