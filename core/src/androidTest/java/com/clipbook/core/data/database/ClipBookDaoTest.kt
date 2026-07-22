package com.clipbook.core.data.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ClipBookDaoTest {
    private lateinit var database: ClipBookDatabase
    private lateinit var dao: ClipBookDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ClipBookDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        dao = database.clipBookDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun savesAndReadsSegment() = runTest {
        dao.upsertAudioSource(audioSource())
        dao.upsertSavedSegment(segment(id = "segment-1"))

        val saved = dao.getSavedSegment("segment-1")

        assertEquals("Intro", saved?.title)
        assertEquals(1, dao.getSavedSegmentCount())
    }

    @Test
    fun deletesSegmentsWhenAudioSourceIsDeleted() = runTest {
        dao.upsertAudioSource(audioSource())
        dao.upsertSavedSegment(segment(id = "segment-1"))
        dao.upsertSavedSegment(segment(id = "segment-2"))

        dao.deleteAudioSource("audio-1")

        assertEquals(0, dao.getSavedSegmentCount())
        assertNull(dao.getSavedSegment("segment-1"))
    }

    @Test
    fun observesSegmentsByNewestCreatedFirst() = runTest {
        dao.upsertAudioSource(audioSource())
        dao.upsertSavedSegment(segment(id = "older", createdAtEpochMs = 1_000))
        dao.upsertSavedSegment(segment(id = "newer", createdAtEpochMs = 2_000))

        val segments = dao.observeSavedSegments().first()

        assertEquals(listOf("newer", "older"), segments.map { it.id })
    }

    @Test
    fun searchesSegmentsByTitle() = runTest {
        dao.upsertAudioSource(audioSource())
        dao.upsertSavedSegment(segment(id = "segment-1", title = "Intro phrase"))
        dao.upsertSavedSegment(segment(id = "segment-2", title = "Outro"))

        val segments = dao.searchSavedSegments("Intro").first()

        assertEquals(listOf("segment-1"), segments.map { it.id })
    }

    private fun audioSource(): AudioSourceEntity {
        return AudioSourceEntity(
            id = "audio-1",
            contentUri = "content://clipbook/audio-1",
            displayName = "sample.m4a",
            mimeType = "audio/mp4",
            durationMs = 120_000,
            fileSizeBytes = 10_000,
            createdAtEpochMs = 1_000,
            lastOpenedAtEpochMs = 1_000,
        )
    }

    private fun segment(
        id: String,
        title: String = "Intro",
        createdAtEpochMs: Long = 1_000,
    ): SavedSegmentEntity {
        return SavedSegmentEntity(
            id = id,
            audioSourceId = "audio-1",
            title = title,
            startMs = 1_000,
            endMs = 5_000,
            sortOrder = createdAtEpochMs,
            isFavorite = false,
            createdAtEpochMs = createdAtEpochMs,
            updatedAtEpochMs = createdAtEpochMs,
        )
    }
}
