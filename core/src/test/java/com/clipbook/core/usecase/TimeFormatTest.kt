package com.clipbook.core.usecase

import com.clipbook.core.util.formatPlaybackTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:00", formatPlaybackTime(0))
        assertEquals("0:05", formatPlaybackTime(5_000))
        assertEquals("1:05", formatPlaybackTime(65_000))
    }

    @Test
    fun clampsNegativeValues() {
        assertEquals("0:00", formatPlaybackTime(-1_000))
    }
}
