package com.english.app.domain.mine

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PracticeIntensityTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun recordedLevelFor_zeroAndThresholds() {
        assertEquals(0, PracticeIntensity.recordedLevelFor(0))
        assertEquals(1, PracticeIntensity.recordedLevelFor(1))
        assertEquals(1, PracticeIntensity.recordedLevelFor(10))
        assertEquals(2, PracticeIntensity.recordedLevelFor(11))
        assertEquals(2, PracticeIntensity.recordedLevelFor(20))
        assertEquals(3, PracticeIntensity.recordedLevelFor(21))
        assertEquals(3, PracticeIntensity.recordedLevelFor(30))
        assertEquals(4, PracticeIntensity.recordedLevelFor(31))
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
    fun recordedCountsForDays_countsOnlySegmentRecordedAndAggregatesSameDay() {
        val days = sevenDays(LocalDate.of(2026, 11, 30))
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 30, 9, 0)),
            eventAt(LocalDateTime.of(2026, 11, 30, 10, 0)),
            eventAt(
                LocalDateTime.of(2026, 11, 30, 11, 0),
                PracticeEventType.ARTICLE_COMPLETED,
            ),
            eventAt(LocalDateTime.of(2026, 12, 6, 23, 59)),
        )

        assertEquals(
            mapOf(
                LocalDate.of(2026, 11, 30) to 2,
                LocalDate.of(2026, 12, 6) to 1,
            ),
            PracticeIntensity.recordedCountsForDays(events, days, zone),
        )
    }

    @Test
    fun recordedCountsForDays_excludesEventsOutsideRange() {
        val days = sevenDays(LocalDate.of(2026, 11, 30))
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 29, 23, 59)),
            eventAt(LocalDateTime.of(2026, 11, 30, 0, 0)),
            eventAt(LocalDateTime.of(2026, 12, 6, 23, 59)),
            eventAt(LocalDateTime.of(2026, 12, 7, 0, 0)),
        )

        assertEquals(
            mapOf(
                LocalDate.of(2026, 11, 30) to 1,
                LocalDate.of(2026, 12, 6) to 1,
            ),
            PracticeIntensity.recordedCountsForDays(events, days, zone),
        )
    }

    @Test
    fun completedCountsForDays_countsOnlyArticleCompleted() {
        val days = sevenDays(LocalDate.of(2026, 11, 30))
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 12, 1, 9, 0)),
            eventAt(LocalDateTime.of(2026, 12, 1, 10, 0)),
            eventAt(
                LocalDateTime.of(2026, 12, 1, 11, 0),
                PracticeEventType.ARTICLE_COMPLETED,
                "a1",
            ),
            eventAt(
                LocalDateTime.of(2026, 12, 1, 12, 0),
                PracticeEventType.ARTICLE_COMPLETED,
                "a2",
            ),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 12, 1) to 2),
            PracticeIntensity.completedCountsForDays(events, days, zone),
        )
        assertEquals(
            mapOf(LocalDate.of(2026, 12, 1) to 2),
            PracticeIntensity.recordedCountsForDays(events, days, zone),
        )
    }

    @Test
    fun cellsForDays_returnsExactlySevenCellsEndingToday() {
        val days = sevenDays(LocalDate.of(2026, 11, 30))
        val cells = PracticeIntensity.cellsForDays(days, emptyMap(), emptyMap())

        assertEquals(7, cells.size)
        assertTrue(cells.all { it.date != null })
        assertEquals(LocalDate.of(2026, 11, 30), cells.first().date)
        assertEquals(LocalDate.of(2026, 12, 6), cells.last().date)
    }

    @Test
    fun cellsForDays_zeroPracticeHasLevelZero() {
        val cells = PracticeIntensity.cellsForDays(
            sevenDays(LocalDate.of(2026, 11, 30)),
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
    fun cellsForDays_usesRecordedLevelThresholds() {
        val recordedCounts = mapOf(
            LocalDate.of(2026, 11, 30) to 10,
            LocalDate.of(2026, 12, 1) to 11,
            LocalDate.of(2026, 12, 2) to 31,
            LocalDate.of(2026, 12, 3) to 20,
        )
        val cells = PracticeIntensity.cellsForDays(
            sevenDays(LocalDate.of(2026, 11, 30)),
            recordedCounts,
            emptyMap(),
        )
        val levels = cells.associate { it.date to it.recordedLevel }

        assertEquals(1, levels[LocalDate.of(2026, 11, 30)])
        assertEquals(2, levels[LocalDate.of(2026, 12, 1)])
        assertEquals(4, levels[LocalDate.of(2026, 12, 2)])
        assertEquals(2, levels[LocalDate.of(2026, 12, 3)])
    }

    @Test
    fun cellsForDays_keepsBothDimensionsForSameDay() {
        val date = LocalDate.of(2026, 12, 2)
        val cells = PracticeIntensity.cellsForDays(
            sevenDays(LocalDate.of(2026, 11, 30)),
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
    fun cellsForDays_exposesFourStates() {
        val cells = PracticeIntensity.cellsForDays(
            sevenDays(LocalDate.of(2026, 11, 30)),
            mapOf(
                LocalDate.of(2026, 11, 30) to 11,
                LocalDate.of(2026, 12, 2) to 2,
            ),
            mapOf(
                LocalDate.of(2026, 12, 1) to 3,
                LocalDate.of(2026, 12, 2) to 1,
            ),
        )
        val byDate = cells.associateBy { it.date!! }

        val recordedOnly = byDate.getValue(LocalDate.of(2026, 11, 30))
        assertEquals(PracticeHeatmapMode.RECORDED_ONLY, recordedOnly.mode)
        assertEquals(2, recordedOnly.recordedLevel)
        assertEquals(0, recordedOnly.completedLevel)

        val completedOnly = byDate.getValue(LocalDate.of(2026, 12, 1))
        assertEquals(PracticeHeatmapMode.COMPLETED_ONLY, completedOnly.mode)
        assertEquals(0, completedOnly.recordedLevel)
        assertEquals(2, completedOnly.completedLevel)

        val mixed = byDate.getValue(LocalDate.of(2026, 12, 2))
        assertEquals(PracticeHeatmapMode.MIXED, mixed.mode)
        assertEquals(1, mixed.recordedLevel)
        assertEquals(1, mixed.completedLevel)

        val none = byDate.getValue(LocalDate.of(2026, 12, 3))
        assertEquals(PracticeHeatmapMode.NONE, none.mode)
        assertEquals(0, none.recordedLevel)
        assertEquals(0, none.completedLevel)
    }

    @Test
    fun cellsForDays_spansYearBoundary() {
        val days = sevenDays(LocalDate.of(2026, 12, 28))
        val event = eventAt(LocalDateTime.of(2027, 1, 1, 9, 0))
        val counts = PracticeIntensity.recordedCountsForDays(listOf(event), days, zone)
        val cells = PracticeIntensity.cellsForDays(days, counts, emptyMap())

        assertEquals(LocalDate.of(2026, 12, 28), cells.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), cells.last().date)
        assertEquals(1, cells.single { it.date == LocalDate.of(2027, 1, 1) }.recordedCount)
    }

    @Test
    fun countsForDays_attributesEventsAcrossDstBoundary() {
        val newYork = ZoneId.of("America/New_York")
        val days = sevenDays(LocalDate.of(2026, 11, 1))
        val event = eventAt(
            LocalDateTime.of(2026, 11, 1, 12, 0),
            zone = newYork,
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 1) to 1),
            PracticeIntensity.recordedCountsForDays(listOf(event), days, newYork),
        )
    }

    private fun sevenDays(start: LocalDate): List<LocalDate> =
        (0L..6L).map { start.plusDays(it) }

    private fun eventAt(
        localDateTime: LocalDateTime,
        type: PracticeEventType = PracticeEventType.SEGMENT_RECORDED,
        articleId: String = "a1",
        zone: ZoneId = this.zone,
    ): PracticeEvent = PracticeEvent(
        articleId = articleId,
        type = type,
        segmentIndex = null,
        occurredAtMs = localDateTime.atZone(zone).toInstant().toEpochMilli(),
    )
}