package com.clipbook.feature.player.ui

object WaveformTimeMapping {
    fun timeToX(
        timeMs: Long,
        rangeStartMs: Long,
        rangeDurationMs: Long,
        width: Float,
    ): Float {
        if (width <= 0f || rangeDurationMs <= 0L) return 0f
        return ((timeMs - rangeStartMs).toFloat() / rangeDurationMs.toFloat()) * width
    }

    fun xToTime(
        x: Float,
        width: Float,
        rangeStartMs: Long,
        rangeDurationMs: Long,
        maxDurationMs: Long,
    ): Long {
        if (width <= 0f || rangeDurationMs <= 0L) return 0L
        val fraction = (x / width).coerceIn(0f, 1f)
        return (rangeStartMs + (fraction * rangeDurationMs).toLong()).coerceIn(0L, maxDurationMs.coerceAtLeast(0L))
    }
}
