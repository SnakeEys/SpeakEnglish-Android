package com.english.app.data.progress

import com.english.app.domain.model.ArticleProgress

/** `article_shadowing_progress` 的读写。 */
interface ArticleProgressStore {
    fun upsert(progress: ArticleProgress)

    fun get(articleId: String): ArticleProgress?

    fun loadAll(): List<ArticleProgress>
}
