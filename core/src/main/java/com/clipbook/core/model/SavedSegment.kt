package com.clipbook.core.model

data class SavedSegment(
    val id: String,
    val audioSourceId: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val sortOrder: Long,
    val isFavorite: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    val durationMs: Long = endMs - startMs
}
