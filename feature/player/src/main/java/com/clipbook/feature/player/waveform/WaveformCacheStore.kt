package com.clipbook.feature.player.waveform

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

internal class WaveformCacheStore(
    context: Context,
) {
    private val cacheDir = File(context.filesDir, "waveforms").apply { mkdirs() }

    fun read(
        audioSourceId: String,
        fingerprint: WaveformFingerprint,
    ): WaveformData? {
        val file = cacheFile(audioSourceId)
        if (!file.exists()) return null
        return runCatching {
            DataInputStream(file.inputStream()).use { input ->
                val magic = input.readInt()
                if (magic != MAGIC) return null
                val version = input.readInt()
                if (version != VERSION) return null
                val durationMs = input.readLong()
                val fileSizeBytes = input.readLong()
                val contentUriHash = input.readLong()
                val sampleCount = input.readInt()
                if (!matchesFingerprint(fingerprint, durationMs, fileSizeBytes, contentUriHash)) {
                    return null
                }
                val amplitudes = FloatArray(sampleCount)
                val bytes = ByteArray(sampleCount * Float.SIZE_BYTES)
                input.readFully(bytes)
                val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                for (index in 0 until sampleCount) {
                    amplitudes[index] = buffer.getFloat()
                }
                WaveformData(
                    audioSourceId = audioSourceId,
                    durationMs = durationMs,
                    amplitudes = amplitudes,
                    sampleCount = sampleCount,
                )
            }
        }.getOrNull()
    }

    fun write(
        audioSourceId: String,
        fingerprint: WaveformFingerprint,
        durationMs: Long,
        amplitudes: FloatArray,
    ) {
        val file = cacheFile(audioSourceId)
        val tempFile = File(cacheDir, "${file.nameWithoutExtension}.tmp")
        runCatching {
            DataOutputStream(tempFile.outputStream()).use { output ->
                output.writeInt(MAGIC)
                output.writeInt(VERSION)
                output.writeLong(durationMs)
                output.writeLong(fingerprint.fileSizeBytes)
                output.writeLong(contentUriHash(fingerprint.contentUri))
                output.writeInt(amplitudes.size)
                val bytes = ByteBuffer.allocate(amplitudes.size * Float.SIZE_BYTES)
                    .order(ByteOrder.LITTLE_ENDIAN)
                for (amplitude in amplitudes) {
                    bytes.putFloat(amplitude)
                }
                output.write(bytes.array())
            }
            if (file.exists()) file.delete()
            tempFile.renameTo(file)
        }.onFailure {
            tempFile.delete()
        }
    }

    fun invalidate(audioSourceId: String) {
        cacheFile(audioSourceId).delete()
    }

    private fun cacheFile(audioSourceId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(audioSourceId.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return File(cacheDir, "$digest.bin")
    }

    private fun matchesFingerprint(
        fingerprint: WaveformFingerprint,
        cachedDurationMs: Long,
        cachedFileSizeBytes: Long,
        cachedContentUriHash: Long,
    ): Boolean {
        return fingerprint.durationMs == cachedDurationMs &&
            fingerprint.fileSizeBytes == cachedFileSizeBytes &&
            contentUriHash(fingerprint.contentUri) == cachedContentUriHash
    }

    private fun contentUriHash(contentUri: String): Long {
        return contentUri.hashCode().toLong()
    }

    private companion object {
        const val MAGIC = 0x43425746 // CBWF
        const val VERSION = 1
    }
}
