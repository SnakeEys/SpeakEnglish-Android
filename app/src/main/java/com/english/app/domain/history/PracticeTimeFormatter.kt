package com.english.app.domain.history

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PracticeTimeFormatter {
    private val FORMATTER = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm", Locale.US)

    fun format(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        FORMATTER.withZone(zone).format(Instant.ofEpochMilli(millis))
}
