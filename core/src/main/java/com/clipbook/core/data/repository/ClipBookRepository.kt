package com.clipbook.core.data.repository

import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.SavedSegment
import kotlinx.coroutines.flow.Flow

interface ClipBookRepository {
    suspend fun saveAudioSource(audioSource: AudioSource)
    suspend fun getAudioSource(id: String): AudioSource?
    suspend fun touchAudioSource(id: String, lastOpenedAtEpochMs: Long)
    fun observeAudioSources(): Flow<List<AudioSource>>
    suspend fun deleteAudioSource(id: String)
    suspend fun saveSegment(segment: SavedSegment)
    suspend fun updateSegment(segment: SavedSegment)
    suspend fun deleteSegment(segment: SavedSegment)
    suspend fun deleteSegmentById(id: String)
    suspend fun getSegment(id: String): SavedSegment?
    fun observeSegments(): Flow<List<SavedSegment>>
    fun searchSegments(query: String): Flow<List<SavedSegment>>
    suspend fun getSegmentCount(): Int
}
