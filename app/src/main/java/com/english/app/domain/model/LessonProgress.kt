package com.english.app.domain.model

data class LessonProgress(
    val lessonId: String,
    val lastScorePercent: Int,
    val completedAtMillis: Long,
)
