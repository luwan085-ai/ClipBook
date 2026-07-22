package com.clipbook.core.usecase

class ValidateSegmentUseCase {
    operator fun invoke(
        startMs: Long,
        endMs: Long,
        audioDurationMs: Long,
    ): SegmentValidationResult {
        return when {
            startMs < 0L -> SegmentValidationResult.StartBeforeBeginning
            endMs <= startMs -> SegmentValidationResult.EndNotAfterStart
            endMs > audioDurationMs -> SegmentValidationResult.EndAfterAudioDuration
            endMs - startMs > MAX_SEGMENT_DURATION_MS -> SegmentValidationResult.TooLong(MAX_SEGMENT_DURATION_MS)
            else -> SegmentValidationResult.Valid
        }
    }

    companion object {
        const val MAX_SEGMENT_DURATION_MS = 60_000L
    }
}

sealed interface SegmentValidationResult {
    data object Valid : SegmentValidationResult
    data object StartBeforeBeginning : SegmentValidationResult
    data object EndNotAfterStart : SegmentValidationResult
    data object EndAfterAudioDuration : SegmentValidationResult
    data class TooLong(val maxDurationMs: Long) : SegmentValidationResult
}
