package com.english.app.domain.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FetchWindowTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2026, 11, 16)
    private val dayEpoch = day.toEpochDay()

    @Test
    fun contentDay_beforeNineThirty_belongsToPreviousDay() {
        assertEquals(dayEpoch - 1, contentDayAt(LocalTime.of(9, 29, 59)))
    }

    @Test
    fun contentDay_atNineThirty_belongsToSameDay() {
        assertEquals(dayEpoch, contentDayAt(LocalTime.of(9, 30, 0)))
    }

    @Test
    fun contentDay_acrossMonthBoundary() {
        val firstOfMonth = LocalDate.of(2026, 12, 1)
        val millis = firstOfMonth.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()

        assertEquals(
            LocalDate.of(2026, 11, 30).toEpochDay(),
            FetchWindow.contentDay(millis, zone),
        )
    }

    @Test
    fun contentDay_acrossYearBoundary() {
        val newYear = LocalDate.of(2027, 1, 1)
        val millis = newYear.atTime(LocalTime.of(0, 5)).atZone(zone).toInstant().toEpochMilli()

        assertEquals(
            LocalDate.of(2026, 12, 31).toEpochDay(),
            FetchWindow.contentDay(millis, zone),
        )
    }

    private fun contentDayAt(time: LocalTime): Long {
        val millis = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
        return FetchWindow.contentDay(millis, zone)
    }
}
