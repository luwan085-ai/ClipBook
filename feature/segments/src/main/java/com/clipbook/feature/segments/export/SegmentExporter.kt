package com.clipbook.feature.segments.export

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.SavedSegment
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class SegmentExporter(
    private val context: Context,
) {
    suspend fun exportM4a(
        audioSource: AudioSource,
        segment: SavedSegment,
        destinationUri: Uri,
    ): Result<Unit> {
        return runCatching {
            val outputFile = File.createTempFile("clipbook-export-", ".m4a", context.cacheDir)
            try {
                transformToM4a(audioSource, segment, outputFile)
                copyToDestination(outputFile, destinationUri)
            } finally {
                outputFile.delete()
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun transformToM4a(
        audioSource: AudioSource,
        segment: SavedSegment,
        outputFile: File,
    ) = suspendCancellableCoroutine { continuation ->
        val inputMediaItem = MediaItem.Builder()
            .setUri(Uri.parse(audioSource.contentUri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(segment.startMs)
                    .setEndPositionMs(segment.endMs)
                    .build(),
            )
            .build()
        val editedMediaItem = EditedMediaItem.Builder(inputMediaItem).build()
        val transformer = Transformer.Builder(context)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(
                        composition: androidx.media3.transformer.Composition,
                        exportResult: ExportResult,
                    ) {
                        continuation.resume(Unit)
                    }

                    override fun onError(
                        composition: androidx.media3.transformer.Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        continuation.resumeWith(Result.failure(exportException))
                    }
                },
            )
            .build()

        continuation.invokeOnCancellation {
            transformer.cancel()
        }
        transformer.start(editedMediaItem, outputFile.absolutePath)
    }

    private suspend fun copyToDestination(
        outputFile: File,
        destinationUri: Uri,
    ) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(destinationUri, "wt").use { output ->
            requireNotNull(output) { "Cannot open export destination." }
            outputFile.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    }
}
