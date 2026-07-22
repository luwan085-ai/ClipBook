package com.clipbook.core.data.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipBookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioSource(audioSource: AudioSourceEntity)

    @Query("SELECT * FROM audio_sources WHERE id = :id")
    suspend fun getAudioSource(id: String): AudioSourceEntity?

    @Query("SELECT * FROM audio_sources ORDER BY lastOpenedAtEpochMs DESC")
    fun observeAudioSources(): Flow<List<AudioSourceEntity>>

    @Query(
        """
        UPDATE audio_sources
        SET lastOpenedAtEpochMs = :lastOpenedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun updateAudioSourceLastOpened(id: String, lastOpenedAtEpochMs: Long)

    @Query("DELETE FROM audio_sources WHERE id = :id")
    suspend fun deleteAudioSource(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedSegment(segment: SavedSegmentEntity)

    @Update
    suspend fun updateSavedSegment(segment: SavedSegmentEntity)

    @Delete
    suspend fun deleteSavedSegment(segment: SavedSegmentEntity)

    @Query("DELETE FROM saved_segments WHERE id = :id")
    suspend fun deleteSavedSegmentById(id: String)

    @Query("SELECT * FROM saved_segments WHERE id = :id")
    suspend fun getSavedSegment(id: String): SavedSegmentEntity?

    @Query("SELECT * FROM saved_segments ORDER BY createdAtEpochMs DESC")
    fun observeSavedSegments(): Flow<List<SavedSegmentEntity>>

    @Query("SELECT * FROM saved_segments WHERE title LIKE '%' || :query || '%' ORDER BY createdAtEpochMs DESC")
    fun searchSavedSegments(query: String): Flow<List<SavedSegmentEntity>>

    @Query("SELECT COUNT(*) FROM saved_segments")
    suspend fun getSavedSegmentCount(): Int
}
