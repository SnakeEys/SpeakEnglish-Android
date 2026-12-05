package com.english.app.data.wordbook

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SavedWord

/** `saved_words` 的读写口；`word` 主键去重。 */
interface SavedWordStore {

    fun loadAll(): List<SavedWord>

    /** 已存在则忽略（重复收藏不插重复行）。 */
    fun insertIgnore(word: SavedWord)

    /** 覆盖写（导入合并用；调用方已按去重规则裁决）。 */
    fun upsert(word: SavedWord)

    fun delete(word: String)

    fun clearAll()

    /** 只回填空释义，不覆盖用户已有快照；返回更新行数。 */
    fun updateMeaningIfEmpty(word: String, meaning: String): Int
}

class SqliteSavedWordStore(private val helper: LibraryDatabase) : SavedWordStore {

    override fun loadAll(): List<SavedWord> {
        val items = mutableListOf<SavedWord>()
        helper.readableDatabase.query(
            LibraryDatabase.SAVED_WORD_TABLE_NAME,
            COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_CREATED_AT_MS ASC, $COLUMN_WORD ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += readRow(cursor)
            }
        }
        return items
    }

    override fun insertIgnore(word: SavedWord) {
        write(word, SQLiteDatabase.CONFLICT_IGNORE)
    }

    override fun upsert(word: SavedWord) {
        write(word, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun write(word: SavedWord, conflict: Int) {
        val values = ContentValues().apply {
            put(COLUMN_WORD, word.word)
            put(COLUMN_IPA_GB, word.ipaGb)
            put(COLUMN_IPA_US, word.ipaUs)
            put(COLUMN_MEANING, word.meaning)
            if (word.sourceArticleId == null) {
                putNull(COLUMN_SOURCE_ARTICLE_ID)
            } else {
                put(COLUMN_SOURCE_ARTICLE_ID, word.sourceArticleId)
            }
            put(COLUMN_CREATED_AT_MS, word.createdAtMs)
        }
        try {
            helper.writableDatabase.insertWithOnConflict(
                LibraryDatabase.SAVED_WORD_TABLE_NAME,
                null,
                values,
                conflict,
            )
        } catch (e: SQLiteConstraintException) {
            Log.w(TAG, "收藏单词冲突: ${word.word}", e)
        }
    }

    override fun delete(word: String) {
        helper.writableDatabase.delete(
            LibraryDatabase.SAVED_WORD_TABLE_NAME,
            "$COLUMN_WORD = ?",
            arrayOf(word.lowercase()),
        )
    }

    override fun clearAll() {
        helper.writableDatabase.delete(LibraryDatabase.SAVED_WORD_TABLE_NAME, null, null)
    }

    override fun updateMeaningIfEmpty(word: String, meaning: String): Int {
        if (meaning.isBlank()) return 0
        val values = ContentValues().apply { put(COLUMN_MEANING, meaning) }
        return helper.writableDatabase.update(
            LibraryDatabase.SAVED_WORD_TABLE_NAME,
            values,
            "$COLUMN_WORD = ? AND $COLUMN_MEANING = ''",
            arrayOf(word.lowercase()),
        )
    }

    private fun readRow(cursor: Cursor): SavedWord = SavedWord(
        word = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_WORD)),
        ipaGb = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_IPA_GB)),
        ipaUs = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_IPA_US)),
        meaning = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MEANING)),
        sourceArticleId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SOURCE_ARTICLE_ID)),
        createdAtMs = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT_MS)),
    )

    private companion object {
        const val TAG = "SavedWordStore"
        const val COLUMN_WORD = "word"
        const val COLUMN_IPA_GB = "ipa_gb"
        const val COLUMN_IPA_US = "ipa_us"
        const val COLUMN_MEANING = "meaning"
        const val COLUMN_SOURCE_ARTICLE_ID = "source_article_id"
        const val COLUMN_CREATED_AT_MS = "created_at_ms"

        val COLUMNS = arrayOf(
            COLUMN_WORD,
            COLUMN_IPA_GB,
            COLUMN_IPA_US,
            COLUMN_MEANING,
            COLUMN_SOURCE_ARTICLE_ID,
            COLUMN_CREATED_AT_MS,
        )
    }
}

/** 单词本仓库：读写失败不阻断跟读与发音。 */
interface SavedWordRepository {

    fun loadAll(): List<SavedWord>

    fun save(word: SavedWord)

    fun delete(word: String)

    fun isSaved(word: String): Boolean

    fun clearAll()

    fun updateMeaningIfEmpty(word: String, meaning: String)
}

class DefaultSavedWordRepository(
    private val store: SavedWordStore,
) : SavedWordRepository {

    override fun loadAll(): List<SavedWord> =
        try {
            store.loadAll()
        } catch (e: SQLiteException) {
            Log.w(TAG, "读取单词本失败", e)
            emptyList()
        }

    override fun save(word: SavedWord) {
        try {
            store.insertIgnore(word.copy(word = word.word.lowercase()))
        } catch (e: SQLiteException) {
            Log.w(TAG, "收藏单词失败: ${word.word}", e)
        }
    }

    override fun delete(word: String) {
        try {
            store.delete(word)
        } catch (e: SQLiteException) {
            Log.w(TAG, "删除收藏失败: $word", e)
        }
    }

    override fun isSaved(word: String): Boolean =
        loadAll().any { it.word == word.lowercase() }

    override fun clearAll() {
        try {
            store.clearAll()
        } catch (e: SQLiteException) {
            Log.w(TAG, "清空单词本失败", e)
        }
    }

    override fun updateMeaningIfEmpty(word: String, meaning: String) {
        try {
            store.updateMeaningIfEmpty(word, meaning)
        } catch (e: SQLiteException) {
            Log.w(TAG, "回填释义失败: $word", e)
        }
    }

    private companion object {
        const val TAG = "SavedWordRepository"
    }
}

fun savedWordRepository(context: android.content.Context): SavedWordRepository =
    DefaultSavedWordRepository(
        SqliteSavedWordStore(LibraryDatabase(context.applicationContext)),
    )