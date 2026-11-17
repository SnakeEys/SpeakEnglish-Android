package com.english.app.data.progress

import com.english.app.domain.model.ArticleProgress

/** 内存版进度表，行为与 `SqliteArticleProgressStore` 的 upsert/get 一致。 */
class FakeArticleProgressStore : ArticleProgressStore {

    private val rows = LinkedHashMap<String, ArticleProgress>()

    override fun upsert(progress: ArticleProgress) {
        rows[progress.articleId] = progress
    }

    override fun get(articleId: String): ArticleProgress? = rows[articleId]

    override fun loadAll(): List<ArticleProgress> =
        rows.values.sortedWith(
            compareByDescending<ArticleProgress> { it.lastPracticedAtMs }
                .thenBy { it.articleId },
        )

    fun rowCount(): Int = rows.size
}
