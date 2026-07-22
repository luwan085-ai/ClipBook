package com.clipbook.feature.player.model

data class RepeatSegment(
    val startMs: Long,
    val endMs: Long,
) {
    val durationMs: Long = endMs - startMs
}
