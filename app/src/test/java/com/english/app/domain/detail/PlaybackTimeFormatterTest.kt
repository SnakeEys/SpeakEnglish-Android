package com.english.app.domain.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTimeFormatterTest {

    @Test
    fun format_underOneHour_usesMinutesAndSeconds() {
        assertEquals("00:00", PlaybackTimeFormatter.format(0L))
        assertEquals("00:59", PlaybackTimeFormatter.format(59_999L))
        assertEquals("01:23", PlaybackTimeFormatter.format(83_000L))
        assertEquals("04:56", PlaybackTimeFormatter.format(296_000L))
        assertEquals("59:59", PlaybackTimeFormatter.format(3_599_999L))
    }

    @Test
    fun format_oneHourOrMore_usesHours() {
        assertEquals("01:00:00", PlaybackTimeFormatter.format(3_600_000L))
        assertEquals("01:03:00", PlaybackTimeFormatter.format(3_780_000L))
    }

    @Test
    fun format_negative_clampsToZero() {
        assertEquals("00:00", PlaybackTimeFormatter.format(-5_000L))
    }
}
