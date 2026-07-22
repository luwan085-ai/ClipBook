package com.clipbook.core.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "saved_segments",
    foreignKeys = [
        ForeignKey(
            entity = AudioSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["audioSourceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("audioSourceId"),
        Index("createdAtEpochMs"),
    ],
)
data class SavedSegmentEntity(
    @PrimaryKey val id: String,
    val audioSourceId: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val sortOrder: Long,
    val isFavorite: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
