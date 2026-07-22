package com.clipbook.core.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidateSegmentUseCaseTest {
    private val useCase = ValidateSegmentUseCase()

    @Test
    fun rejectsAudioShorterThanMinimumSegment() {
        val result = useCase(startMs = 0, endMs = 50, audioDurationMs = 50)

        assertEquals(SegmentValidationResult.AudioTooShortForSegment, result)
    }

    @Test
    fun rejectsSegmentShorterThanMinimumDuration() {
        val result = useCase(startMs = 1_000, endMs = 1_050, audioDurationMs = 60_000)

        assertTrue(result is SegmentValidationResult.SegmentTooShort)
    }

    @Test
    fun acceptsValidSegment() {
        val result = useCase(startMs = 1_000, endMs = 10_000, audioDurationMs = 60_000)

        assertEquals(SegmentValidationResult.Valid, result)
    }

    @Test
    fun rejectsNegativeStart() {
        val result = useCase(startMs = -1, endMs = 10_000, audioDurationMs = 60_000)

        assertEquals(SegmentValidationResult.StartBeforeBeginning, result)
    }

    @Test
    fun rejectsEndBeforeOrEqualStart() {
        val result = useCase(startMs = 10_000, endMs = 10_000, audioDurationMs = 60_000)

        assertEquals(SegmentValidationResult.EndNotAfterStart, result)
    }

    @Test
    fun rejectsEndAfterAudioDuration() {
        val result = useCase(startMs = 10_000, endMs = 70_000, audioDurationMs = 60_000)

        assertEquals(SegmentValidationResult.EndAfterAudioDuration, result)
    }

    @Test
    fun rejectsSegmentLongerThanSixtySeconds() {
        val result = useCase(startMs = 0, endMs = 60_001, audioDurationMs = 120_000)

        assertTrue(result is SegmentValidationResult.TooLong)
    }
}
