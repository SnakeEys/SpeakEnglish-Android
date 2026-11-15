package com.english.app.data.progress

import com.english.app.domain.model.LessonProgress

interface ProgressRepository {
    fun get(lessonId: String): LessonProgress?
    fun save(progress: LessonProgress)
}
