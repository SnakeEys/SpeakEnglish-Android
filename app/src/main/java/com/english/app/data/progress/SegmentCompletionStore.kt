package com.english.app.data.progress

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.SegmentCompletion

/** `article_segment_completion` 的读写口。 */
interface SegmentCompletionStore {

    fun loadForArticle(articleId: String): List<SegmentCompletion>

    fun loadCounts(): Map<String, Int>

    /** 全表快照，供数据导出使用。 */
    fun loadAll(): List<SegmentCompletion>

    fun markCompleted(completion: SegmentCompletion)

    fun clearForArticle(articleId: String)
}

/** 主键 (article_id, segment_index)：同段重录只覆盖完成口径与时间。 */
class SqliteSegmentCompletionStore(private val helper: LibraryDatabase) : SegmentCompletionStore {

    override fun loadForArticle(articleId: String): List<SegmentCompletion> {
        val items = mutableListOf<SegmentCompletion>()
        helper.readableDatabase.query(
            LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME,
            COLUMNS,
            "$COLUMN_ARTICLE_ID = ?",
            arrayOf(articleId),
            null,
            null,
            "$COLUMN_SEGMENT_INDEX ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    override fun loadCounts(): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        helper.readableDatabase.rawQuery(
            "SELECT $COLUMN_ARTICLE_ID, COUNT(*) FROM " +
                "${LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME} GROUP BY $COLUMN_ARTICLE_ID",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                counts[cursor.getString(0)] = cursor.getInt(1)
            }
        }
        return counts
    }

    override fun loadAll(): List<SegmentCompletion> {
        val items = mutableListOf<SegmentCompletion>()
        helper.readableDatabase.query(
            LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_ARTICLE_ID ASC, $COLUMN_SEGMENT_INDEX ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    override fun markCompleted(completion: SegmentCompletion) {
        val values = ContentValues().apply {
            put(COLUMN_ARTICLE_ID, completion.articleId)
            put(COLUMN_SEGMENT_INDEX, completion.segmentIndex)
            put(COLUMN_MODE, completion.mode.name)
            put(COLUMN_COMPLETED_AT_MS, completion.completedAtMs)
        }
        helper.writableDatabase.insertWithOnConflict(
            LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    override fun clearForArticle(articleId: String) {
        helper.writableDatabase.delete(
            LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME,
            "$COLUMN_ARTICLE_ID = ?",
            arrayOf(articleId),
        )
    }

    private fun readRow(cursor: Cursor): SegmentCompletion {
        val mode = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MODE))
        return SegmentCompletion(
            articleId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ARTICLE_ID)),
            segmentIndex = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SEGMENT_INDEX)),
            mode = CompletionMode.entries.firstOrNull { it.name == mode }
                ?: CompletionMode.RECORD,
            completedAtMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_COMPLETED_AT_MS)),
        )
    }

    private companion object {
        const val COLUMN_ARTICLE_ID = "article_id"
        const val COLUMN_SEGMENT_INDEX = "segment_index"
        const val COLUMN_MODE = "mode"
        const val COLUMN_COMPLETED_AT_MS = "completed_at_ms"

        val COLUMNS = arrayOf(
            COLUMN_ARTICLE_ID,
            COLUMN_SEGMENT_INDEX,
            COLUMN_MODE,
            COLUMN_COMPLETED_AT_MS,
        )
    }
}
