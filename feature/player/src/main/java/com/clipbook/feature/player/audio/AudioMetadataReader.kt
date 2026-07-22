package com.clipbook.feature.player.audio

import android.content.ContentResolver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.clipbook.feature.player.model.SelectedAudio

class AudioMetadataReader(
    private val contentResolver: ContentResolver,
) {
    fun read(uri: Uri): Result<SelectedAudio> {
        return runCatching {
            val displayName = readDisplayName(uri) ?: "이름 없는 오디오"
            val fileSizeBytes = readFileSize(uri)
            val mimeType = contentResolver.getType(uri)
            val durationMs = readDurationMs(uri)

            SelectedAudio(
                uri = uri,
                displayName = displayName,
                mimeType = mimeType,
                durationMs = durationMs,
                fileSizeBytes = fileSizeBytes,
            )
        }
    }

    private fun readDisplayName(uri: Uri): String? {
        return contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }

    private fun readFileSize(uri: Uri): Long? {
        return contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                cursor.getLong(index)
            } else {
                null
            }
        }
    }

    private fun readDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                retriever.setDataSource(descriptor.fileDescriptor)
            } ?: error("Could not open selected audio.")
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            requireNotNull(duration) { "Duration is unknown." }
        } finally {
            retriever.release()
        }
    }
}
