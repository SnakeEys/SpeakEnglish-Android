package com.english.app.domain.mine

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class PracticeHeatmapMode { NONE, RECORDED_ONLY, COMPLETED_ONLY, MIXED }

data class PracticeHeatmapCell(
    val date: LocalDate?,
    val recordedCount: Int,
    val recordedLevel: Int,
    val completedCount: Int,
    val completedLevel: Int,
    val mode: PracticeHeatmapMode,
)

object PracticeIntensity {
    fun recordedLevelFor(count: Int): Int = when {
        count <= 0 -> 0
        count <= 20 -> 1
        count <= 50 -> 2
        count <= 90 -> 3
        else -> 4
    }

    fun completedLevelFor(count: Int): Int = when {
        count <= 0 -> 0
        count <= 2 -> 1
        count <= 4 -> 2
        count <= 6 -> 3
        else -> 4
    }

    fun modeFor(recordedCount: Int, completedCount: Int): PracticeHeatmapMode = when {
        recordedCount > 0 && completedCount > 0 -> PracticeHeatmapMode.MIXED
        recordedCount > 0 -> PracticeHeatmapMode.RECORDED_ONLY
        completedCount > 0 -> PracticeHeatmapMode.COMPLETED_ONLY
        else -> PracticeHeatmapMode.NONE
    }

    fun recordedCountsForMonth(
        events: List<PracticeEvent>,
        month: YearMonth,
        zone: ZoneId,
    ): Map<LocalDate, Int> =
        countsForMonth(events, PracticeEventType.SEGMENT_RECORDED, month, zone)

    fun completedCountsForMonth(
        events: List<PracticeEvent>,
        month: YearMonth,
        zone: ZoneId,
    ): Map<LocalDate, Int> =
        countsForMonth(events, PracticeEventType.ARTICLE_COMPLETED, month, zone)

    fun cellsForMonth(
        month: YearMonth,
        recordedCounts: Map<LocalDate, Int>,
        completedCounts: Map<LocalDate, Int>,
    ): List<PracticeHeatmapCell> {
        val cells = ArrayList<PracticeHeatmapCell>(42)
        repeat(month.atDay(1).dayOfWeek.value - 1) {
            cells += PracticeHeatmapCell(
                date = null,
                recordedCount = 0,
                recordedLevel = 0,
                completedCount = 0,
                completedLevel = 0,
                mode = PracticeHeatmapMode.NONE,
            )
        }
        for (day in 1..month.lengthOfMonth()) {
            val date = month.atDay(day)
            val recorded = recordedCounts[date] ?: 0
            val completed = completedCounts[date] ?: 0
            cells += PracticeHeatmapCell(
                date = date,
                recordedCount = recorded,
                recordedLevel = recordedLevelFor(recorded),
                completedCount = completed,
                completedLevel = completedLevelFor(completed),
                mode = modeFor(recorded, completed),
            )
        }
        return cells
    }

    private fun countsForMonth(
        events: List<PracticeEvent>,
        type: PracticeEventType,
        month: YearMonth,
        zone: ZoneId,
    ): Map<LocalDate, Int> = events.asSequence()
        .filter { it.type == type }
        .map { Instant.ofEpochMilli(it.occurredAtMs).atZone(zone).toLocalDate() }
        .filter { YearMonth.from(it) == month }
        .groupingBy { it }
        .eachCount()
}
