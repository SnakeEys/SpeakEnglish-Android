package com.english.app.data.progress

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.PracticeEvent

/** 练习事件仓库：统计附加数据，读写失败不打断跟读。 */
interface PracticeEventRepository {

    fun append(event: PracticeEvent)

    fun loadForArticle(articleId: String): List<PracticeEvent>

    fun loadBetween(startMs: Long, endMs: Long): List<PracticeEvent>
}

class DefaultPracticeEventRepository(
    private val store: PracticeEventStore,
) : PracticeEventRepository {

    override fun append(event: PracticeEvent) {
        try {
            store.append(event)
        } catch (e: SQLiteException) {
            Log.w(TAG, "写入练习事件失败: ${event.articleId}/${event.type}", e)
        }
    }

    override fun loadForArticle(articleId: String): List<PracticeEvent> =
        try {
            store.loadForArticle(articleId)
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取练习事件失败: $articleId", e)
            emptyList()
        }

    override fun loadBetween(startMs: Long, endMs: Long): List<PracticeEvent> =
        try {
            store.loadBetween(startMs, endMs)
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取练习事件失败: $startMs..$endMs", e)
            emptyList()
        }

    private companion object {
        const val TAG = "PracticeEventRepository"
    }
}

fun practiceEventRepository(context: Context): PracticeEventRepository =
    DefaultPracticeEventRepository(
        SqlitePracticeEventStore(LibraryDatabase(context.applicationContext)),
    )
