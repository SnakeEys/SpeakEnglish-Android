package com.english.app.data.library

import android.content.ContentValues
import android.database.Cursor
import com.english.app.domain.model.LibraryItem

/** `library_items` 的读写：整表替换写入、按日期倒序读取。 */
class LibraryItemStore(private val helper: LibraryDatabase) {

    fun replaceAll(items: List<LibraryItem>, fetchedAtMillis: Long) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            items.forEach { item ->
                val values = ContentValues().apply {
                    put(COLUMN_ID, item.id)
                    put(COLUMN_TITLE, item.title)
                    put(COLUMN_DATE, item.date)
                    put(COLUMN_CATEGORY, item.category)
                    put(COLUMN_CATEGORY_CN, item.categoryCn)
                    put(COLUMN_SOURCE_PAGE, item.sourcePage)
                    put(COLUMN_MP3_URL, item.mp3Url)
                    if (item.txtUrl == null) putNull(COLUMN_TXT_URL) else put(COLUMN_TXT_URL, item.txtUrl)
                    if (item.lrcUrl == null) putNull(COLUMN_LRC_URL) else put(COLUMN_LRC_URL, item.lrcUrl)
                    put(COLUMN_FETCHED_AT, fetchedAtMillis)
                }
                db.insertWithOnConflict(
                    LibraryDatabase.TABLE_NAME,
                    null,
                    values,
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun findById(id: String): LibraryItem? {
        helper.readableDatabase.query(
            LibraryDatabase.TABLE_NAME,
            COLUMNS,
            "$COLUMN_ID = ?",
            arrayOf(id),
            null,
            null,
            null,
            "1",
        ).use { cursor ->
            return if (cursor.moveToFirst()) readItem(cursor) else null
        }
    }

    fun loadAll(): List<LibraryItem> {
        val items = mutableListOf<LibraryItem>()
        helper.readableDatabase.query(
            LibraryDatabase.TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_DATE DESC, $COLUMN_ID ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readItem(cursor)
            }
        }
        return items
    }

    private fun readItem(cursor: Cursor): LibraryItem {
        val txtIndex = cursor.getColumnIndexOrThrow(COLUMN_TXT_URL)
        val lrcIndex = cursor.getColumnIndexOrThrow(COLUMN_LRC_URL)
        return LibraryItem(
            id = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TITLE)),
            date = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DATE)),
            category = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)),
            categoryCn = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CATEGORY_CN)),
            sourcePage = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SOURCE_PAGE)),
            mp3Url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MP3_URL)),
            txtUrl = if (cursor.isNull(txtIndex)) null else cursor.getString(txtIndex),
            lrcUrl = if (cursor.isNull(lrcIndex)) null else cursor.getString(lrcIndex),
        )
    }

    private companion object {
        const val COLUMN_ID = "id"
        const val COLUMN_TITLE = "title"
        const val COLUMN_DATE = "date"
        const val COLUMN_CATEGORY = "category"
        const val COLUMN_CATEGORY_CN = "category_cn"
        const val COLUMN_SOURCE_PAGE = "source_page"
        const val COLUMN_MP3_URL = "mp3_url"
        const val COLUMN_TXT_URL = "txt_url"
        const val COLUMN_LRC_URL = "lrc_url"
        const val COLUMN_FETCHED_AT = "fetched_at"

        val COLUMNS = arrayOf(
            COLUMN_ID,
            COLUMN_TITLE,
            COLUMN_DATE,
            COLUMN_CATEGORY,
            COLUMN_CATEGORY_CN,
            COLUMN_SOURCE_PAGE,
            COLUMN_MP3_URL,
            COLUMN_TXT_URL,
            COLUMN_LRC_URL,
            COLUMN_FETCHED_AT,
        )
    }
}
