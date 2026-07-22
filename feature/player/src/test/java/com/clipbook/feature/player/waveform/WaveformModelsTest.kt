package com.clipbook.feature.player.waveform

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformModelsTest {
    @Test
    fun normalizePeaks_scalesToZeroOne() {
        val input = floatArrayOf(0f, 2f, 4f, 1f)
        val normalized = normalizePeaks(input)
        assertArrayEquals(floatArrayOf(0f, 0.5f, 1f, 0.25f), normalized, 0.001f)
    }

    @Test
    fun computeWaveformSampleCount_scalesWithDuration() {
        assertTrue(computeWaveformSampleCount(30_000L) <= computeWaveformSampleCount(3_600_000L))
    }
}
