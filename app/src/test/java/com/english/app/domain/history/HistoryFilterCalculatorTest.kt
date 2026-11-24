package com.english.app.domain.history

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFilterCalculatorTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun dayLogs_keepsLatestPerArticleAndSortsByTime() {
        val date = LocalDate.of(2026, 11, 24)
        val logs = HistoryFilterCalculator.dayLogs(
            listOf(
                event("a1", PracticeEventType.SEGMENT_RECORDED, at("2026-11-24T10:00:00+08:00")),
                event("a1", PracticeEventType.ARTICLE_COMPLETED, at("2026-11-24T10:05:00+08:00")),
                event("a2", PracticeEventType.SEGMENT_RECORDED, at("2026-11-24T11:00:00+08:00")),
            ),
            zone,
        )

        assertEquals(
            listOf(HistoryDayLog("a2", at("2026-11-24T11:00:00+08:00")),
                HistoryDayLog("a1", at("2026-11-24T10:05:00+08:00"))),
            logs[date],
        )
    }

    @Test
    fun dayLogs_splitsAtLocalDayBoundary() {
        val logs = HistoryFilterCalculator.dayLogs(
            listOf(
                event("a1", PracticeEventType.SEGMENT_RECORDED, at("2026-11-24T23:30:00+08:00")),
                event("a1", PracticeEventType.SEGMENT_RECORDED, at("2026-11-25T00:30:00+08:00")),
            ),
            zone,
        )

        assertEquals(
            setOf(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 25)),
            logs.keys,
        )
    }

    @Test
    fun cellsForMonth_padsTo42CellsAndMarksSelection() {
        val month = YearMonth.of(2026, 11)
        val selected = LocalDate.of(2026, 11, 24)
        val cells = HistoryFilterCalculator.cellsForMonth(
            month = month,
            logs = mapOf(selected to listOf(HistoryDayLog("a1", 1L))),
            selected = selected,
        )

        assertEquals(42, cells.size)
        assertNull(cells[0].date)
        assertEquals(1, cells[6].date?.dayOfMonth)
        assertEquals(30, cells[35].date?.dayOfMonth)
        assertNull(cells[36].date)
        assertTrue(cells[29].selected)
        assertTrue(cells[29].hasHistory)
        assertFalse(cells[28].selected)
    }

    @Test
    fun monthStats_deduplicatesArticlesAndExcludesOtherMonths() {
        val month = YearMonth.of(2026, 11)
        val logs = mapOf(
            LocalDate.of(2026, 11, 1) to listOf(HistoryDayLog("a1", 1L)),
            LocalDate.of(2026, 11, 24) to listOf(
                HistoryDayLog("a1", 2L),
                HistoryDayLog("a2", 3L),
                HistoryDayLog("a3", 4L),
            ),
            LocalDate.of(2026, 10, 31) to listOf(HistoryDayLog("a1", 5L)),
        )
        val stats = HistoryFilterCalculator.monthStats(
            month = month,
            logs = logs,
            progressById = mapOf(
                "a1" to progress("a1", completed = true),
                "a2" to progress("a2", completed = false),
            ),
        )

        assertEquals(HistoryMonthStats(completed = 1, inProgress = 1), stats)
    }

    @Test
    fun dayLogs_articleCompletedProvidesDateAndDeduplicatesSameArticle() {
        val date = LocalDate.of(2026, 11, 24)
        val logs = HistoryFilterCalculator.dayLogs(
            listOf(
                event("a1", PracticeEventType.SEGMENT_RECORDED, at("2026-11-24T10:00:00+08:00")),
                event("a1", PracticeEventType.ARTICLE_COMPLETED, at("2026-11-24T10:05:00+08:00")),
            ),
            zone,
        )

        assertEquals(1, logs[date]?.size)
        assertEquals(at("2026-11-24T10:05:00+08:00"), logs[date]?.single()?.practicedAtMs)
    }

    private fun event(
        articleId: String,
        type: PracticeEventType,
        occurredAtMs: Long,
    ): PracticeEvent = PracticeEvent(
        articleId = articleId,
        type = type,
        segmentIndex = null,
        occurredAtMs = occurredAtMs,
    )

    private fun progress(articleId: String, completed: Boolean): ArticleProgress =
        ArticleProgress(
            articleId = articleId,
            lastSegmentIndex = 0,
            lastPositionMs = 0L,
            completed = completed,
            lastPracticedAtMs = 0L,
            completedAtMs = if (completed) 0L else null,
            totalSegments = 4,
        )

    private fun at(value: String): Long = OffsetDateTime.parse(value).toInstant().toEpochMilli()
}
