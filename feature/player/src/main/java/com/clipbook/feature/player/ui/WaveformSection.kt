package com.clipbook.feature.player.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.clipbook.feature.player.waveform.WaveformLoadState
import com.clipbook.feature.player.waveform.WaveformLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WaveformSection(
    audioSourceId: String?,
    contentUri: Uri?,
    durationMs: Long,
    fileSizeBytes: Long?,
    positionMs: Long,
    startMs: Long?,
    endMs: Long?,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    visibleStartMs: Long? = null,
    visibleEndMs: Long? = null,
    enableAbHandles: Boolean = startMs != null || endMs != null,
    onSegmentChange: ((startMs: Long, endMs: Long) -> Unit)? = null,
    onStartChange: ((startMs: Long) -> Unit)? = null,
    onEndChange: ((endMs: Long) -> Unit)? = null,
    onMarkerAdjust: ((startMs: Long, endMs: Long, previewMs: Long) -> Unit)? = null,
    onStartAdjust: ((startMs: Long, previewMs: Long) -> Unit)? = null,
    onHandleDragStart: (() -> Unit)? = null,
    onHandleDragFinish: ((previewMs: Long, committed: Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val loader = remember { WaveformLoader(context.applicationContext) }
    val hasMarkerCallbacks = onSegmentChange != null || onStartChange != null || onEndChange != null
    var loadState by remember(audioSourceId, contentUri, durationMs, fileSizeBytes) {
        mutableStateOf<WaveformLoadState>(WaveformLoadState.Idle)
    }

    LaunchedEffect(audioSourceId, contentUri, durationMs, fileSizeBytes) {
        if (audioSourceId.isNullOrBlank() || contentUri == null || durationMs <= 0L) {
            loadState = WaveformLoadState.Idle
            return@LaunchedEffect
        }
        loadState = WaveformLoadState.Loading
        loadState = withContext(Dispatchers.IO) {
            loader.load(
                audioSourceId = audioSourceId,
                contentUri = contentUri,
                durationMs = durationMs,
                fileSizeBytes = fileSizeBytes,
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        when (val state = loadState) {
            WaveformLoadState.Idle -> {
                SeekFallback(
                    durationMs = durationMs,
                    positionMs = positionMs,
                    onSeek = onSeek,
                )
            }
            WaveformLoadState.Loading -> {
                WaveformSkeleton()
                Text(
                    text = "파형 생성 중…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is WaveformLoadState.Ready -> {
                AudioWaveformTrack(
                    waveform = state.data,
                    positionMs = positionMs,
                    startMs = startMs,
                    endMs = endMs,
                    onSeek = onSeek,
                    visibleStartMs = visibleStartMs,
                    visibleEndMs = visibleEndMs,
                    enableAbHandles = enableAbHandles &&
                        AbMarkerConstraints.supportsSegmentEditing(durationMs) &&
                        hasMarkerCallbacks,
                    onSegmentChange = onSegmentChange,
                    onStartChange = onStartChange,
                    onEndChange = onEndChange,
                    onMarkerAdjust = onMarkerAdjust,
                    onStartAdjust = onStartAdjust,
                    onHandleDragStart = onHandleDragStart,
                    onHandleDragFinish = onHandleDragFinish,
                )
            }
            WaveformLoadState.Failed -> {
                SeekFallback(
                    durationMs = durationMs,
                    positionMs = positionMs,
                    onSeek = onSeek,
                )
                Text(
                    text = "파형을 만들 수 없어요. 탐색 바로 계속할 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WaveformSkeleton(modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(12.dp)),
    )
}

@Composable
private fun SeekFallback(
    durationMs: Long,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sliderValue = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Slider(
        value = sliderValue,
        enabled = durationMs > 0L,
        onValueChange = { fraction -> onSeek((fraction * durationMs).toLong()) },
        modifier = modifier.fillMaxWidth(),
    )
}
