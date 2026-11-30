package com.english.app.data.progress

import android.content.ContentValues
import android.database.Cursor
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType

/** `practice_events` 的读写口。 */
interface PracticeEventStore {

    fun append(event: PracticeEvent)

    fun loadForArticle(articleId: String): List<PracticeEvent>

    fun loadBetween(startMs: Long, endMs: Long): List<PracticeEvent>

    /** 全表快照，按发生时间升序，供数据导出使用。 */
    fun loadAll(): List<PracticeEvent>
}

/** 追加写、按发生时间读；未知事件类型在读取时跳过。 */
class SqlitePracticeEventStore(private val helper: LibraryDatabase) : PracticeEventStore {

    override fun append(event: PracticeEvent) {
        val values = ContentValues().apply {
            put(COLUMN_ARTICLE_ID, event.articleId)
            put(COLUMN_EVENT_TYPE, event.type.name)
            if (event.segmentIndex == null) {
                putNull(COLUMN_SEGMENT_INDEX)
            } else {
                put(COLUMN_SEGMENT_INDEX, event.segmentIndex)
            }
            put(COLUMN_OCCURRED_AT_MS, event.occurredAtMs)
        }
        helper.writableDatabase.insertOrThrow(
            LibraryDatabase.PRACTICE_EVENT_TABLE_NAME,
            null,
            values,
        )
    }

    override fun loadForArticle(articleId: String): List<PracticeEvent> {
        val items = mutableListOf<PracticeEvent>()
        helper.readableDatabase.query(
            LibraryDatabase.PRACTICE_EVENT_TABLE_NAME,
            COLUMNS,
            "$COLUMN_ARTICLE_ID = ?",
            arrayOf(articleId),
            null,
            null,
            "$COLUMN_OCCURRED_AT_MS ASC, $COLUMN_ID ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor) ?: continue
            }
        }
        return items
    }

    override fun loadBetween(startMs: Long, endMs: Long): List<PracticeEvent> {
        val items = mutableListOf<PracticeEvent>()
        helper.readableDatabase.query(
            LibraryDatabase.PRACTICE_EVENT_TABLE_NAME,
            COLUMNS,
            "$COLUMN_OCCURRED_AT_MS >= ? AND $COLUMN_OCCURRED_AT_MS < ?",
            arrayOf(startMs.toString(), endMs.toString()),
            null,
            null,
            "$COLUMN_OCCURRED_AT_MS ASC, $COLUMN_ID ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor) ?: continue
            }
        }
        return items
    }

    override fun loadAll(): List<PracticeEvent> {
        val items = mutableListOf<PracticeEvent>()
        helper.readableDatabase.query(
            LibraryDatabase.PRACTICE_EVENT_TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_OCCURRED_AT_MS ASC, $COLUMN_ID ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor) ?: continue
            }
        }
        return items
    }

    private fun readRow(cursor: Cursor): PracticeEvent? {
        val typeName = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EVENT_TYPE))
        val type = PracticeEventType.entries.firstOrNull { it.name == typeName } ?: return null
        val segmentIndexAt = cursor.getColumnIndexOrThrow(COLUMN_SEGMENT_INDEX)
        return PracticeEvent(
            articleId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ARTICLE_ID)),
            type = type,
            segmentIndex = if (cursor.isNull(segmentIndexAt)) null else cursor.getInt(segmentIndexAt),
            occurredAtMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_OCCURRED_AT_MS)),
        )
    }

    private companion object {
        const val COLUMN_ID = "id"
        const val COLUMN_ARTICLE_ID = "article_id"
        const val COLUMN_EVENT_TYPE = "event_type"
        const val COLUMN_SEGMENT_INDEX = "segment_index"
        const val COLUMN_OCCURRED_AT_MS = "occurred_at_ms"

        val COLUMNS = arrayOf(
            COLUMN_ID,
            COLUMN_ARTICLE_ID,
            COLUMN_EVENT_TYPE,
            COLUMN_SEGMENT_INDEX,
            COLUMN_OCCURRED_AT_MS,
        )
    }
}
