package com.clipbook.feature.player.model

import android.net.Uri

data class SelectedAudio(
    val uri: Uri,
    val displayName: String,
    val mimeType: String?,
    val durationMs: Long,
    val fileSizeBytes: Long?,
)
