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
    fun levelFor_zeroAndThresholds() {
        assertEquals(0, PracticeIntensity.levelFor(0))
        assertEquals(1, PracticeIntensity.levelFor(1))
        assertEquals(1, PracticeIntensity.levelFor(2))
        assertEquals(2, PracticeIntensity.levelFor(3))
        assertEquals(2, PracticeIntensity.levelFor(5))
        assertEquals(3, PracticeIntensity.levelFor(6))
        assertEquals(3, PracticeIntensity.levelFor(9))
        assertEquals(4, PracticeIntensity.levelFor(10))
        assertEquals(4, PracticeIntensity.levelFor(100))
    }

    @Test
    fun countsForMonth_ignoresArticleCompleted() {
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
            PracticeIntensity.countsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun countsForMonth_excludesEventsOutsideMonth() {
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
            PracticeIntensity.countsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun countsForMonth_aggregatesSameDay() {
        val events = listOf(
            eventAt(LocalDateTime.of(2026, 11, 10, 8, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 12, 0)),
            eventAt(LocalDateTime.of(2026, 11, 10, 20, 0)),
        )

        assertEquals(
            mapOf(LocalDate.of(2026, 11, 10) to 3),
            PracticeIntensity.countsForMonth(events, YearMonth.of(2026, 11), zone),
        )
    }

    @Test
    fun cellsForMonth_november2026HasSixLeadingBlanks() {
        val cells = PracticeIntensity.cellsForMonth(YearMonth.of(2026, 11), emptyMap())

        assertEquals(36, cells.size)
        assertTrue(cells.take(6).all { it.date == null })
        assertEquals(LocalDate.of(2026, 11, 1), cells[6].date)
        assertEquals(LocalDate.of(2026, 11, 30), cells[35].date)
    }

    @Test
    fun cellsForMonth_zeroPracticeHasLevelZero() {
        val cells = PracticeIntensity.cellsForMonth(YearMonth.of(2026, 11), emptyMap())

        assertTrue(cells.all { it.count == 0 && it.level == 0 })
    }

    @Test
    fun cellsForMonth_usesLevelThresholds() {
        val counts = mapOf(
            LocalDate.of(2026, 11, 1) to 1,
            LocalDate.of(2026, 11, 2) to 3,
            LocalDate.of(2026, 11, 3) to 6,
            LocalDate.of(2026, 11, 4) to 10,
        )
        val cells = PracticeIntensity.cellsForMonth(YearMonth.of(2026, 11), counts)
        val levels = cells.filter { it.date != null }.associate { it.date to it.level }

        assertEquals(1, levels[LocalDate.of(2026, 11, 1)])
        assertEquals(2, levels[LocalDate.of(2026, 11, 2)])
        assertEquals(3, levels[LocalDate.of(2026, 11, 3)])
        assertEquals(4, levels[LocalDate.of(2026, 11, 4)])
    }

    private fun eventAt(
        localDateTime: LocalDateTime,
        type: PracticeEventType = PracticeEventType.SEGMENT_RECORDED,
    ): PracticeEvent = PracticeEvent(
        articleId = "a1",
        type = type,
        segmentIndex = null,
        occurredAtMs = localDateTime.atZone(zone).toInstant().toEpochMilli(),
    )
}
