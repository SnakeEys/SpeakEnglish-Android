package com.english.app.ui.mine

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.library.LibraryItemStore
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.practiceEventRepository
import com.english.app.domain.library.LibraryTitle
import com.english.app.domain.mine.PracticeHeatmapCell
import com.english.app.domain.mine.PracticeIntensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId

data class MineRecent(
    val articleId: String,
    val title: String,
    val practicedAtMs: Long,
)

data class MineUiState(
    val loaded: Boolean = false,
    val recent: MineRecent? = null,
    val monthLabel: String = "",
    val heatmap: List<PracticeHeatmapCell> = emptyList(),
)

class MineViewModel(application: Application) : AndroidViewModel(application) {
    private val progressRepository = articleProgressRepository(application)
    private val itemStore = LibraryItemStore(LibraryDatabase(application))
    private val eventRepository = practiceEventRepository(application)

    private val mutableState = MutableStateFlow(MineUiState())
    val state: StateFlow<MineUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val month = YearMonth.now(zone)
            val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
                .toEpochMilli()
            val data = withContext(Dispatchers.IO) {
                val progress = progressRepository.latestInProgress()
                val item = progress?.let { itemStore.findById(it.articleId) }
                val events = eventRepository.loadBetween(start, end)
                Triple(progress, item, events)
            }
            val (progress, item, events) = data
            val recordedCounts = PracticeIntensity.recordedCountsForMonth(events, month, zone)
            val completedCounts = PracticeIntensity.completedCountsForMonth(events, month, zone)
            mutableState.value = MineUiState(
                loaded = true,
                recent = progress?.let {
                    MineRecent(
                        articleId = it.articleId,
                        title = LibraryTitle.displayTitle(item?.title ?: it.articleId),
                        practicedAtMs = it.lastPracticedAtMs,
                    )
                },
                monthLabel = getApplication<Application>().getString(
                    R.string.mine_month_format,
                    month.year,
                    month.monthValue,
                ),
                heatmap = PracticeIntensity.cellsForMonth(month, recordedCounts, completedCounts),
            )
        }
    }
}
