package com.clipbook.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    onSegmentChange: ((startMs: Long, endMs: Long) -> Unit)? = null,
    onStartChange: ((startMs: Long) -> Unit)? = null,
    onEndChange: ((endMs: Long) -> Unit)? = null,
    onMarkerAdjust: ((startMs: Long, endMs: Long, previewMs: Long) -> Unit)? = null,
    onStartAdjust: ((startMs: Long, previewMs: Long) -> Unit)? = null,
    onHandleDragStart: (() -> Unit)? = null,
    onHandleDragFinish: ((previewMs: Long, committed: Boolean) -> Unit)? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val unplayed = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val played = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    val segmentTint = secondary.copy(alpha = 0.22f)
    val mono = FontFamily.Monospace
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 24.dp.toPx() }

    val rangeStart = visibleStartMs ?: 0L
    val rangeEnd = visibleEndMs ?: waveform.durationMs
    val rangeDurationMs = (rangeEnd - rangeStart).coerceAtLeast(1L)

    var dragTarget by remember { mutableStateOf<AbDragTarget?>(null) }
    var draggingStartMs by remember { mutableStateOf<Long?>(null) }
    var draggingEndMs by remember { mutableStateOf<Long?>(null) }
    var lastTouchedHandle by remember { mutableStateOf<AbDragTarget?>(null) }

    val displayStartMs = draggingStartMs ?: startMs
    val displayEndMs = draggingEndMs ?: endMs
    val hasMarkerCallbacks = onSegmentChange != null || onStartChange != null || onEndChange != null
    val handlesActive = enableAbHandles && hasMarkerCallbacks && (startMs != null || endMs != null)
    val activeHandle = dragTarget?.takeIf { it != AbDragTarget.Seek }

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
                        val end = endMs ?: waveform.durationMs
                        val newStart = AbMarkerConstraints.clampStart(
                            proposedStartMs = displayStartMs + deltaMs,
                            endMs = end,
                            durationMs = waveform.durationMs,
                        )
                        val preview = AbMarkerConstraints.previewMsAfterStartDrag(newStart)
                        if (endMs != null) {
                            onMarkerAdjust?.invoke(newStart, endMs, preview)
                                ?: onSegmentChange?.invoke(newStart, endMs)
                        } else {
                            onStartAdjust?.invoke(newStart, preview)
                                ?: onStartChange?.invoke(newStart)
                        }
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
                        val start = startMs ?: 0L
                        val newEnd = AbMarkerConstraints.clampEnd(
                            startMs = start,
                            proposedEndMs = displayEndMs + deltaMs,
                            durationMs = waveform.durationMs,
                        )
                        val preview = AbMarkerConstraints.previewMsAfterEndDrag(start, newEnd)
                        if (startMs != null) {
                            onMarkerAdjust?.invoke(startMs, newEnd, preview)
                                ?: onSegmentChange?.invoke(startMs, newEnd)
                        } else {
                            onEndChange?.invoke(newEnd)
                        }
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
                        lastTouchedHandle,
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
                                    lastTouchedHandle = lastTouchedHandle,
                                )
                                if (target != AbDragTarget.Seek) return@detectTapGestures
                            }
                            onSeek(
                                WaveformTimeMapping.xToTime(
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
                        lastTouchedHandle,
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
                                        lastTouchedHandle = lastTouchedHandle,
                                    ).also { target ->
                                        if (target == AbDragTarget.Start || target == AbDragTarget.End) {
                                            lastTouchedHandle = target
                                            onHandleDragStart?.invoke()
                                        }
                                    }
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
                                val timeMs = WaveformTimeMapping.xToTime(
                                    x = change.position.x,
                                    width = size.width,
                                    rangeStartMs = rangeStart,
                                    rangeDurationMs = rangeDurationMs,
                                    maxDurationMs = waveform.durationMs,
                                )
                                when (dragTarget) {
                                    AbDragTarget.Start -> {
                                        val endForClamp = endMs ?: waveform.durationMs
                                        draggingStartMs = AbMarkerConstraints.clampStart(
                                            proposedStartMs = timeMs,
                                            endMs = endForClamp,
                                            durationMs = waveform.durationMs,
                                        )
                                    }
                                    AbDragTarget.End -> {
                                        val startForClamp = startMs ?: 0L
                                        draggingEndMs = AbMarkerConstraints.clampEnd(
                                            startMs = startForClamp,
                                            proposedEndMs = timeMs,
                                            durationMs = waveform.durationMs,
                                        )
                                    }
                                    AbDragTarget.Seek, null -> onSeek(timeMs)
                                }
                            },
                            onDragEnd = {
                                val wasHandleDrag = dragTarget == AbDragTarget.Start || dragTarget == AbDragTarget.End
                                var previewMs = 0L
                                when (dragTarget) {
                                    AbDragTarget.Start -> {
                                        val finalStart = draggingStartMs ?: startMs ?: return@detectDragGestures
                                        previewMs = AbMarkerConstraints.previewMsAfterStartDrag(finalStart)
                                        val end = endMs
                                        if (end != null) {
                                            onSegmentChange?.invoke(finalStart, end)
                                        } else {
                                            onStartChange?.invoke(finalStart)
                                        }
                                    }
                                    AbDragTarget.End -> {
                                        val finalEnd = draggingEndMs ?: endMs ?: return@detectDragGestures
                                        val start = startMs ?: 0L
                                        previewMs = AbMarkerConstraints.previewMsAfterEndDrag(start, finalEnd)
                                        if (startMs != null) {
                                            onSegmentChange?.invoke(startMs, finalEnd)
                                        } else {
                                            onEndChange?.invoke(finalEnd)
                                        }
                                    }
                                    else -> Unit
                                }
                                dragTarget = null
                                draggingStartMs = null
                                draggingEndMs = null
                                if (wasHandleDrag) {
                                    onHandleDragFinish?.invoke(previewMs, committed = true)
                                }
                            },
                            onDragCancel = {
                                val wasHandleDrag = dragTarget == AbDragTarget.Start || dragTarget == AbDragTarget.End
                                dragTarget = null
                                draggingStartMs = null
                                draggingEndMs = null
                                if (wasHandleDrag) {
                                    onHandleDragFinish?.invoke(previewMs = 0L, committed = false)
                                }
                            },
                        )
                    },
            ) {
                val startX = displayStartMs?.let {
                    WaveformTimeMapping.timeToX(it, rangeStart, rangeDurationMs, size.width)
                }
                val endX = displayEndMs?.let {
                    WaveformTimeMapping.timeToX(it, rangeStart, rangeDurationMs, size.width)
                }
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

                    val x = WaveformTimeMapping.timeToX(bucketStartMs, rangeStart, rangeDurationMs, size.width)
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

                val playheadX = WaveformTimeMapping.timeToX(positionMs, rangeStart, rangeDurationMs, size.width)
                drawLine(
                    color = primary,
                    start = Offset(playheadX, 0f),
                    end = Offset(playheadX, size.height),
                    strokeWidth = 3f,
                )

                if (startX != null && activeHandle != AbDragTarget.Start) {
                    drawAbHandle(
                        x = startX,
                        height = size.height,
                        color = secondary,
                        isStart = true,
                        isActive = false,
                    )
                }
                if (endX != null && activeHandle != AbDragTarget.End) {
                    drawAbHandle(
                        x = endX,
                        height = size.height,
                        color = secondary,
                        isStart = false,
                        isActive = false,
                    )
                }
                if (startX != null && activeHandle == AbDragTarget.Start) {
                    drawAbHandle(
                        x = startX,
                        height = size.height,
                        color = secondary,
                        isStart = true,
                        isActive = true,
                    )
                }
                if (endX != null && activeHandle == AbDragTarget.End) {
                    drawAbHandle(
                        x = endX,
                        height = size.height,
                        color = secondary,
                        isStart = false,
                        isActive = true,
                    )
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
                    contentDescription = "$label, ${formatPlaybackTime(timeMs)}"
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
    lastTouchedHandle: AbDragTarget?,
): AbDragTarget {
    val startX = startMs?.let { WaveformTimeMapping.timeToX(it, rangeStart, rangeDurationMs, width) }
    val endX = endMs?.let { WaveformTimeMapping.timeToX(it, rangeStart, rangeDurationMs, width) }
    val startDistance = startX?.let { abs(x - it) }
    val endDistance = endX?.let { abs(x - it) }
    val nearStart = startDistance != null && startDistance <= hitRadiusPx
    val nearEnd = endDistance != null && endDistance <= hitRadiusPx
    return when {
        nearStart && !nearEnd -> AbDragTarget.Start
        nearEnd && !nearStart -> AbDragTarget.End
        nearStart && nearEnd -> {
            when {
                startDistance!! < endDistance!! -> AbDragTarget.Start
                endDistance < startDistance -> AbDragTarget.End
                lastTouchedHandle == AbDragTarget.End -> AbDragTarget.End
                else -> AbDragTarget.Start
            }
        }
        else -> AbDragTarget.Seek
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAbHandle(
    x: Float,
    height: Float,
    color: Color,
    isStart: Boolean,
    isActive: Boolean,
) {
    val handleWidth = if (isActive) 18f else 14f
    val handleHeight = height * if (isActive) 0.72f else 0.62f
    val top = (height - handleHeight) / 2f
    val left = if (isStart) x else x - handleWidth
    val handleColor = if (isActive) color.copy(alpha = 1f) else color.copy(alpha = 0.92f)
    drawRoundRect(
        color = handleColor,
        topLeft = Offset(left, top),
        size = Size(handleWidth, handleHeight),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawLine(
        color = Color.White.copy(alpha = if (isActive) 1f else 0.9f),
        start = Offset(x, top + 8f),
        end = Offset(x, top + handleHeight - 8f),
        strokeWidth = if (isActive) 2.5f else 2f,
    )
}
