package com.clipbook.feature.player.ui

import org.junit.Assert.assertEquals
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
}
