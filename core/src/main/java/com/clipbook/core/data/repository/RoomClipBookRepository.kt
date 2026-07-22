package com.clipbook.core.data.repository

import com.clipbook.core.data.database.ClipBookDao
import com.clipbook.core.data.mapper.toDomain
import com.clipbook.core.data.mapper.toEntity
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.SavedSegment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomClipBookRepository(
    private val dao: ClipBookDao,
) : ClipBookRepository {
    override suspend fun saveAudioSource(audioSource: AudioSource) {
        dao.upsertAudioSource(audioSource.toEntity())
    }

    override suspend fun getAudioSource(id: String): AudioSource? {
        return dao.getAudioSource(id)?.toDomain()
    }

    override suspend fun touchAudioSource(id: String, lastOpenedAtEpochMs: Long) {
        dao.updateAudioSourceLastOpened(id, lastOpenedAtEpochMs)
    }

    override fun observeAudioSources(): Flow<List<AudioSource>> {
        return dao.observeAudioSources().map { sources -> sources.map { it.toDomain() } }
    }

    override suspend fun deleteAudioSource(id: String) {
        dao.deleteAudioSource(id)
    }

    override suspend fun saveSegment(segment: SavedSegment) {
        dao.upsertSavedSegment(segment.toEntity())
    }

    override suspend fun updateSegment(segment: SavedSegment) {
        dao.updateSavedSegment(segment.toEntity())
    }

    override suspend fun deleteSegment(segment: SavedSegment) {
        dao.deleteSavedSegment(segment.toEntity())
    }

    override suspend fun deleteSegmentById(id: String) {
        dao.deleteSavedSegmentById(id)
    }

    override suspend fun getSegment(id: String): SavedSegment? {
        return dao.getSavedSegment(id)?.toDomain()
    }

    override fun observeSegments(): Flow<List<SavedSegment>> {
        return dao.observeSavedSegments().map { segments -> segments.map { it.toDomain() } }
    }

    override fun searchSegments(query: String): Flow<List<SavedSegment>> {
        return dao.searchSavedSegments(query).map { segments -> segments.map { it.toDomain() } }
    }

    override suspend fun getSegmentCount(): Int {
        return dao.getSavedSegmentCount()
    }
}
