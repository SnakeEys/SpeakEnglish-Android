package com.english.app.domain.history

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 某天某文章的最后一次跟读事件。 */
data class HistoryDayLog(
    val articleId: String,
    val practicedAtMs: Long,
)

/** 固定 42 格的月历单元；position 用于 DiffUtil 区分空格。 */
data class HistoryCalendarCell(
    val position: Int,
    val date: LocalDate?,
    val hasHistory: Boolean,
    val selected: Boolean,
)

object HistoryFilterCalculator {

    private const val CALENDAR_CELL_COUNT = 42

    fun dayLogs(
        events: List<PracticeEvent>,
        zone: ZoneId,
    ): Map<LocalDate, List<HistoryDayLog>> {
        val latestByDay = mutableMapOf<LocalDate, MutableMap<String, HistoryDayLog>>()
        events.forEach { event ->
            if (event.type != PracticeEventType.SEGMENT_RECORDED &&
                event.type != PracticeEventType.ARTICLE_COMPLETED
            ) {
                return@forEach
            }
            val date = Instant.ofEpochMilli(event.occurredAtMs).atZone(zone).toLocalDate()
            val latestByArticle = latestByDay.getOrPut(date) { mutableMapOf() }
            val existing = latestByArticle[event.articleId]
            if (existing == null || event.occurredAtMs > existing.practicedAtMs) {
                latestByArticle[event.articleId] = HistoryDayLog(
                    articleId = event.articleId,
                    practicedAtMs = event.occurredAtMs,
                )
            }
        }
        return latestByDay.mapValues { (_, latestByArticle) ->
            latestByArticle.values.sortedWith(
                compareByDescending<HistoryDayLog> { it.practicedAtMs }
                    .thenBy { it.articleId },
            )
        }
    }

    fun cellsForMonth(
        month: YearMonth,
        logs: Map<LocalDate, List<HistoryDayLog>>,
        selected: LocalDate?,
    ): List<HistoryCalendarCell> {
        val leadingBlanks = month.atDay(1).dayOfWeek.value - 1
        return List(CALENDAR_CELL_COUNT) { position ->
            val dayIndex = position - leadingBlanks
            val date = if (dayIndex in 0 until month.lengthOfMonth()) {
                month.atDay(dayIndex + 1)
            } else {
                null
            }
            HistoryCalendarCell(
                position = position,
                date = date,
                hasHistory = date != null && logs[date].orEmpty().isNotEmpty(),
                selected = date != null && date == selected,
            )
        }
    }
}
