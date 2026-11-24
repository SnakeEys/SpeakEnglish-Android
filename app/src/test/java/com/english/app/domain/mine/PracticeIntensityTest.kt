package com.english.app.domain.mine

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class PracticeIntensityTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun recordedLevelFor_zeroAndThresholds() {
        assertEquals(0, PracticeIntensity.recordedLevelFor(0))
        assertEquals(1, PracticeIntensity.recordedLevelFor(1))
        assertEquals(1, PracticeIntensity.recordedLevelFor(20))
        assertEquals(2, PracticeIntensity.recordedLevelFor(21))
        assertEquals(2, PracticeIntensity.recordedLevelFor(50))
        assertEquals(3, PracticeIntensity.recordedLevelFor(51))
        assertEquals(3, PracticeIntensity.recordedLevelFor(90))
        assertEquals(4, PracticeIntensity.recordedLevelFor(91))
        assertEquals(4, PracticeIntensity.recordedLevelFor(999))
    }

    @Test
    fun completedLevelFor_zeroAndThresholds() {
        assertEquals(0, PracticeIntensity.completedLevelFor(0))
        assertEquals(1, PracticeIntensity.completedLevelFor(1))
        assertEquals(1, PracticeIntensity.completedLevelFor(2))
        assertEquals(2, PracticeIntensity.completedLevelFor(3))
        assertEquals(2, PracticeIntensity.completedLevelFor(4))
        assertEquals(3, PracticeIntensity.completedLevelFor(5))
        assertEquals(3, PracticeIntensity.completedLevelFor(6))
        assertEquals(4, PracticeIntensity.completedLevelFor(7))
        assertEquals(4, PracticeIntensity.completedLevelFor(99))
    }

    @Test
    fun modeFor_coversFourStates() {
        assertEquals(
            PracticeHeatmapMode.NONE,
            PracticeIntensity.modeFor(recordedCount = 0, completedCount = 0),
        )
        assertEquals(
            PracticeHeatmapMode.RECORDED_ONLY,
            PracticeIntensity.modeFor(recordedCount = 1, completedCount = 0),
        )
        assertEquals(
            PracticeHeatmapMode.COMPLETED_ONLY,
            PracticeIntensity.modeFor(recordedCount = 0, completedCount = 1),
        )
        assertEquals(
            PracticeHeatmapMode.MIXED,
            PracticeIntensity.modeFor(recordedCount = 1, completedCount = 1),
        )
    }

    @Test
    fun recordedCountsForMonth_countsOnlySegmentRecorded() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 10, 9, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 10, 0)),
            eventAt(
                LocalDateTime.of(2026, 11, 10, 11, 0),
                PracticeEventType.ARTICLE_COMPLETED,
            ),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 10) to 2),
            PracticeIntensity.recordedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun recordedCountsForMonth_excludesEventsOutsideMonth() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 10, 31, 23, 59)),
            eventAt(LocalDateTime.of(2026, 11, 1, 0, 0)),
            eventAt(LocalDateTime.of(2026, 11, 30, 23, 59)),
            eventAt(LocalDateTime.of(2026, 12, 1, 0, 0)),
        )

        assertEquals(
            mapOf(
                LocalDate.of(2026, 11, 1) to 1,
                LocalDate.of(2026, 11, 30) to 1,
            ),
            PracticeIntensity.recordedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun recordedCountsForMonth_aggregatesSameDay() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 10, 8, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 12, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 20, 0)),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 10) to 3),
            PracticeIntensity.recordedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun completedCountsForMonth_countsOnlyArticleCompleted() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 10, 9, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 10, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 11, 0), PracticeEventType.ARTICLE_COMPLETED, "a1"),
            eventAt(LocalDateTime.of(2026, 11, 10, 12, 0), PracticeEventType.ARTICLE_COMPLETED, "a2"),
            eventAt(LocalDateTime.of(2026, 11, 10, 13, 0), PracticeEventType.ARTICLE_COMPLETED, "a3"),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 10) to 3),
            PracticeIntensity.completedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
        assertEquals(
            mapOf(LocalDate.of(2026, 11, 10) to 2),
            PracticeIntensity.recordedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun completedCountsForMonth_excludesEventsOutsideMonth() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 10, 31, 23, 59), PracticeEventType.ARTICLE_COMPLETED),
            eventAt(LocalDateTime.of(2026, 11, 1, 0, 0), PracticeEventType.ARTICLE_COMPLETED),
            eventAt(LocalDateTime.of(2026, 12, 1, 0, 0), PracticeEventType.ARTICLE_COMPLETED),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 1) to 1),
            PracticeIntensity.completedCountsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun cellsForMonth_november2026HasSixLeadingBlanks() {
        val cells = PracticeIntensity.cellsForMonth(
            YearMonth.of(2026, 11),
            emptyMap(),
            emptyMap(),
        )

        assertEquals(36, cells.size)
        assertTrue(cells.take(6).all { it.date == null })
        assertEquals(LocalDate.of(2026, 11, 1), cells[6].date)
        assertEquals(LocalDate.of(2026, 11, 30), cells[35].date)
    }

    @Test
    fun cellsForMonth_zeroPracticeHasLevelZero() {
        val cells = PracticeIntensity.cellsForMonth(
            YearMonth.of(2026, 11),
            emptyMap(),
            emptyMap(),
        )

        assertTrue(
            cells.all {
                it.recordedCount == 0 && it.recordedLevel == 0 && it.completedCount == 0
            },
        )
    }

    @Test
    fun cellsForMonth_usesRecordedLevelThresholds() {
        val recordedCounts = mapOf(
            LocalDate.of(2026, 11, 1) to 20,
            LocalDate.of(2026, 11, 2) to 21,
            LocalDate.of(2026, 11, 3) to 51,
            LocalDate.of(2026, 11, 4) to 91,
        )
        val cells = PracticeIntensity.cellsForMonth(
            YearMonth.of(2026, 11),
            recordedCounts,
            emptyMap(),
        )
        val levels = cells.filter { it.date != null }.associate { it.date to it.recordedLevel }

        assertEquals(1, levels[LocalDate.of(2026, 11, 1)])
        assertEquals(2, levels[LocalDate.of(2026, 11, 2)])
        assertEquals(3, levels[LocalDate.of(2026, 11, 3)])
        assertEquals(4, levels[LocalDate.of(2026, 11, 4)])
    }

    @Test
    fun cellsForMonth_keepsBothDimensionsForSameDay() {
        val date = LocalDate.of(2026, 11, 10)
        val cells = PracticeIntensity.cellsForMonth(
            YearMonth.of(2026, 11),
            mapOf(date to 4),
            mapOf(date to 3),
        )
        val cell = cells.single { it.date == date }

        assertEquals(4, cell.recordedCount)
        assertEquals(1, cell.recordedLevel)
        assertEquals(3, cell.completedCount)
        assertEquals(2, cell.completedLevel)
        assertEquals(PracticeHeatmapMode.MIXED, cell.mode)
    }

    @Test
    fun cellsForMonth_exposesFourStates() {
        val month = YearMonth.of(2026, 11)
        val cells = PracticeIntensity.cellsForMonth(
            month,
            mapOf(
                LocalDate.of(2026, 11, 1) to 30,
                LocalDate.of(2026, 11, 3) to 2,
            ),
            mapOf(
                LocalDate.of(2026, 11, 2) to 3,
                LocalDate.of(2026, 11, 3) to 1,
            ),
        )
        val byDate = cells.filter { it.date != null }.associateBy { it.date!! }

        val recordedOnly = byDate.getValue(LocalDate.of(2026, 11, 1))
        assertEquals(PracticeHeatmapMode.RECORDED_ONLY, recordedOnly.mode)
        assertEquals(2, recordedOnly.recordedLevel)
        assertEquals(0, recordedOnly.completedLevel)

        val completedOnly = byDate.getValue(LocalDate.of(2026, 11, 2))
        assertEquals(PracticeHeatmapMode.COMPLETED_ONLY, completedOnly.mode)
        assertEquals(0, completedOnly.recordedLevel)
        assertEquals(2, completedOnly.completedLevel)

        val mixed = byDate.getValue(LocalDate.of(2026, 11, 3))
        assertEquals(PracticeHeatmapMode.MIXED, mixed.mode)
        assertEquals(1, mixed.recordedLevel)
        assertEquals(1, mixed.completedLevel)

        val none = byDate.getValue(LocalDate.of(2026, 11, 4))
        assertEquals(PracticeHeatmapMode.NONE, none.mode)
        assertEquals(0, none.recordedLevel)
        assertEquals(0, none.completedLevel)
    }

    private fun eventAt(
        localDateTime: LocalDateTime,
        type: PracticeEventType = PracticeEventType.SEGMENT_RECORDED,
        articleId: String = "a1",
    ): PracticeEvent = PracticeEvent(
        articleId = articleId,
        type = type,
        segmentIndex = null,
        occurredAtMs = localDateTime.atZone(zone).toInstant().toEpochMilli(),
    )
}
