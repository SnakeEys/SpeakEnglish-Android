package com.english.app.ui.lessonlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.data.lesson.AssetLessonRepository
import com.english.app.data.lesson.LessonCatalogResult
import com.english.app.data.progress.SharedPreferencesProgressRepository
import com.english.app.domain.model.LessonProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LessonListItem(
    val id: String,
    val title: String,
    val level: String,
    val durationSeconds: Int,
    val progress: LessonProgress?,
)

sealed interface LessonListUiState {
    data object Loading : LessonListUiState
    data object Error : LessonListUiState
    data class Content(val items: List<LessonListItem>) : LessonListUiState
}

class LessonListViewModel(application: Application) : AndroidViewModel(application) {

    private val mutableState = MutableStateFlow<LessonListUiState>(LessonListUiState.Loading)
    val state: StateFlow<LessonListUiState> = mutableState.asStateFlow()

    private val lessonRepository = AssetLessonRepository(application.assets)
    private val progressRepository = SharedPreferencesProgressRepository.create(application)

    fun refresh() {
        if (mutableState.value !is LessonListUiState.Content) {
            mutableState.value = LessonListUiState.Loading
        }
        viewModelScope.launch {
            val result = lessonRepository.loadLessons()
            mutableState.value = when (result) {
                is LessonCatalogResult.Success -> LessonListUiState.Content(
                    result.lessons.map { lesson ->
                        LessonListItem(
                            id = lesson.id,
                            title = lesson.title,
                            level = lesson.level,
                            durationSeconds = lesson.durationSeconds,
                            progress = progressRepository.get(lesson.id),
                        )
                    },
                )
                is LessonCatalogResult.Failure -> LessonListUiState.Error
            }
        }
    }
}
