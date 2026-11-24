package com.english.app.domain.model

/** 文章级跟读进度：位置、完成标记、总选段数与最近练习时间。 */
data class ArticleProgress(
    val articleId: String,
    val lastSegmentIndex: Int,
    val lastPositionMs: Long,
    val completed: Boolean,
    val lastPracticedAtMs: Long,
    val completedAtMs: Long?,
    val totalSegments: Int = 0,
)
