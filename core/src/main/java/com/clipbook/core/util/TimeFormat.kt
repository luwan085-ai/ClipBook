package com.clipbook.core.util

fun formatPlaybackTime(positionMs: Long): String {
    val safePositionMs = positionMs.coerceAtLeast(0L)
    val totalSeconds = safePositionMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
