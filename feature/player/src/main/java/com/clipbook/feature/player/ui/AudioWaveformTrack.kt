package com.clipbook.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.clipbook.core.util.formatPlaybackTime
import com.clipbook.feature.player.waveform.WaveformData
import kotlin.math.abs

private enum class AbDragTarget {
    Start,
    End,
    Seek,
}

@Composable
fun AudioWaveformTrack(
    waveform: WaveformData,
    positionMs: Long,
    startMs: Long?,
    endMs: Long?,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    visibleStartMs: Long? = null,
    visibleEndMs: Long? = null,
    enableAbHandles: Boolean = false,
    onSegmentChange: ((startMs: Long, endMs: Long, previewMs: Long) -> Unit)? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val unplayed = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val played = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    val segmentTint = secondary.copy(alpha = 0.22f)
    val mono = FontFamily.Monospace
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 28.dp.toPx() }

    val rangeStart = visibleStartMs ?: 0L
    val rangeEnd = visibleEndMs ?: waveform.durationMs
    val rangeDurationMs = (rangeEnd - rangeStart).coerceAtLeast(1L)

    var dragTarget by remember { mutableStateOf<AbDragTarget?>(null) }
    var draggingStartMs by remember { mutableStateOf<Long?>(null) }
    var draggingEndMs by remember { mutableStateOf<Long?>(null) }

    val displayStartMs = draggingStartMs ?: startMs
    val displayEndMs = draggingEndMs ?: endMs
    val handlesActive = enableAbHandles && startMs != null && endMs != null && onSegmentChange != null

    Column(modifier = modifier.fillMaxWidth()) {
        if (dragTarget != null && (draggingStartMs != null || draggingEndMs != null)) {
            Text(
                text = buildString {
                    displayStartMs?.let { append("A ${formatPlaybackTime(it)}") }
                    if (displayStartMs != null && displayEndMs != null) append("  ·  ")
                    displayEndMs?.let { append("B ${formatPlaybackTime(it)}") }
                },
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = mono),
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
        ) {
            if (handlesActive && displayStartMs != null) {
                AbHandleSemanticsOverlay(
                    timeMs = displayStartMs,
                    rangeStartMs = rangeStart,
                    rangeDurationMs = rangeDurationMs,
                    label = "A 시작점",
                    onAdjust = { deltaMs ->
                        val end = endMs ?: return@AbHandleSemanticsOverlay
                        val newStart = AbMarkerConstraints.clampStart(
                            proposedStartMs = displayStartMs + deltaMs,
                            endMs = end,
                            durationMs = waveform.durationMs,
                        )
                        onSegmentChange?.invoke(newStart, end, newStart)
                    },
                )
            }
            if (handlesActive && displayEndMs != null) {
                AbHandleSemanticsOverlay(
                    timeMs = displayEndMs,
                    rangeStartMs = rangeStart,
                    rangeDurationMs = rangeDurationMs,
                    label = "B 종료점",
                    onAdjust = { deltaMs ->
                        val start = startMs ?: return@AbHandleSemanticsOverlay
                        val newEnd = AbMarkerConstraints.clampEnd(
                            startMs = start,
                            proposedEndMs = displayEndMs + deltaMs,
                            durationMs = waveform.durationMs,
                        )
                        onSegmentChange?.invoke(start, newEnd, newEnd)
                    },
                )
            }

            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(
                        waveform.audioSourceId,
                        rangeStart,
                        rangeEnd,
                        startMs,
                        endMs,
                        handlesActive,
                    ) {
                        detectTapGestures { offset ->
                            if (handlesActive) {
                                val target = hitTestHandle(
                                    x = offset.x,
                                    width = size.width,
                                    startMs = displayStartMs,
                                    endMs = displayEndMs,
                                    rangeStart = rangeStart,
                                    rangeDurationMs = rangeDurationMs,
                                    hitRadiusPx = handleHitRadiusPx,
                                )
                                if (target != AbDragTarget.Seek) return@detectTapGestures
                            }
                            onSeek(
                                xToTime(
                                    x = offset.x,
                                    width = size.width,
                                    rangeStartMs = rangeStart,
                                    rangeDurationMs = rangeDurationMs,
                                    maxDurationMs = waveform.durationMs,
                                ),
                            )
                        }
                    }
                    .pointerInput(
                        waveform.audioSourceId,
                        rangeStart,
                        rangeEnd,
                        startMs,
                        endMs,
                        handlesActive,
                    ) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragTarget = if (handlesActive) {
                                    hitTestHandle(
                                        x = offset.x,
                                        width = size.width,
                                        startMs = displayStartMs,
                                        endMs = displayEndMs,
                                        rangeStart = rangeStart,
                                        rangeDurationMs = rangeDurationMs,
                                        hitRadiusPx = handleHitRadiusPx,
                                    )
                                } else {
                                    AbDragTarget.Seek
                                }
                                when (dragTarget) {
                                    AbDragTarget.Start -> draggingStartMs = startMs
                                    AbDragTarget.End -> draggingEndMs = endMs
                                    else -> Unit
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val timeMs = xToTime(
                                    x = change.position.x,
                                    width = size.width,
                                    rangeStartMs = rangeStart,
                                    rangeDurationMs = rangeDurationMs,
                                    maxDurationMs = waveform.durationMs,
                                )
                                when (dragTarget) {
                                    AbDragTarget.Start -> {
                                        val end = endMs ?: return@detectDragGestures
                                        draggingStartMs = AbMarkerConstraints.clampStart(
                                            proposedStartMs = timeMs,
                                            endMs = end,
                                            durationMs = waveform.durationMs,
                                        )
                                    }
                                    AbDragTarget.End -> {
                                        val start = startMs ?: return@detectDragGestures
                                        draggingEndMs = AbMarkerConstraints.clampEnd(
                                            startMs = start,
                                            proposedEndMs = timeMs,
                                            durationMs = waveform.durationMs,
                                        )
                                    }
                                    AbDragTarget.Seek, null -> onSeek(timeMs)
                                }
                            },
                            onDragEnd = {
                                when (dragTarget) {
                                    AbDragTarget.Start -> {
                                        val end = endMs ?: return@detectDragGestures
                                        val finalStart = draggingStartMs ?: startMs ?: return@detectDragGestures
                                        onSegmentChange?.invoke(finalStart, end, finalStart)
                                    }
                                    AbDragTarget.End -> {
                                        val start = startMs ?: return@detectDragGestures
                                        val finalEnd = draggingEndMs ?: endMs ?: return@detectDragGestures
                                        onSegmentChange?.invoke(start, finalEnd, finalEnd)
                                    }
                                    else -> Unit
                                }
                                dragTarget = null
                                draggingStartMs = null
                                draggingEndMs = null
                            },
                            onDragCancel = {
                                dragTarget = null
                                draggingStartMs = null
                                draggingEndMs = null
                            },
                        )
                    },
            ) {
                val startX = displayStartMs?.let { timeToX(it, rangeStart, rangeDurationMs, size.width) }
                val endX = displayEndMs?.let { timeToX(it, rangeStart, rangeDurationMs, size.width) }
                if (startX != null && endX != null && endX > startX) {
                    drawRect(
                        color = segmentTint,
                        topLeft = Offset(startX, 0f),
                        size = Size(endX - startX, size.height),
                    )
                }

                val barCount = waveform.sampleCount
                val barWidth = size.width / (barCount * 1.6f).coerceAtLeast(1f)
                val centerY = size.height / 2f

                for (index in 0 until barCount) {
                    val bucketStartMs = waveform.durationMs * index / barCount
                    val bucketEndMs = waveform.durationMs * (index + 1) / barCount
                    if (bucketEndMs < rangeStart || bucketStartMs > rangeEnd) continue

                    val x = ((bucketStartMs - rangeStart).toFloat() / rangeDurationMs) * size.width
                    val amplitude = waveform.amplitudes[index].coerceIn(0f, 1f)
                    val barHeight = size.height * amplitude * 0.82f
                    val bucketCenterMs = (bucketStartMs + bucketEndMs) / 2
                    val inSegment = displayStartMs != null &&
                        displayEndMs != null &&
                        bucketCenterMs in displayStartMs..displayEndMs
                    val isPlayed = bucketCenterMs <= positionMs
                    val color = when {
                        inSegment -> secondary
                        isPlayed -> played
                        else -> unplayed
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(barWidth.coerceAtLeast(2f), barHeight.coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }

                val playheadX = timeToX(positionMs, rangeStart, rangeDurationMs, size.width)
                drawLine(
                    color = primary,
                    start = Offset(playheadX, 0f),
                    end = Offset(playheadX, size.height),
                    strokeWidth = 3f,
                )

                if (startX != null) {
                    drawAbHandle(startX, size.height, secondary, isStart = true)
                }
                if (endX != null) {
                    drawAbHandle(endX, size.height, secondary, isStart = false)
                }
            }
        }
    }
}

@Composable
private fun AbHandleSemanticsOverlay(
    timeMs: Long,
    rangeStartMs: Long,
    rangeDurationMs: Long,
    label: String,
    onAdjust: (Long) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
    ) {
        val fraction = ((timeMs - rangeStartMs).toFloat() / rangeDurationMs.toFloat()).coerceIn(0f, 1f)
        val xOffset = maxWidth * fraction - 24.dp
        Box(
            modifier = Modifier
                .offset(x = xOffset)
                .width(48.dp)
                .fillMaxHeight()
                .semantics {
                    contentDescription = "$label ${formatPlaybackTime(timeMs)}"
                    customActions = listOf(
                        CustomAccessibilityAction("100ms 앞") {
                            onAdjust(-100L)
                            true
                        },
                        CustomAccessibilityAction("100ms 뒤") {
                            onAdjust(100L)
                            true
                        },
                        CustomAccessibilityAction("500ms 앞") {
                            onAdjust(-500L)
                            true
                        },
                        CustomAccessibilityAction("500ms 뒤") {
                            onAdjust(500L)
                            true
                        },
                    )
                },
        )
    }
}

private fun hitTestHandle(
    x: Float,
    width: Float,
    startMs: Long?,
    endMs: Long?,
    rangeStart: Long,
    rangeDurationMs: Long,
    hitRadiusPx: Float,
): AbDragTarget {
    val startX = startMs?.let { timeToX(it, rangeStart, rangeDurationMs, width) }
    val endX = endMs?.let { timeToX(it, rangeStart, rangeDurationMs, width) }
    val nearStart = startX != null && abs(x - startX) <= hitRadiusPx
    val nearEnd = endX != null && abs(x - endX) <= hitRadiusPx
    return when {
        nearStart && !nearEnd -> AbDragTarget.Start
        nearEnd && !nearStart -> AbDragTarget.End
        nearStart && nearEnd -> if (abs(x - startX!!) <= abs(x - endX!!)) AbDragTarget.Start else AbDragTarget.End
        else -> AbDragTarget.Seek
    }
}

private fun timeToX(
    timeMs: Long,
    rangeStartMs: Long,
    rangeDurationMs: Long,
    width: Float,
): Float {
    return ((timeMs - rangeStartMs).toFloat() / rangeDurationMs.toFloat()) * width
}

private fun xToTime(
    x: Float,
    width: Float,
    rangeStartMs: Long,
    rangeDurationMs: Long,
    maxDurationMs: Long,
): Long {
    val fraction = (x / width).coerceIn(0f, 1f)
    return (rangeStartMs + (fraction * rangeDurationMs).toLong()).coerceIn(0L, maxDurationMs)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAbHandle(
    x: Float,
    height: Float,
    color: Color,
    isStart: Boolean,
) {
    val handleWidth = 14f
    val handleHeight = height * 0.62f
    val top = (height - handleHeight) / 2f
    val left = if (isStart) x else x - handleWidth
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(handleWidth, handleHeight),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(x, top + 8f),
        end = Offset(x, top + handleHeight - 8f),
        strokeWidth = 2f,
    )
}
