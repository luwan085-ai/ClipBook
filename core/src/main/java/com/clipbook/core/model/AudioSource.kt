package com.clipbook.core.model

data class AudioSource(
    val id: String,
    val contentUri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val fileSizeBytes: Long?,
    val createdAtEpochMs: Long,
    val lastOpenedAtEpochMs: Long,
)
