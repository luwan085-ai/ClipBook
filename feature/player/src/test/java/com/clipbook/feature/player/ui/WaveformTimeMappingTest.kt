package com.clipbook.feature.player.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WaveformTimeMappingTest {
    private val rangeStartMs = 0L
    private val durationMs = 60_000L
    private val width = 600f

    @Test
    fun timeToX_mapsStartMiddleAndEnd() {
        assertEquals(0f, WaveformTimeMapping.timeToX(0L, rangeStartMs, durationMs, width), 0.01f)
        assertEquals(300f, WaveformTimeMapping.timeToX(30_000L, rangeStartMs, durationMs, width), 0.01f)
        assertEquals(600f, WaveformTimeMapping.timeToX(60_000L, rangeStartMs, durationMs, width), 0.01f)
    }

    @Test
    fun xToTime_mapsStartMiddleAndEnd() {
        assertEquals(0L, WaveformTimeMapping.xToTime(0f, width, rangeStartMs, durationMs, durationMs))
        assertEquals(30_000L, WaveformTimeMapping.xToTime(300f, width, rangeStartMs, durationMs, durationMs))
        assertEquals(60_000L, WaveformTimeMapping.xToTime(600f, width, rangeStartMs, durationMs, durationMs))
    }

    @Test
    fun xToTime_clampsOutsideRange() {
        assertEquals(0L, WaveformTimeMapping.xToTime(-50f, width, rangeStartMs, durationMs, durationMs))
        assertEquals(60_000L, WaveformTimeMapping.xToTime(700f, width, rangeStartMs, durationMs, durationMs))
    }

    @Test
    fun mapping_isStableForDifferentWidths() {
        val timeMs = 15_000L
        val narrowWidth = 300f
        val wideWidth = 900f
        val narrowX = WaveformTimeMapping.timeToX(timeMs, rangeStartMs, durationMs, narrowWidth)
        val wideX = WaveformTimeMapping.timeToX(timeMs, rangeStartMs, durationMs, wideWidth)
        assertEquals(
            timeMs,
            WaveformTimeMapping.xToTime(narrowX, narrowWidth, rangeStartMs, durationMs, durationMs),
        )
        assertEquals(
            timeMs,
            WaveformTimeMapping.xToTime(wideX, wideWidth, rangeStartMs, durationMs, durationMs),
        )
    }
}
