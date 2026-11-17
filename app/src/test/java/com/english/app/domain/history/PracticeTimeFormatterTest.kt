package com.english.app.domain.history

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeTimeFormatterTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun format_zero_asiaShanghai_returnsExpected() {
        assertEquals("01/01/1970 08:00", PracticeTimeFormatter.format(0L, shanghai))
    }

    @Test
    fun format_1750000000000_matchesHandCalculation() {
        assertEquals("06/15/2025 23:06", PracticeTimeFormatter.format(1750000000000L, shanghai))
    }

    @Test
    fun format_monthBoundary() {
        assertEquals("02/28/2025 23:59", PracticeTimeFormatter.format(1740758340000L, shanghai))
    }

    @Test
    fun format_yearBoundary() {
        assertEquals("12/31/2025 23:59", PracticeTimeFormatter.format(1767196740000L, shanghai))
    }

    @Test
    fun format_always16Chars() {
        listOf(0L, 1750000000000L, 1767196740000L).forEach { millis ->
            assertEquals(16, PracticeTimeFormatter.format(millis, shanghai).length)
        }
    }
}
