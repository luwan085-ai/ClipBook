package com.clipbook.feature.player.audio

import com.clipbook.feature.player.model.RepeatSegment

class RepeatPlaybackCoordinator {
    fun onPositionChanged(
        positionMs: Long,
        isPlaying: Boolean,
        repeatSegment: RepeatSegment?,
    ): RepeatPlaybackDecision {
        if (repeatSegment == null) return RepeatPlaybackDecision.None

        return when {
            positionMs >= repeatSegment.endMs -> RepeatPlaybackDecision.SeekToStart(repeatSegment.startMs, shouldPlay = true)
            positionMs < repeatSegment.startMs -> RepeatPlaybackDecision.None
            !isPlaying -> RepeatPlaybackDecision.None
            else -> RepeatPlaybackDecision.None
        }
    }

    fun onUserSeek(
        targetPositionMs: Long,
        repeatSegment: RepeatSegment?,
    ): UserSeekDecision {
        if (repeatSegment == null) return UserSeekDecision.KeepRepeat

        return if (targetPositionMs in repeatSegment.startMs..repeatSegment.endMs) {
            UserSeekDecision.KeepRepeat
        } else {
            UserSeekDecision.DisableRepeat
        }
    }
}

sealed interface RepeatPlaybackDecision {
    data object None : RepeatPlaybackDecision
    data class SeekToStart(val startMs: Long, val shouldPlay: Boolean) : RepeatPlaybackDecision
}

enum class UserSeekDecision {
    KeepRepeat,
    DisableRepeat,
}
