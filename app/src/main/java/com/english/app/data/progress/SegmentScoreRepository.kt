package com.english.app.data.progress

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SegmentScore

/**
 * 句子评测存档仓库：读写分离，写失败只记录不影响跟读。
 * 本版只写不读（历史恢复展示已移除），读取方法保留给后续统计。
 */
interface SegmentScoreRepository {

    fun get(articleId: String, segmentIndex: Int): SegmentScore?

    fun loadForArticle(articleId: String): List<SegmentScore>

    fun save(score: SegmentScore)
}

class DefaultSegmentScoreRepository(
    private val store: SegmentScoreStore,
) : SegmentScoreRepository {

    override fun get(articleId: String, segmentIndex: Int): SegmentScore? =
        try {
            store.get(articleId, segmentIndex)
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取评分失败: $articleId#$segmentIndex", e)
            null
        }

    override fun loadForArticle(articleId: String): List<SegmentScore> =
        try {
            store.loadForArticle(articleId)
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取评分列表失败: $articleId", e)
            emptyList()
        }

    override fun save(score: SegmentScore) {
        try {
            store.save(score)
        } catch (e: SQLiteException) {
            // 评分是附加能力：写盘失败只丢历史分数，不能把跟读流程打断。
            Log.w(TAG, "写入评分失败: ${score.articleId}#${score.segmentIndex}", e)
        }
    }

    private companion object {
        const val TAG = "SegmentScoreRepository"
    }
}

fun segmentScoreRepository(context: Context): SegmentScoreRepository =
    DefaultSegmentScoreRepository(
        SqliteSegmentScoreStore(LibraryDatabase(context.applicationContext)),
    )
