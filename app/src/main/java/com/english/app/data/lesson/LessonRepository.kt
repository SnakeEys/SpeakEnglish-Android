package com.english.app.data.lesson

import com.english.app.domain.model.Lesson

interface LessonRepository {
    suspend fun loadLessons(): LessonCatalogResult
}

sealed interface LessonCatalogResult {
    data class Success(val lessons: List<Lesson>) : LessonCatalogResult
    data class Failure(val error: LessonError) : LessonCatalogResult
}
