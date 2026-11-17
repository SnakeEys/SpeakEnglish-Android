package com.english.app.data.progress

import android.content.Context
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.ArticleProgress

interface ArticleProgressRepository {
    fun get(articleId: String): ArticleProgress?

    fun loadAll(): Map<String, ArticleProgress>

    fun save(progress: ArticleProgress)

    /** 重新跟读：索引与位置归零、清除完成标记，保留 article_id 并刷新最近练习时间。 */
    fun reset(articleId: String, practicedAtMs: Long)

    fun completedIds(): Set<String>

    fun inProgressIds(): Set<String>

    fun latestInProgress(): ArticleProgress?
}

class DefaultArticleProgressRepository(
    private val store: ArticleProgressStore,
) : ArticleProgressRepository {

    override fun get(articleId: String): ArticleProgress? = store.get(articleId)

    override fun loadAll(): Map<String, ArticleProgress> =
        store.loadAll().associateBy { it.articleId }

    override fun save(progress: ArticleProgress) {
        store.upsert(progress)
    }

    override fun reset(articleId: String, practicedAtMs: Long) {
        val base = store.get(articleId) ?: ArticleProgress(
            articleId = articleId,
            lastSegmentIndex = 0,
            lastPositionMs = 0L,
            completed = false,
            lastPracticedAtMs = practicedAtMs,
            completedAtMs = null,
        )
        store.upsert(
            base.copy(
                lastSegmentIndex = 0,
                lastPositionMs = 0L,
                completed = false,
                lastPracticedAtMs = practicedAtMs,
                completedAtMs = null,
            ),
        )
    }

    override fun completedIds(): Set<String> =
        loadAll().values.filter { it.completed }.map { it.articleId }.toSet()

    override fun inProgressIds(): Set<String> =
        loadAll().values.filter { !it.completed }.map { it.articleId }.toSet()

    override fun latestInProgress(): ArticleProgress? =
        com.english.app.domain.progress.latestInProgress(store.loadAll())
}

fun articleProgressRepository(context: Context): ArticleProgressRepository =
    DefaultArticleProgressRepository(SqliteArticleProgressStore(LibraryDatabase(context.applicationContext)))
