package com.clipbook.core.usecase

class ValidateSegmentUseCase {
    operator fun invoke(
        startMs: Long,
        endMs: Long,
        audioDurationMs: Long,
    ): SegmentValidationResult {
        return when {
            audioDurationMs < MIN_SEGMENT_DURATION_MS -> SegmentValidationResult.AudioTooShortForSegment
            startMs < 0L -> SegmentValidationResult.StartBeforeBeginning
            endMs <= startMs -> SegmentValidationResult.EndNotAfterStart
            endMs - startMs < MIN_SEGMENT_DURATION_MS -> SegmentValidationResult.SegmentTooShort(MIN_SEGMENT_DURATION_MS)
            endMs > audioDurationMs -> SegmentValidationResult.EndAfterAudioDuration
            endMs - startMs > MAX_SEGMENT_DURATION_MS -> SegmentValidationResult.TooLong(MAX_SEGMENT_DURATION_MS)
            else -> SegmentValidationResult.Valid
        }
    }

    companion object {
        const val MAX_SEGMENT_DURATION_MS = 60_000L
        const val MIN_SEGMENT_DURATION_MS = 100L
    }
}

sealed interface SegmentValidationResult {
    data object Valid : SegmentValidationResult
    data object AudioTooShortForSegment : SegmentValidationResult
    data object StartBeforeBeginning : SegmentValidationResult
    data object EndNotAfterStart : SegmentValidationResult
    data class SegmentTooShort(val minDurationMs: Long) : SegmentValidationResult
    data object EndAfterAudioDuration : SegmentValidationResult
    data class TooLong(val maxDurationMs: Long) : SegmentValidationResult
}
