package com.clipbook.core.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audio_sources")
data class AudioSourceEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val displayName: String,
    val mimeType: String?,
    val durationMs: Long,
    val fileSizeBytes: Long?,
    val createdAtEpochMs: Long,
    val lastOpenedAtEpochMs: Long,
)
