package com.english.app.ui.mine

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.library.LibraryItemStore
import com.english.app.data.progress.articleProgressRepository
import com.english.app.domain.library.LibraryTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MineRecent(
    val articleId: String,
    val title: String,
    val practicedAtMs: Long,
)

data class MineUiState(
    val loaded: Boolean = false,
    val recent: MineRecent? = null,
)

class MineViewModel(application: Application) : AndroidViewModel(application) {
    private val progressRepository = articleProgressRepository(application)
    private val itemStore = LibraryItemStore(LibraryDatabase(application))

    private val mutableState = MutableStateFlow(MineUiState())
    val state: StateFlow<MineUiState> = mutableState.asStateFlow()

    private var loadJob: Job? = null

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                val progress = progressRepository.latestInProgress()
                val item = progress?.let { itemStore.findById(it.articleId) }
                progress to item
            }
            val (progress, item) = data
            mutableState.value = MineUiState(
                loaded = true,
                recent = progress?.let {
                    MineRecent(
                        articleId = it.articleId,
                        title = LibraryTitle.displayTitle(item?.title ?: it.articleId),
                        practicedAtMs = it.lastPracticedAtMs,
                    )
                },
            )
        }
    }
}
