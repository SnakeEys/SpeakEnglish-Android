package com.english.app.ui.shadowing

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.english.app.data.lesson.AssetLessonRepository
import com.english.app.data.lesson.LessonCatalogResult
import com.english.app.data.shadowing.ShadowingLoadResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ShadowingLessonItem(
    val id: String,
    val title: String,
    val level: String,
    val segmentCount: Int,
)

sealed interface ShadowingLessonListUiState {
    data object Loading : ShadowingLessonListUiState
    data object Error : ShadowingLessonListUiState
    data class Content(val items: List<ShadowingLessonItem>) : ShadowingLessonListUiState
}

class ShadowingLessonListViewModel(application: Application) : AndroidViewModel(application) {

    private val mutableState =
        MutableStateFlow<ShadowingLessonListUiState>(ShadowingLessonListUiState.Loading)
    val state: StateFlow<ShadowingLessonListUiState> = mutableState.asStateFlow()

    private val lessonRepository = AssetLessonRepository(application.assets)

    fun refresh() {
        if (mutableState.value !is ShadowingLessonListUiState.Content) {
            mutableState.value = ShadowingLessonListUiState.Loading
        }
        viewModelScope.launch {
            when (val catalog = lessonRepository.loadLessons()) {
                is LessonCatalogResult.Failure -> mutableState.value = ShadowingLessonListUiState.Error
                is LessonCatalogResult.Success -> {
                    val items = catalog.lessons.mapNotNull { lesson ->
                        if (lesson.shadowing == null) return@mapNotNull null
                        val segmentCount = when (val result = lessonRepository.loadShadowing(lesson)) {
                            is ShadowingLoadResult.Success -> result.segments.size
                            else -> 0
                        }
                        ShadowingLessonItem(
                            id = lesson.id,
                            title = lesson.title,
                            level = lesson.level,
                            segmentCount = segmentCount,
                        )
                    }
                    mutableState.value = ShadowingLessonListUiState.Content(items)
                }
            }
        }
    }
}
