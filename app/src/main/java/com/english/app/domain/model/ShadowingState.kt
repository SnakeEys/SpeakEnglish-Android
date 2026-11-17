package com.english.app.domain.model

/** 首页行、History 行与详情页共用的跟读状态。 */
enum class ShadowingState {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
    ;

    companion object {
        fun of(progress: ArticleProgress?): ShadowingState = when {
            progress == null -> NOT_STARTED
            progress.completed -> COMPLETED
            else -> IN_PROGRESS
        }
    }
}
