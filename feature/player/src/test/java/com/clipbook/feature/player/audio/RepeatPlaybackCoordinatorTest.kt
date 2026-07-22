package com.clipbook.feature.player.audio

import com.clipbook.feature.player.model.RepeatSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatPlaybackCoordinatorTest {
    private val coordinator = RepeatPlaybackCoordinator()
    private val segment = RepeatSegment(startMs = 1_000, endMs = 5_000)

    @Test
    fun seeksToStartWhenPositionReachesEnd() {
        val decision = coordinator.onPositionChanged(
            positionMs = 5_000,
            isPlaying = true,
            repeatSegment = segment,
        )

        assertEquals(RepeatPlaybackDecision.SeekToStart(1_000, shouldPlay = true), decision)
    }

    @Test
    fun doesNothingInsideSegment() {
        val decision = coordinator.onPositionChanged(
            positionMs = 3_000,
            isPlaying = true,
            repeatSegment = segment,
        )

        assertEquals(RepeatPlaybackDecision.None, decision)
    }

    @Test
    fun keepsRepeatWhenUserSeeksInsideSegment() {
        val decision = coordinator.onUserSeek(
            targetPositionMs = 3_000,
            repeatSegment = segment,
        )

        assertEquals(UserSeekDecision.KeepRepeat, decision)
    }

    @Test
    fun disablesRepeatWhenUserSeeksOutsideSegment() {
        val before = coordinator.onUserSeek(
            targetPositionMs = 500,
            repeatSegment = segment,
        )
        val after = coordinator.onUserSeek(
            targetPositionMs = 5_500,
            repeatSegment = segment,
        )

        assertTrue(before == UserSeekDecision.DisableRepeat && after == UserSeekDecision.DisableRepeat)
    }
}
