package com.english.app.domain.progress

import com.english.app.domain.model.ArticleProgress

data class ShadowingResume(val index: Int, val positionMs: Long, val reset: Boolean)

object ShadowingProgressRules {

    /** 根据已存进度决定进入跟读时的分段与位置；已完成文章要求重置为第 1 段。 */
    fun resume(progress: ArticleProgress?, lastSegmentIndex: Int): ShadowingResume = when {
        progress == null -> ShadowingResume(0, 0L, false)
        progress.completed -> ShadowingResume(0, 0L, true)
        else -> ShadowingResume(
            index = progress.lastSegmentIndex.coerceIn(0, lastSegmentIndex.coerceAtLeast(0)),
            positionMs = progress.lastPositionMs,
            reset = false,
        )
    }
}
