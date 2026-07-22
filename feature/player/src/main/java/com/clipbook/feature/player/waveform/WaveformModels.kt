package com.clipbook.feature.player.waveform

data class WaveformData(
    val audioSourceId: String,
    val durationMs: Long,
    val amplitudes: FloatArray,
    val sampleCount: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as WaveformData
        return audioSourceId == other.audioSourceId &&
            durationMs == other.durationMs &&
            sampleCount == other.sampleCount &&
            amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int {
        var result = audioSourceId.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + sampleCount
        result = 31 * result + amplitudes.contentHashCode()
        return result
    }
}

data class WaveformFingerprint(
    val contentUri: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
)

sealed interface WaveformLoadState {
    data object Idle : WaveformLoadState
    data object Loading : WaveformLoadState
    data class Ready(val data: WaveformData) : WaveformLoadState
    data object Failed : WaveformLoadState
}

internal fun computeWaveformSampleCount(durationMs: Long): Int {
    return when {
        durationMs <= 60_000L -> 512
        durationMs <= 600_000L -> 1_024
        else -> 2_048
    }.coerceIn(256, 4_096)
}

internal fun normalizePeaks(peaks: FloatArray): FloatArray {
    var max = 0f
    for (value in peaks) {
        if (value > max) max = value
    }
    if (max <= 0f) return peaks
    return FloatArray(peaks.size) { index ->
        (peaks[index] / max).coerceIn(0f, 1f)
    }
}
