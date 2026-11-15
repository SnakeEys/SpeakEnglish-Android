package com.english.app.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.R
import com.english.app.data.library.LibraryError
import com.english.app.data.library.LibraryPaging
import com.english.app.data.library.LibraryResult
import com.english.app.data.library.RemoteLibraryRepository
import com.english.app.domain.model.LibraryItem
import com.english.app.domain.model.LibrarySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LibraryCategoryOption(val key: String, val label: String)

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Error(val messageRes: Int) : LibraryUiState

    data class Content(
        val categories: List<LibraryCategoryOption>,
        val selectedCategory: String?,
        val items: List<LibraryItem>,
        val hasMore: Boolean,
        val skippedCount: Int,
        val noticeRes: Int?,
    ) : LibraryUiState
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RemoteLibraryRepository(application.filesDir)
    private val mutableState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val state: StateFlow<LibraryUiState> = mutableState.asStateFlow()

    private var snapshot: LibrarySnapshot? = null
    private var selectedCategory: String? = null
    private var pagesShown = 1
    private var stale = false

    fun refresh() {
        if (mutableState.value !is LibraryUiState.Content) {
            mutableState.value = LibraryUiState.Loading
        }
        viewModelScope.launch {
            when (val result = repository.loadLibrary()) {
                is LibraryResult.Failure -> {
                    mutableState.value = LibraryUiState.Error(
                        when (result.error) {
                            LibraryError.NETWORK -> R.string.library_error_network
                            LibraryError.MALFORMED -> R.string.library_error_data
                        },
                    )
                }
                is LibraryResult.Success -> {
                    val snapshot = result.snapshot
                    this@LibraryViewModel.snapshot = snapshot
                    stale = result.stale
                    val options = categoryOptions(snapshot)
                    if (selectedCategory != null && options.none { it.key == selectedCategory }) {
                        selectedCategory = null
                    }
                    pagesShown = 1
                    mutableState.value = contentState()
                }
            }
        }
    }

    fun selectCategory(key: String?) {
        if (snapshot == null) return
        selectedCategory = key
        pagesShown = 1
        emitContentIfShown()
    }

    fun loadMore() {
        val current = mutableState.value as? LibraryUiState.Content ?: return
        if (!current.hasMore) return
        pagesShown += 1
        mutableState.value = contentState()
    }

    private fun emitContentIfShown() {
        if (mutableState.value is LibraryUiState.Content) {
            mutableState.value = contentState()
        }
    }

    private fun contentState(): LibraryUiState.Content {
        val snapshot = checkNotNull(snapshot)
        val filtered = LibraryPaging.filter(snapshot.items, selectedCategory)
        val visible = LibraryPaging.page(filtered, pagesShown)
        return LibraryUiState.Content(
            categories = categoryOptions(snapshot),
            selectedCategory = selectedCategory,
            items = visible,
            hasMore = visible.size < filtered.size,
            skippedCount = snapshot.skippedItemCount,
            noticeRes = if (stale) R.string.library_stale_notice else null,
        )
    }

    private fun categoryOptions(snapshot: LibrarySnapshot): List<LibraryCategoryOption> {
        return snapshot.items.distinctBy { it.category }.map {
            LibraryCategoryOption(key = it.category, label = it.categoryCn)
        }
    }
}
