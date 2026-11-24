package com.english.app.ui.library

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.library.LibraryError
import com.english.app.data.library.LibraryFetchScheduler
import com.english.app.data.library.LibraryItemStore
import com.english.app.data.library.LibraryPaging
import com.english.app.data.library.LibraryResult
import com.english.app.data.library.RemoteLibraryRepository
import com.english.app.data.progress.articleProgressRepository
import com.english.app.data.progress.segmentCompletionRepository
import com.english.app.domain.library.LibrarySorter
import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.LibraryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryCategoryOption(val key: String, val label: String)

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Error(val messageRes: Int) : LibraryUiState

    data class Content(
        val categories: List<LibraryCategoryOption>,
        val selectedCategory: String?,
        val rows: List<LibraryRow>,
        val hasMore: Boolean,
        val skippedCount: Int,
        val noticeRes: Int?,
    ) : LibraryUiState
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val remoteRepository = RemoteLibraryRepository(application.filesDir)
    private val store = LibraryItemStore(LibraryDatabase(application))
    private val progressRepository = articleProgressRepository(application)
    private val completionRepository = segmentCompletionRepository(application)
    private val scheduler = LibraryFetchScheduler(
        application.getSharedPreferences(LibraryFetchScheduler.PREFS_NAME, Context.MODE_PRIVATE),
    )

    private val mutableState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val state: StateFlow<LibraryUiState> = mutableState.asStateFlow()

    private val mutableEvents = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val events: SharedFlow<Int> = mutableEvents.asSharedFlow()

    private var items: List<LibraryItem> = emptyList()
    private var progressById: Map<String, ArticleProgress> = emptyMap()
    private var completedSegmentsById: Map<String, Int> = emptyMap()
    private var started = false
    private var skippedCount = 0
    private var selectedCategory: String? = null
    private var pagesShown = 1
    private var stale = false
    private var previousIds: Set<String> = emptySet()
    private var previousUpdatedAt: String? = null

    /** 首屏：先展示本地（DB，其次磁盘快照），再按内容日决定是否拉取。 */
    fun start() {
        if (started) return
        started = true
        mutableState.value = LibraryUiState.Loading
        viewModelScope.launch {
            val fromDb = withContext(Dispatchers.IO) { store.loadAll() }
            progressById = withContext(Dispatchers.IO) { progressRepository.loadAll() }
            completedSegmentsById = withContext(Dispatchers.IO) {
                completionRepository.loadCounts()
            }
            val cachedItems = if (fromDb.isNotEmpty()) {
                fromDb
            } else {
                remoteRepository.readCachedSnapshot()?.items.orEmpty()
            }
            if (cachedItems.isNotEmpty()) {
                previousIds = cachedItems.map { it.id }.toSet()
                applyItems(cachedItems, skipped = 0, stale = false)
            }
            if (scheduler.shouldFetch()) {
                refreshInternal(automatic = true)
            } else if (mutableState.value is LibraryUiState.Loading) {
                mutableState.value = contentState()
            }
        }
    }

    /** 从跟读页返回后重读进度并重排列表，保持已展示的页数。 */
    fun reloadProgress() {
        viewModelScope.launch {
            progressById = withContext(Dispatchers.IO) { progressRepository.loadAll() }
            completedSegmentsById = withContext(Dispatchers.IO) {
                completionRepository.loadCounts()
            }
            if (mutableState.value is LibraryUiState.Content) {
                mutableState.value = contentState()
            }
        }
    }

    fun refreshManually() {
        if (!scheduler.shouldFetch()) {
            mutableEvents.tryEmit(R.string.library_refresh_no_new)
            return
        }
        viewModelScope.launch { refreshInternal(automatic = false) }
    }

    fun selectCategory(key: String?) {
        if (mutableState.value !is LibraryUiState.Content) return
        selectedCategory = key
        pagesShown = 1
        mutableState.value = contentState()
    }

    fun loadMore() {
        val current = mutableState.value as? LibraryUiState.Content ?: return
        if (!current.hasMore) return
        pagesShown += 1
        mutableState.value = contentState()
    }

    private suspend fun refreshInternal(automatic: Boolean) {
        when (val result = remoteRepository.loadLibrary()) {
            is LibraryResult.Failure -> {
                if (items.isNotEmpty()) {
                    applyItems(items, skippedCount, stale = true)
                } else {
                    mutableState.value = LibraryUiState.Error(
                        when (result.error) {
                            LibraryError.NETWORK -> R.string.library_error_network
                            LibraryError.MALFORMED -> R.string.library_error_data
                        },
                    )
                }
            }
            is LibraryResult.Success -> {
                val snapshot = result.snapshot
                val newIdsCount = snapshot.items.count { it.id !in previousIds }
                scheduler.markFetchedNow()
                withContext(Dispatchers.IO) {
                    store.replaceAll(snapshot.items, System.currentTimeMillis())
                }
                applyItems(snapshot.items, snapshot.skippedItemCount, stale = result.stale)
                if (automatic && (previousUpdatedAt != snapshot.updatedAt || newIdsCount > 0)) {
                    mutableEvents.tryEmit(R.string.library_new_content_notice)
                }
                previousIds = snapshot.items.map { it.id }.toSet()
                previousUpdatedAt = snapshot.updatedAt
            }
        }
    }

    private fun applyItems(newItems: List<LibraryItem>, skipped: Int, stale: Boolean) {
        items = newItems
        skippedCount = skipped
        this.stale = stale
        val options = categoryOptions(newItems)
        if (selectedCategory != null && options.none { it.key == selectedCategory }) {
            selectedCategory = null
        }
        pagesShown = 1
        mutableState.value = contentState()
    }

    private fun contentState(): LibraryUiState.Content {
        val filtered = LibraryPaging.filter(items, selectedCategory)
        val sorted = LibrarySorter.sort(filtered, progressById)
        val visible = LibraryPaging.page(sorted, pagesShown)
        return LibraryUiState.Content(
            categories = categoryOptions(items),
            selectedCategory = selectedCategory,
            rows = visible.map {
                LibraryRowMapper.from(
                    item = it,
                    progress = progressById[it.id],
                    completedSegments = completedSegmentsById[it.id] ?: 0,
                )
            },
            hasMore = visible.size < filtered.size,
            skippedCount = skippedCount,
            noticeRes = if (stale) R.string.library_stale_notice else null,
        )
    }

    private fun categoryOptions(source: List<LibraryItem>): List<LibraryCategoryOption> {
        return source.distinctBy { it.category }.map {
            LibraryCategoryOption(key = it.category, label = it.category)
        }
    }
}
