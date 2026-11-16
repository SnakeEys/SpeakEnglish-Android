package com.english.app.domain.library

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** 「内容日」：本地时间 09:30 之前属于前一天，09:30 之后属于当天。 */
object FetchWindow {
    const val REFRESH_HOUR = 9
    const val REFRESH_MINUTE = 30

    private val REFRESH_TIME = LocalTime.of(REFRESH_HOUR, REFRESH_MINUTE)

    fun contentDay(nowMillis: Long, zone: ZoneId): Long {
        val dateTime = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val day = dateTime.toLocalDate().toEpochDay()
        return if (dateTime.toLocalTime() < REFRESH_TIME) day - 1 else day
    }
}
