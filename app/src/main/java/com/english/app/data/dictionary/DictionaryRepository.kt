package com.english.app.data.dictionary

import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File

/**
 * 查词仓库：原词 → 小写 → 简单词形还原，命中即返回；LRU 缓存 64 条（含未命中）。
 *
 * 词典文件缺失时返回 [LookupOutcome.NotReady]；安装前后由 [DictionaryManager] 负责关闭旧连接。
 */
class DictionaryRepository(
    private val filesDir: File,
    private val stateProvider: () -> DictionaryState = { DictionaryState.NotInstalled },
) {

    private var database: SQLiteDatabase? = null
    private var openedVersion: Int? = null
    private val cache = object : LinkedHashMap<String, String?>(
        INITIAL_CAPACITY, 0.75f, true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    fun lookup(word: String): LookupOutcome {
        if (!DictionaryFiles.isInstalled(filesDir)) {
            return LookupOutcome.NotReady(stateProvider())
        }
        val key = word.lowercase()
        if (cache.containsKey(key)) {
            return cache[key]?.let(LookupOutcome::Found) ?: LookupOutcome.NotFound
        }
        val db = openOrNull() ?: return LookupOutcome.NotReady(stateProvider())
        val meaning = DictionaryLemmas.candidates(key).firstNotNullOfOrNull { candidate ->
            queryMeaning(db, candidate)
        }
        cache[key] = meaning
        return meaning?.let(LookupOutcome::Found) ?: LookupOutcome.NotFound
    }

    /** 安装/更新前必须关闭连接，否则 SQLite 文件替换在某些设备上会失败。 */
    fun close() {
        database?.close()
        database = null
        openedVersion = null
        cache.clear()
    }

    private fun openOrNull(): SQLiteDatabase? {
        DictionaryFiles.dictionaryDir(filesDir).let { dir ->
            val version = DictionaryFiles.localVersion(filesDir) ?: return null
            if (database != null && openedVersion == version) return database
            close()
            return try {
                SQLiteDatabase.openDatabase(
                    DictionaryFiles.dbFile(dir).path,
                    null,
                    SQLiteDatabase.OPEN_READONLY,
                ).also {
                    database = it
                    openedVersion = version
                }
            } catch (e: Exception) {
                Log.w(TAG, "打开词典失败", e)
                null
            }
        }
    }

    private fun queryMeaning(db: SQLiteDatabase, word: String): String? = try {
        db.rawQuery("SELECT meaning FROM dictionary WHERE word = ?", arrayOf(word)).use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "查询词典失败: $word", e)
        null
    }

    private companion object {
        const val TAG = "DictionaryRepository"
        const val INITIAL_CAPACITY = 64
        const val MAX_CACHE_ENTRIES = 64
    }
}