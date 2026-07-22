package com.clipbook.core.data.mapper

import com.clipbook.core.data.database.AudioSourceEntity
import com.clipbook.core.data.database.SavedSegmentEntity
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.SavedSegment

fun AudioSourceEntity.toDomain(): AudioSource {
    return AudioSource(
        id = id,
        contentUri = contentUri,
        displayName = displayName,
        mimeType = mimeType.orEmpty(),
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        createdAtEpochMs = createdAtEpochMs,
        lastOpenedAtEpochMs = lastOpenedAtEpochMs,
    )
}

fun AudioSource.toEntity(): AudioSourceEntity {
    return AudioSourceEntity(
        id = id,
        contentUri = contentUri,
        displayName = displayName,
        mimeType = mimeType,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        createdAtEpochMs = createdAtEpochMs,
        lastOpenedAtEpochMs = lastOpenedAtEpochMs,
    )
}

fun SavedSegmentEntity.toDomain(): SavedSegment {
    return SavedSegment(
        id = id,
        audioSourceId = audioSourceId,
        title = title,
        startMs = startMs,
        endMs = endMs,
        sortOrder = sortOrder,
        isFavorite = isFavorite,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun SavedSegment.toEntity(): SavedSegmentEntity {
    return SavedSegmentEntity(
        id = id,
        audioSourceId = audioSourceId,
        title = title,
        startMs = startMs,
        endMs = endMs,
        sortOrder = sortOrder,
        isFavorite = isFavorite,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}
