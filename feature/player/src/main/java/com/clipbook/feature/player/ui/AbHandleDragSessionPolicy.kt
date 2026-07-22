package com.clipbook.feature.player.ui

data class AbHandleDragSnapshot(
    val repeatWasEnabled: Boolean,
    val wasPlaying: Boolean,
    val startMs: Long?,
    val endMs: Long?,
)

data class AbHandleDragFinishCommand(
    val startMs: Long?,
    val endMs: Long?,
    val seekToMs: Long?,
    val restoreRepeat: Boolean,
    val resumePlaying: Boolean,
)

object AbHandleDragSessionPolicy {
    fun resolveCommitted(
        snapshot: AbHandleDragSnapshot,
        startMs: Long?,
        endMs: Long?,
        previewMs: Long,
    ): AbHandleDragFinishCommand = AbHandleDragFinishCommand(
        startMs = startMs,
        endMs = endMs,
        seekToMs = previewMs,
        restoreRepeat = snapshot.repeatWasEnabled && startMs != null && endMs != null,
        resumePlaying = snapshot.wasPlaying,
    )

    fun resolveCancelled(snapshot: AbHandleDragSnapshot): AbHandleDragFinishCommand =
        AbHandleDragFinishCommand(
            startMs = snapshot.startMs,
            endMs = snapshot.endMs,
            seekToMs = null,
            restoreRepeat = snapshot.repeatWasEnabled &&
                snapshot.startMs != null &&
                snapshot.endMs != null,
            resumePlaying = snapshot.wasPlaying,
        )
}
