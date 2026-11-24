package com.english.app.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.library.LibraryItemStore
import com.english.app.data.library.LibraryPaging
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.segmentCompletionRepository
import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.LibraryItem
import com.english.app.ui.library.LibraryRow
import com.english.app.ui.library.LibraryRowMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val loaded: Boolean = false,
    val inProgress: List<LibraryRow> = emptyList(),
    val completed: List<LibraryRow> = emptyList(),
    val inProgressHasMore: Boolean = false,
    val completedHasMore: Boolean = false,
)

/** History 双 TAB 列表：按跟读进度过滤内容库条目并分页。 */
class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val store = LibraryItemStore(LibraryDatabase(application))
    private val progressRepository = articleProgressRepository(application)
    private val completionRepository = segmentCompletionRepository(application)

    private val mutableState = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = mutableState.asStateFlow()

    private var allItems: List<LibraryItem> = emptyList()
    private var progressById: Map<String, ArticleProgress> = emptyMap()
    private var completedSegmentsById: Map<String, Int> = emptyMap()
    private var inProgressPages = 1
    private var completedPages = 1

    /** 重新读取列表与进度，两个 TAB 的分页都回到第 1 页。 */
    fun reload() {
        viewModelScope.launch {
            allItems = withContext(Dispatchers.IO) { store.loadAll() }
            progressById = withContext(Dispatchers.IO) { progressRepository.loadAll() }
            completedSegmentsById = withContext(Dispatchers.IO) {
                completionRepository.loadCounts()
            }
            inProgressPages = 1
            completedPages = 1
            publish()
        }
    }

    fun loadMore(tab: HistoryTab) {
        val current = mutableState.value
        if (!current.loaded) return
        when (tab) {
            HistoryTab.IN_PROGRESS -> {
                if (!current.inProgressHasMore) return
                inProgressPages += 1
            }
            HistoryTab.COMPLETED -> {
                if (!current.completedHasMore) return
                completedPages += 1
            }
        }
        publish()
    }

    private fun publish() {
        val inProgressItems = allItems.filter { progressById[it.id]?.completed == false }
        val completedItems = allItems.filter { progressById[it.id]?.completed == true }

        val inProgressShown = LibraryPaging.page(inProgressItems, inProgressPages)
        val completedShown = LibraryPaging.page(completedItems, completedPages)
        mutableState.value = HistoryUiState(
            loaded = true,
            inProgress = inProgressShown.map { row(it) },
            completed = completedShown.map { row(it) },
            inProgressHasMore = inProgressShown.size < inProgressItems.size,
            completedHasMore = completedShown.size < completedItems.size,
        )
    }

    private fun row(item: LibraryItem): LibraryRow {
        val progress = progressById[item.id]
        return LibraryRowMapper.from(
            item = item,
            progress = progress,
            practicedAtMs = progress?.lastPracticedAtMs,
            completedSegments = completedSegmentsById[item.id] ?: 0,
        )
    }
}
