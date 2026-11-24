package com.english.app.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.library.LibraryItemStore
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.practiceEventRepository
import com.english.app.data.progress.segmentCompletionRepository
import com.english.app.domain.history.HistoryCalendarCell
import com.english.app.domain.history.HistoryDayLog
import com.english.app.domain.history.HistoryFilterCalculator
import com.english.app.domain.history.HistoryMonthStats
import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.PracticeEvent
import com.english.app.ui.library.LibraryRow
import com.english.app.ui.library.LibraryRowMapper
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryFilterUiState(
    val loaded: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val monthLabel: String = "",
    val cells: List<HistoryCalendarCell> = emptyList(),
    val selectedDate: LocalDate? = null,
    val rows: List<LibraryRow> = emptyList(),
    val stats: HistoryMonthStats = HistoryMonthStats(0, 0),
    val monthHasHistory: Boolean = false,
    val canGoPrevious: Boolean = false,
    val canGoNext: Boolean = false,
)

/** 跟读记录筛选页：年月切换、42 格月历、当天明细与当月统计。 */
class HistoryFilterViewModel(application: Application) : AndroidViewModel(application) {

    private val zone = ZoneId.systemDefault()
    private var month = YearMonth.now(zone)
    private val store = LibraryItemStore(LibraryDatabase(application))
    private val progressRepository = articleProgressRepository(application)
    private val completionRepository = segmentCompletionRepository(application)
    private val eventRepository = practiceEventRepository(application)

    private val mutableState = MutableStateFlow(
        HistoryFilterUiState(
            month = month,
            monthLabel = formatMonth(month),
            canGoPrevious = month > MIN_MONTH,
            canGoNext = month < YearMonth.now(zone),
        ),
    )
    val state: StateFlow<HistoryFilterUiState> = mutableState.asStateFlow()

    private var selectedDate: LocalDate? = null
    private var logsByDay: Map<LocalDate, List<HistoryDayLog>> = emptyMap()
    private var itemsById: Map<String, LibraryItem> = emptyMap()
    private var progressById: Map<String, ArticleProgress> = emptyMap()
    private var completedCountById: Map<String, Int> = emptyMap()
    private var loadJob: Job? = null

    fun reload() {
        loadMonth(month)
    }

    fun showPreviousMonth() {
        setMonth(month.minusMonths(1))
    }

    fun showNextMonth() {
        setMonth(month.plusMonths(1))
    }

    fun setMonth(target: YearMonth) {
        val clamped = target.coerceIn(MIN_MONTH, YearMonth.now(zone))
        if (clamped == month) return
        month = clamped
        selectedDate = null
        loadMonth(month)
    }

    fun selectDate(date: LocalDate) {
        selectedDate = if (selectedDate == date) null else date
        if (mutableState.value.loaded) {
            publish()
        }
    }

    private fun loadMonth(target: YearMonth) {
        loadJob?.cancel()
        mutableState.value = HistoryFilterUiState(
            loaded = false,
            month = target,
            monthLabel = formatMonth(target),
            selectedDate = selectedDate,
            canGoPrevious = target > MIN_MONTH,
            canGoNext = target < YearMonth.now(zone),
        )
        loadJob = viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val startMs = target.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val endMs = target
                    .plusMonths(1)
                    .atDay(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
                LoadSnapshot(
                    items = store.loadAll(),
                    progress = progressRepository.loadAll(),
                    completedCounts = completionRepository.loadCounts(),
                    events = eventRepository.loadBetween(startMs, endMs),
                )
            }
            if (month != target) return@launch
            itemsById = snapshot.items.associateBy { it.id }
            progressById = snapshot.progress
            completedCountById = snapshot.completedCounts
            val visibleIds = itemsById.keys intersect progressById.keys
            logsByDay = HistoryFilterCalculator.dayLogs(snapshot.events, zone)
                .mapValues { (_, logs) -> logs.filter { it.articleId in visibleIds } }
                .filterValues { it.isNotEmpty() }
            publish()
        }
    }

    private fun publish() {
        val selected = selectedDate
        mutableState.value = HistoryFilterUiState(
            loaded = true,
            month = month,
            monthLabel = formatMonth(month),
            cells = HistoryFilterCalculator.cellsForMonth(month, logsByDay, selected),
            selectedDate = selected,
            rows = rowsFor(selected),
            stats = HistoryFilterCalculator.monthStats(month, logsByDay, progressById),
            monthHasHistory = logsByDay.isNotEmpty(),
            canGoPrevious = month > MIN_MONTH,
            canGoNext = month < YearMonth.now(zone),
        )
    }

    private fun rowsFor(date: LocalDate?): List<LibraryRow> {
        if (date == null) return emptyList()
        return logsByDay[date].orEmpty().mapNotNull { log ->
            val item = itemsById[log.articleId] ?: return@mapNotNull null
            val progress = progressById[log.articleId] ?: return@mapNotNull null
            LibraryRowMapper.from(
                item = item,
                progress = progress,
                practicedAtMs = log.practicedAtMs,
                completedSegments = completedCountById[log.articleId] ?: 0,
            )
        }
    }

    private fun formatMonth(value: YearMonth): String =
        getApplication<Application>().getString(
            R.string.history_filter_month_format,
            value.year,
            value.monthValue,
        )

    private data class LoadSnapshot(
        val items: List<LibraryItem>,
        val progress: Map<String, ArticleProgress>,
        val completedCounts: Map<String, Int>,
        val events: List<PracticeEvent>,
    )

    private companion object {
        val MIN_MONTH: YearMonth = YearMonth.of(2000, 1)
    }
}
