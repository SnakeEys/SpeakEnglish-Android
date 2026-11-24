package com.english.app.domain.mine

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class PracticeHeatmapCell(
    val date: LocalDate?,
    val count: Int,
    val level: Int,
)

object PracticeIntensity {
    fun levelFor(count: Int): Int = when {
        count <= 0 -> 0
        count <= 2 -> 1
        count <= 5 -> 2
        count <= 9 -> 3
        else -> 4
    }

    fun countsForMonth(
        events: List<PracticeEvent>,
        month: YearMonth,
        zone: ZoneId,
    ): Map<LocalDate, Int> = events.asSequence()
        .filter { it.type == PracticeEventType.SEGMENT_RECORDED }
        .map { Instant.ofEpochMilli(it.occurredAtMs).atZone(zone).toLocalDate() }
        .filter { YearMonth.from(it) == month }
        .groupingBy { it }
        .eachCount()

    fun cellsForMonth(
        month: YearMonth,
        counts: Map<LocalDate, Int>,
    ): List<PracticeHeatmapCell> {
        val cells = ArrayList<PracticeHeatmapCell>(42)
        repeat(month.atDay(1).dayOfWeek.value - 1) {
            cells += PracticeHeatmapCell(date = null, count = 0, level = 0)
        }
        for (day in 1..month.lengthOfMonth()) {
            val date = month.atDay(day)
            val count = counts[date] ?: 0
            cells += PracticeHeatmapCell(date, count, levelFor(count))
        }
        return cells
    }
}
