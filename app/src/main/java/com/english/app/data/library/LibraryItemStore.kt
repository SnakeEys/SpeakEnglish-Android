package com.english.app.data.library

import android.content.ContentValues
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
            val idIndex = cursor.getColumnIndexOrThrow(COLUMN_ID)
            val titleIndex = cursor.getColumnIndexOrThrow(COLUMN_TITLE)
            val dateIndex = cursor.getColumnIndexOrThrow(COLUMN_DATE)
            val categoryIndex = cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)
            val categoryCnIndex = cursor.getColumnIndexOrThrow(COLUMN_CATEGORY_CN)
            val sourcePageIndex = cursor.getColumnIndexOrThrow(COLUMN_SOURCE_PAGE)
            val mp3Index = cursor.getColumnIndexOrThrow(COLUMN_MP3_URL)
            val txtIndex = cursor.getColumnIndexOrThrow(COLUMN_TXT_URL)
            val lrcIndex = cursor.getColumnIndexOrThrow(COLUMN_LRC_URL)
            while (cursor.moveToNext()) {
                items += LibraryItem(
                    id = cursor.getString(idIndex),
                    title = cursor.getString(titleIndex),
                    date = cursor.getString(dateIndex),
                    category = cursor.getString(categoryIndex),
                    categoryCn = cursor.getString(categoryCnIndex),
                    sourcePage = cursor.getString(sourcePageIndex),
                    mp3Url = cursor.getString(mp3Index),
                    txtUrl = if (cursor.isNull(txtIndex)) null else cursor.getString(txtIndex),
                    lrcUrl = if (cursor.isNull(lrcIndex)) null else cursor.getString(lrcIndex),
                )
            }
        }
        return items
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
