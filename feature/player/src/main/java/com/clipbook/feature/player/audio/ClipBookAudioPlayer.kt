package com.clipbook.feature.player.audio

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.clipbook.feature.player.model.RepeatSegment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executor

class ClipBookAudioPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val mainExecutor = MainThreadExecutor()
    private val repeatCoordinator = RepeatPlaybackCoordinator()
    private val controllerFuture: ListenableFuture<MediaController>
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mutableState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val activeController = controller ?: return
            mutableState.update {
                it.copy(
                    durationMs = activeController.duration.takeIf { duration -> duration > 0L } ?: it.durationMs,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            mutableState.update { it.copy(errorMessage = "오디오를 재생할 수 없어요. 다른 파일을 선택해 주세요.") }
        }
    }

    private val mutableState = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = mutableState

    init {
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, ClipBookPlaybackService::class.java),
        )
        controllerFuture = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                controller = controllerFuture.get().also { mediaController ->
                    mediaController.addListener(listener)
                    mutableState.update {
                        it.copy(
                            isPlaying = mediaController.isPlaying,
                            positionMs = mediaController.currentPosition.coerceAtLeast(0L),
                            durationMs = mediaController.duration.takeIf { duration -> duration > 0L } ?: it.durationMs,
                            isReady = true,
                        )
                    }
                }
            },
            mainExecutor,
        )
    }

    fun load(uri: Uri, displayName: String, durationMs: Long) {
        withController { mediaController ->
            mediaController.setMediaItem(
                MediaItem.Builder()
                    .setUri(uri)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(displayName)
                            .setArtist("ClipBook")
                            .build(),
                    )
                    .build(),
            )
            mediaController.prepare()
            mutableState.value = AudioPlayerState(durationMs = durationMs, isReady = true)
        }
    }

    fun pause() {
        withController { mediaController ->
            if (mediaController.isPlaying) {
                mediaController.pause()
            }
        }
    }

    fun playPause() {
        withController { mediaController ->
            if (mediaController.isPlaying) {
                mediaController.pause()
            } else {
                mediaController.play()
            }
        }
    }

    fun play() {
        withController { mediaController ->
            if (!mediaController.isPlaying) {
                mediaController.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val durationMs = mutableState.value.durationMs
        val clamped = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        withController { mediaController ->
            if (repeatCoordinator.onUserSeek(clamped, mutableState.value.repeatSegment) == UserSeekDecision.DisableRepeat) {
                mutableState.update { it.copy(repeatSegment = null) }
            }
            mediaController.seekTo(clamped)
            mutableState.update { it.copy(positionMs = clamped) }
        }
    }

    fun syncPosition() {
        val activeController = controller ?: return
        val repeatSegment = mutableState.value.repeatSegment
        when (
            val decision = repeatCoordinator.onPositionChanged(
                positionMs = activeController.currentPosition,
                isPlaying = activeController.isPlaying,
                repeatSegment = repeatSegment,
            )
        ) {
            RepeatPlaybackDecision.None -> Unit
            is RepeatPlaybackDecision.SeekToStart -> {
                activeController.seekTo(decision.startMs)
                if (decision.shouldPlay && !activeController.isPlaying) {
                    activeController.play()
                }
            }
        }
        mutableState.update {
            it.copy(
                positionMs = activeController.currentPosition.coerceAtLeast(0L),
                durationMs = activeController.duration.takeIf { duration -> duration > 0L } ?: it.durationMs,
                isPlaying = activeController.isPlaying,
            )
        }
    }

    fun setRepeatSegment(segment: RepeatSegment?, seekToStart: Boolean = true) {
        mutableState.update { it.copy(repeatSegment = segment) }
        if (segment != null && seekToStart) {
            withController { mediaController ->
                mediaController.seekTo(segment.startMs)
                mutableState.update { it.copy(positionMs = segment.startMs) }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
        withController { mediaController ->
            mediaController.setPlaybackSpeed(clamped)
            mutableState.update { it.copy(playbackSpeed = clamped) }
        }
    }

    fun release() {
        controller?.removeListener(listener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let(block) ?: mutableState.update {
            it.copy(errorMessage = "재생 준비 중이에요. 잠시 후 다시 시도해 주세요.")
        }
    }
}

data class AudioPlayerState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatSegment: RepeatSegment? = null,
    val errorMessage: String? = null,
)

const val MIN_PLAYBACK_SPEED = 0.7f
const val MAX_PLAYBACK_SPEED = 1.2f
const val PLAYBACK_SPEED_STEP = 0.1f

private class MainThreadExecutor : Executor {
    private val handler = Handler(Looper.getMainLooper())

    override fun execute(command: Runnable) {
        handler.post(command)
    }
}
