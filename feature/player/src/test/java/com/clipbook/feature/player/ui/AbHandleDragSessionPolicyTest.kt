package com.clipbook.feature.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbHandleDragSessionPolicyTest {
    private val snapshot = AbHandleDragSnapshot(
        repeatWasEnabled = true,
        wasPlaying = true,
        startMs = 1_000L,
        endMs = 5_000L,
    )

    @Test
    fun committedCommand_seeksBeforeRepeatRestore() {
        val command = AbHandleDragSessionPolicy.resolveCommitted(
            snapshot = snapshot,
            startMs = 2_000L,
            endMs = 6_000L,
            previewMs = 5_300L,
        )

        assertEquals(2_000L, command.startMs)
        assertEquals(6_000L, command.endMs)
        assertEquals(5_300L, command.seekToMs)
        assertTrue(command.restoreRepeat)
        assertTrue(command.resumePlaying)
    }

    @Test
    fun cancelledCommand_restoresOriginalMarkersWithoutSeek() {
        val command = AbHandleDragSessionPolicy.resolveCancelled(snapshot)

        assertEquals(1_000L, command.startMs)
        assertEquals(5_000L, command.endMs)
        assertNull(command.seekToMs)
        assertTrue(command.restoreRepeat)
        assertTrue(command.resumePlaying)
    }

    @Test
    fun repeatOff_playbackOff_dragEnd_keepsRepeatOffAndPlaybackOff() {
        val offSnapshot = snapshot.copy(repeatWasEnabled = false, wasPlaying = false)
        val command = AbHandleDragSessionPolicy.resolveCommitted(
            snapshot = offSnapshot,
            startMs = 2_000L,
            endMs = 6_000L,
            previewMs = 2_000L,
        )

        assertFalse(command.restoreRepeat)
        assertFalse(command.resumePlaying)
    }

    @Test
    fun repeatOn_playbackOff_dragEnd_restoresRepeatWithoutAutoPlay() {
        val pausedSnapshot = snapshot.copy(wasPlaying = false)
        val command = AbHandleDragSessionPolicy.resolveCommitted(
            snapshot = pausedSnapshot,
            startMs = 2_000L,
            endMs = 6_000L,
            previewMs = 2_000L,
        )

        assertTrue(command.restoreRepeat)
        assertFalse(command.resumePlaying)
    }

    @Test
    fun dragCancel_restoresRepeatAndPlaybackFlags() {
        val offSnapshot = snapshot.copy(repeatWasEnabled = false, wasPlaying = true)
        val command = AbHandleDragSessionPolicy.resolveCancelled(offSnapshot)

        assertFalse(command.restoreRepeat)
        assertTrue(command.resumePlaying)
    }
}
