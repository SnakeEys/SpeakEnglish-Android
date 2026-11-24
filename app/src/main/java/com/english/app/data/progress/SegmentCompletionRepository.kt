package com.english.app.data.progress

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SegmentCompletion

/** 选段完成状态仓库：读写失败不打断跟读。 */
interface SegmentCompletionRepository {

    fun loadForArticle(articleId: String): List<SegmentCompletion>

    fun loadCounts(): Map<String, Int>

    fun markCompleted(completion: SegmentCompletion)

    fun clearForArticle(articleId: String)
}

class DefaultSegmentCompletionRepository(
    private val store: SegmentCompletionStore,
) : SegmentCompletionRepository {

    override fun loadForArticle(articleId: String): List<SegmentCompletion> =
        try {
            store.loadForArticle(articleId)
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取选段完成状态失败: $articleId", e)
            emptyList()
        }

    override fun loadCounts(): Map<String, Int> =
        try {
            store.loadCounts()
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取选段完成计数失败", e)
            emptyMap()
        }

    override fun markCompleted(completion: SegmentCompletion) {
        try {
            store.markCompleted(completion)
        } catch (e: SQLiteException) {
            Log.w(TAG, "写入选段完成状态失败: ${completion.articleId}#${completion.segmentIndex}", e)
        }
    }

    override fun clearForArticle(articleId: String) {
        try {
            store.clearForArticle(articleId)
        } catch (e: SQLiteException) {
            Log.w(TAG, "清空选段完成状态失败: $articleId", e)
        }
    }

    private companion object {
        const val TAG = "SegmentCompletionRepository"
    }
}

fun segmentCompletionRepository(context: Context): SegmentCompletionRepository =
    DefaultSegmentCompletionRepository(
        SqliteSegmentCompletionStore(LibraryDatabase(context.applicationContext)),
    )
