package com.clipbook.feature.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbMarkerConstraintsTest {
    private val durationMs = 120_000L

    @Test
    fun clampStart_keepsMinimumGapFromEnd() {
        val endMs = 5_000L
        assertEquals(
            4_900L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = 4_950L,
                endMs = endMs,
                durationMs = durationMs,
            ),
        )
        assertEquals(
            4_900L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = 10_000L,
                endMs = endMs,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampStart_rejectsMovingPastEnd() {
        val endMs = 5_000L
        assertEquals(
            4_900L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = 5_500L,
                endMs = endMs,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampEnd_keepsMinimumGapFromStart() {
        val startMs = 1_000L
        assertEquals(
            1_100L,
            AbMarkerConstraints.clampEnd(
                startMs = startMs,
                proposedEndMs = 1_050L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampEnd_rejectsMovingBeforeStart() {
        val startMs = 1_000L
        assertEquals(
            1_100L,
            AbMarkerConstraints.clampEnd(
                startMs = startMs,
                proposedEndMs = 500L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampStart_respectsMaxSegmentLength() {
        val endMs = 80_000L
        assertEquals(
            20_000L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = 10_000L,
                endMs = endMs,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampEnd_respectsMaxSegmentLength() {
        val startMs = 10_000L
        assertEquals(
            70_000L,
            AbMarkerConstraints.clampEnd(
                startMs = startMs,
                proposedEndMs = 80_000L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampStart_rejectsZeroAndNegativeDuration() {
        assertEquals(0L, AbMarkerConstraints.clampStart(500L, 1_000L, 0L))
        assertEquals(0L, AbMarkerConstraints.clampStart(500L, 1_000L, -1L))
    }

    @Test
    fun clampEnd_doesNotExceedAudioDuration() {
        val startMs = 119_000L
        assertEquals(
            120_000L,
            AbMarkerConstraints.clampEnd(
                startMs = startMs,
                proposedEndMs = 130_000L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun clampStart_doesNotMoveBeforeZero() {
        assertEquals(
            0L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = -500L,
                endMs = 5_000L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun handlesDurationShorterThanMinimumSegment() {
        assertEquals(
            0L,
            AbMarkerConstraints.clampStart(
                proposedStartMs = 200L,
                endMs = 50L,
                durationMs = 50L,
            ),
        )
        assertEquals(
            50L,
            AbMarkerConstraints.clampEnd(
                startMs = 0L,
                proposedEndMs = 200L,
                durationMs = 50L,
            ),
        )
    }

    @Test
    fun handlesExactMinimumAndMaximumSegmentLength() {
        val startMs = 1_000L
        val endMs = 1_100L
        assertEquals(
            startMs,
            AbMarkerConstraints.clampStart(
                proposedStartMs = startMs,
                endMs = endMs,
                durationMs = durationMs,
            ),
        )
        assertEquals(
            endMs,
            AbMarkerConstraints.clampEnd(
                startMs = startMs,
                proposedEndMs = endMs,
                durationMs = durationMs,
            ),
        )

        val longStart = 10_000L
        val longEnd = 70_000L
        assertEquals(
            longStart,
            AbMarkerConstraints.clampStart(
                proposedStartMs = longStart,
                endMs = longEnd,
                durationMs = durationMs,
            ),
        )
        assertEquals(
            longEnd,
            AbMarkerConstraints.clampEnd(
                startMs = longStart,
                proposedEndMs = longEnd,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun sanitizeRepairsOutOfBoundsValues() {
        assertEquals(
            4_900L,
            AbMarkerConstraints.sanitizeStart(
                startMs = 9_000L,
                endMs = 5_000L,
                durationMs = durationMs,
            ),
        )
        assertEquals(
            1_100L,
            AbMarkerConstraints.sanitizeEnd(
                startMs = 1_000L,
                endMs = 500L,
                durationMs = durationMs,
            ),
        )
    }

    @Test
    fun previewMsAfterEndDrag_staysBeforeEnd() {
        assertEquals(
            4_300L,
            AbMarkerConstraints.previewMsAfterEndDrag(startMs = 1_000L, endMs = 5_000L),
        )
        assertEquals(
            1_000L,
            AbMarkerConstraints.previewMsAfterEndDrag(startMs = 1_000L, endMs = 1_500L),
        )
    }

    @Test
    fun previewMsAfterEndDrag_neverMovesBeforeStart() {
        assertEquals(
            1_000L,
            AbMarkerConstraints.previewMsAfterEndDrag(startMs = 1_000L, endMs = 1_100L),
        )
    }

    @Test
    fun previewMsAfterEndDrag_neverBecomesNegative() {
        assertEquals(
            0L,
            AbMarkerConstraints.previewMsAfterEndDrag(startMs = 0L, endMs = 500L),
        )
    }

    @Test
    fun supportsSegmentEditing_requiresAtLeastMinimumDuration() {
        assertFalse(AbMarkerConstraints.supportsSegmentEditing(99L))
        assertTrue(AbMarkerConstraints.supportsSegmentEditing(100L))
    }

    @Test
    fun isSegmentVeryShort_onlyBetweenTechnicalAndRecommendedMinimum() {
        assertFalse(AbMarkerConstraints.isSegmentVeryShort(0L, 99L))
        assertTrue(AbMarkerConstraints.isSegmentVeryShort(0L, 200L))
        assertFalse(AbMarkerConstraints.isSegmentVeryShort(0L, 600L))
    }
}
