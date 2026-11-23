package com.english.app.data.progress

import android.content.ContentValues
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.ArticleProgress

/** `article_shadowing_progress` 的 SQLite 实现：按 article_id 覆盖写入。 */
class SqliteArticleProgressStore(private val helper: LibraryDatabase) : ArticleProgressStore {

    override fun upsert(progress: ArticleProgress) {
        val values = ContentValues().apply {
            put(COLUMN_ARTICLE_ID, progress.articleId)
            put(COLUMN_LAST_SEGMENT_INDEX, progress.lastSegmentIndex)
            put(COLUMN_LAST_POSITION_MS, progress.lastPositionMs)
            put(COLUMN_COMPLETED, if (progress.completed) 1 else 0)
            put(COLUMN_LAST_PRACTICED_AT_MS, progress.lastPracticedAtMs)
            put(COLUMN_TOTAL_SEGMENTS, progress.totalSegments)
            if (progress.completedAtMs == null) {
                putNull(COLUMN_COMPLETED_AT_MS)
            } else {
                put(COLUMN_COMPLETED_AT_MS, progress.completedAtMs)
            }
        }
        helper.writableDatabase.insertWithOnConflict(
            LibraryDatabase.PROGRESS_TABLE_NAME,
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    override fun get(articleId: String): ArticleProgress? {
        helper.readableDatabase.query(
            LibraryDatabase.PROGRESS_TABLE_NAME,
            COLUMNS,
            "$COLUMN_ARTICLE_ID = ?",
            arrayOf(articleId),
            null,
            null,
            null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) readRow(cursor) else null
        }
    }

    override fun loadAll(): List<ArticleProgress> {
        val items = mutableListOf<ArticleProgress>()
        helper.readableDatabase.query(
            LibraryDatabase.PROGRESS_TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_LAST_PRACTICED_AT_MS DESC, $COLUMN_ARTICLE_ID ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    private fun readRow(cursor: android.database.Cursor): ArticleProgress {
        val completedAtIndex = cursor.getColumnIndexOrThrow(COLUMN_COMPLETED_AT_MS)
        return ArticleProgress(
            articleId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ARTICLE_ID)),
            lastSegmentIndex = cursor.getInt(
                cursor.getColumnIndexOrThrow(COLUMN_LAST_SEGMENT_INDEX),
            ),
            lastPositionMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_LAST_POSITION_MS)),
            completed = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_COMPLETED)) != 0,
            lastPracticedAtMs = cursor.getLong(
                cursor.getColumnIndexOrThrow(COLUMN_LAST_PRACTICED_AT_MS),
            ),
            completedAtMs = if (cursor.isNull(completedAtIndex)) null else cursor.getLong(completedAtIndex),
            totalSegments = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TOTAL_SEGMENTS)),
        )
    }

    private companion object {
        const val COLUMN_ARTICLE_ID = "article_id"
        const val COLUMN_LAST_SEGMENT_INDEX = "last_segment_index"
        const val COLUMN_LAST_POSITION_MS = "last_position_ms"
        const val COLUMN_COMPLETED = "completed"
        const val COLUMN_LAST_PRACTICED_AT_MS = "last_practiced_at_ms"
        const val COLUMN_COMPLETED_AT_MS = "completed_at_ms"
        const val COLUMN_TOTAL_SEGMENTS = "total_segments"

        val COLUMNS = arrayOf(
            COLUMN_ARTICLE_ID,
            COLUMN_LAST_SEGMENT_INDEX,
            COLUMN_LAST_POSITION_MS,
            COLUMN_COMPLETED,
            COLUMN_LAST_PRACTICED_AT_MS,
            COLUMN_COMPLETED_AT_MS,
            COLUMN_TOTAL_SEGMENTS,
        )
    }
}
