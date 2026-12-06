package com.english.app.domain.mine

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import java.time.Instant
import java.time.LocalDate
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
        count <= 10 -> 1
        count <= 20 -> 2
        count <= 30 -> 3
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

    fun recordedCountsForDays(
        events: List<PracticeEvent>,
        days: List<LocalDate>,
        zone: ZoneId,
    ): Map<LocalDate, Int> =
        countsForDays(events, PracticeEventType.SEGMENT_RECORDED, days.toSet(), zone)

    fun completedCountsForDays(
        events: List<PracticeEvent>,
        days: List<LocalDate>,
        zone: ZoneId,
    ): Map<LocalDate, Int> =
        countsForDays(events, PracticeEventType.ARTICLE_COMPLETED, days.toSet(), zone)

    fun cellsForDays(
        days: List<LocalDate>,
        recordedCounts: Map<LocalDate, Int>,
        completedCounts: Map<LocalDate, Int>,
    ): List<PracticeHeatmapCell> {
        val cells = ArrayList<PracticeHeatmapCell>(days.size)
        for (date in days) {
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

    private fun countsForDays(
        events: List<PracticeEvent>,
        type: PracticeEventType,
        days: Set<LocalDate>,
        zone: ZoneId,
    ): Map<LocalDate, Int> = events.asSequence()
        .filter { it.type == type }
        .map { Instant.ofEpochMilli(it.occurredAtMs).atZone(zone).toLocalDate() }
        .filter { it in days }
        .groupingBy { it }
        .eachCount()
}
