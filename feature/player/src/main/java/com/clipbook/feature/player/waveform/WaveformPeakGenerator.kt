package com.clipbook.feature.player.waveform

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

internal class WaveformPeakGenerator(
    private val context: Context,
) {
    fun generate(
        contentUri: Uri,
        durationMs: Long,
        sampleCount: Int,
    ): FloatArray {
        require(durationMs > 0L) { "durationMs must be positive" }
        require(sampleCount > 0) { "sampleCount must be positive" }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, contentUri, null)
            val trackIndex = findAudioTrackIndex(extractor)
                ?: throw IllegalStateException("오디오 트랙을 찾을 수 없어요.")
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("오디오 MIME 타입을 확인할 수 없어요.")

            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                return decodePeaks(
                    extractor = extractor,
                    codec = codec,
                    durationMs = durationMs,
                    sampleCount = sampleCount,
                    sampleRate = sampleRate,
                    channelCount = channelCount,
                )
            } finally {
                runCatching {
                    codec.stop()
                    codec.release()
                }
            }
        } finally {
            extractor.release()
        }
    }

    private fun decodePeaks(
        extractor: MediaExtractor,
        codec: MediaCodec,
        durationMs: Long,
        sampleCount: Int,
        sampleRate: Int,
        channelCount: Int,
    ): FloatArray {
        val peaks = FloatArray(sampleCount)
        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        while (!outputDone) {
            if (!inputDone) {
                val inputBufferIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputBufferIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputBufferIndex) ?: break
                    val sampleSize = extractor.readSampleData(inputBuffer, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(
                            inputBufferIndex,
                            0,
                            0,
                            0L,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                        )
                        inputDone = true
                    } else {
                        val presentationTimeUs = extractor.sampleTime
                        codec.queueInputBuffer(
                            inputBufferIndex,
                            0,
                            sampleSize,
                            presentationTimeUs,
                            0,
                        )
                        extractor.advance()
                    }
                }
            }

            val outputBufferIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            when {
                outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                outputBufferIndex >= 0 -> {
                    val outputBuffer = codec.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        accumulatePeaks(
                            pcmBuffer = outputBuffer,
                            bufferInfo = bufferInfo,
                            durationMs = durationMs,
                            sampleCount = sampleCount,
                            sampleRate = sampleRate,
                            channelCount = channelCount,
                            peaks = peaks,
                        )
                    }
                    codec.releaseOutputBuffer(outputBufferIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }
        }

        return normalizePeaks(peaks)
    }

    private fun accumulatePeaks(
        pcmBuffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
        durationMs: Long,
        sampleCount: Int,
        sampleRate: Int,
        channelCount: Int,
        peaks: FloatArray,
    ) {
        pcmBuffer.order(ByteOrder.LITTLE_ENDIAN)
        pcmBuffer.position(bufferInfo.offset)
        pcmBuffer.limit(bufferInfo.offset + bufferInfo.size)

        val safeChannelCount = channelCount.coerceAtLeast(1)
        val safeSampleRate = sampleRate.coerceAtLeast(1)
        val bufferStartFrame = (bufferInfo.presentationTimeUs * safeSampleRate / 1_000_000L)
        var sampleIndex = 0

        while (pcmBuffer.remaining() >= 2) {
            val amplitude = abs(pcmBuffer.short.toInt()) / 32768f
            val frameIndex = bufferStartFrame + (sampleIndex / safeChannelCount)
            val timeMs = (frameIndex * 1_000L / safeSampleRate).coerceIn(0L, durationMs)
            val bucket = ((timeMs.toDouble() / durationMs.toDouble()) * sampleCount)
                .toInt()
                .coerceIn(0, sampleCount - 1)
            if (amplitude > peaks[bucket]) {
                peaks[bucket] = amplitude
            }
            sampleIndex++
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int? {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return index
        }
        return null
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
    }
}
