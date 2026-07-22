package com.clipbook.feature.player.ui

import com.clipbook.core.usecase.ValidateSegmentUseCase
import kotlin.math.max

object AbMarkerConstraints {
    const val MIN_SEGMENT_DURATION_MS = 100L
    const val RECOMMENDED_MIN_SEGMENT_DURATION_MS = 500L
    const val B_HANDLE_PREVIEW_OFFSET_MS = 700L
    val MAX_SEGMENT_DURATION_MS = ValidateSegmentUseCase.MAX_SEGMENT_DURATION_MS

    fun effectiveDurationMs(durationMs: Long): Long = durationMs.coerceAtLeast(0L)

    fun supportsSegmentEditing(durationMs: Long): Boolean =
        effectiveDurationMs(durationMs) >= MIN_SEGMENT_DURATION_MS

    fun clampStart(
        proposedStartMs: Long,
        endMs: Long,
        durationMs: Long,
    ): Long {
        val duration = effectiveDurationMs(durationMs)
        if (duration <= 0L) return 0L

        val effectiveEnd = endMs.coerceIn(0L, duration)
        val minGap = MIN_SEGMENT_DURATION_MS.coerceAtMost(duration)
        val latestStart = (effectiveEnd - minGap).coerceAtMost(duration)
        val earliestStartForMaxLength = (effectiveEnd - MAX_SEGMENT_DURATION_MS).coerceAtLeast(0L)
        val lowerBound = earliestStartForMaxLength
        val upperBound = latestStart.coerceAtLeast(0L)
        if (lowerBound > upperBound) return upperBound
        return proposedStartMs.coerceIn(lowerBound, upperBound)
    }

    fun clampEnd(
        startMs: Long,
        proposedEndMs: Long,
        durationMs: Long,
    ): Long {
        val duration = effectiveDurationMs(durationMs)
        if (duration <= 0L) return 0L

        val effectiveStart = startMs.coerceIn(0L, duration)
        val minGap = MIN_SEGMENT_DURATION_MS.coerceAtMost(duration)
        val earliestEnd = (effectiveStart + minGap).coerceAtMost(duration)
        val latestEndForMaxLength = (effectiveStart + MAX_SEGMENT_DURATION_MS).coerceAtMost(duration)
        if (earliestEnd > latestEndForMaxLength) return latestEndForMaxLength
        return proposedEndMs.coerceIn(earliestEnd, latestEndForMaxLength)
    }

    fun sanitizeStart(startMs: Long, endMs: Long, durationMs: Long): Long {
        return clampStart(
            proposedStartMs = startMs.coerceAtLeast(0L),
            endMs = endMs,
            durationMs = durationMs,
        )
    }

    fun sanitizeEnd(startMs: Long, endMs: Long, durationMs: Long): Long {
        return clampEnd(
            startMs = startMs,
            proposedEndMs = endMs,
            durationMs = durationMs,
        )
    }

    fun previewMsAfterStartDrag(startMs: Long): Long = startMs.coerceAtLeast(0L)

    fun previewMsAfterEndDrag(startMs: Long, endMs: Long): Long {
        return max(startMs.coerceAtLeast(0L), endMs - B_HANDLE_PREVIEW_OFFSET_MS)
    }

    fun isSegmentVeryShort(startMs: Long, endMs: Long): Boolean {
        val lengthMs = (endMs - startMs).coerceAtLeast(0L)
        return lengthMs in MIN_SEGMENT_DURATION_MS until RECOMMENDED_MIN_SEGMENT_DURATION_MS
    }
}
