package com.clipbook.feature.player.ui

import com.clipbook.core.usecase.ValidateSegmentUseCase

object AbMarkerConstraints {
    const val MIN_SEGMENT_DURATION_MS = 100L
    val MAX_SEGMENT_DURATION_MS = ValidateSegmentUseCase.MAX_SEGMENT_DURATION_MS

    fun clampStart(
        proposedStartMs: Long,
        endMs: Long,
        durationMs: Long,
    ): Long {
        val latestStart = (endMs - MIN_SEGMENT_DURATION_MS).coerceAtMost(durationMs)
        val earliestStartForMaxLength = (endMs - MAX_SEGMENT_DURATION_MS).coerceAtLeast(0L)
        val lowerBound = earliestStartForMaxLength
        val upperBound = latestStart.coerceAtLeast(0L)
        return proposedStartMs.coerceIn(lowerBound, upperBound)
    }

    fun clampEnd(
        startMs: Long,
        proposedEndMs: Long,
        durationMs: Long,
    ): Long {
        val earliestEnd = (startMs + MIN_SEGMENT_DURATION_MS).coerceAtMost(durationMs)
        val latestEndForMaxLength = (startMs + MAX_SEGMENT_DURATION_MS).coerceAtMost(durationMs)
        return proposedEndMs.coerceIn(earliestEnd, latestEndForMaxLength)
    }
}
