package com.ahadu.player

import com.ahadu.player.util.formatRemaining
import com.ahadu.player.util.formatSpeed
import com.ahadu.player.util.formatTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun `formats short durations as m ss`() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:59", formatTime(59_999))
        assertEquals("1:00", formatTime(60_000))
        assertEquals("12:34", formatTime(754_000))
    }

    @Test
    fun `formats long durations with hours`() {
        assertEquals("1:00:00", formatTime(3_600_000))
        assertEquals("2:05:09", formatTime(7_509_000))
    }

    @Test
    fun `negative values mean unknown`() {
        assertEquals("--:--", formatTime(-1))
        assertEquals("--:--", formatTime(Long.MIN_VALUE))
    }

    @Test
    fun `remaining time is prefixed with a minus and never negative`() {
        assertEquals("-0:30", formatRemaining(30_000, 60_000))
        assertEquals("-0:00", formatRemaining(90_000, 60_000))
    }

    @Test
    fun `speeds round-trip through their labels`() {
        assertEquals("1×", formatSpeed(1f))
        assertEquals("1.5×", formatSpeed(1.5f))
        assertEquals("0.25×", formatSpeed(0.25f))
        assertEquals("1.37×", formatSpeed(1.37f))
    }
}
