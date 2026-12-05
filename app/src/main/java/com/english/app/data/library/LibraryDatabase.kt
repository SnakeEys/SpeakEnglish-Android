package com.english.app.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 内容库本地库：`library_items` 列表缓存 + `article_shadowing_progress` 跟读进度
 * + `segment_scores` 句子评测存档 + 选段完成状态 + 练习事件 + `saved_words` 单词本。
 */
class LibraryDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_TABLE)
        db.execSQL(CREATE_PROGRESS_TABLE)
        db.execSQL(CREATE_SEGMENT_SCORE_TABLE)
        db.execSQL(CREATE_SEGMENT_COMPLETION_TABLE)
        db.execSQL(CREATE_PRACTICE_EVENT_TABLE)
        db.execSQL(CREATE_PRACTICE_EVENT_INDEX)
        db.execSQL(CREATE_SAVED_WORD_TABLE)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 增量迁移：保留已有列表缓存与跟读成果，只补建缺失的表/列。
        if (oldVersion < 1) db.execSQL(CREATE_TABLE)
        if (oldVersion < 2) db.execSQL(CREATE_PROGRESS_TABLE)
        if (oldVersion < 3) db.execSQL(CREATE_SEGMENT_SCORE_TABLE)
        if (oldVersion < 4) {
            if (!hasColumn(db, PROGRESS_TABLE_NAME, "total_segments")) {
                db.execSQL(
                    "ALTER TABLE $PROGRESS_TABLE_NAME " +
                        "ADD COLUMN total_segments INTEGER NOT NULL DEFAULT 0",
                )
            }
            db.execSQL(CREATE_SEGMENT_COMPLETION_TABLE)
            db.execSQL(CREATE_PRACTICE_EVENT_TABLE)
            db.execSQL(CREATE_PRACTICE_EVENT_INDEX)
            // 已评分的选段视为已完成，保留历史用户成果。
            db.execSQL(
                """
                INSERT OR IGNORE INTO $SEGMENT_COMPLETION_TABLE_NAME
                    (article_id, segment_index, mode, completed_at_ms)
                SELECT article_id, segment_index, 'SCORE', scored_at_ms
                FROM $SEGMENT_SCORE_TABLE_NAME
                """.trimIndent(),
            )
        }
        if (oldVersion < 5) db.execSQL(CREATE_SAVED_WORD_TABLE)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (newVersion < 2) db.execSQL("DROP TABLE IF EXISTS $PROGRESS_TABLE_NAME")
        if (newVersion < 3) db.execSQL("DROP TABLE IF EXISTS $SEGMENT_SCORE_TABLE_NAME")
        if (newVersion < 4) {
            db.execSQL("DROP TABLE IF EXISTS $SEGMENT_COMPLETION_TABLE_NAME")
            db.execSQL("DROP TABLE IF EXISTS $PRACTICE_EVENT_TABLE_NAME")
        }
        if (newVersion < 5) db.execSQL("DROP TABLE IF EXISTS $SAVED_WORD_TABLE_NAME")
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean =
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) return true
            }
            false
        }

    companion object {
        const val DATABASE_NAME = "library.db"
        const val DATABASE_VERSION = 5
        const val TABLE_NAME = "library_items"
        const val PROGRESS_TABLE_NAME = "article_shadowing_progress"
        const val SEGMENT_SCORE_TABLE_NAME = "segment_scores"
        const val SEGMENT_COMPLETION_TABLE_NAME = "article_segment_completion"
        const val PRACTICE_EVENT_TABLE_NAME = "practice_events"
        const val SAVED_WORD_TABLE_NAME = "saved_words"

        private const val CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                date TEXT NOT NULL,
                category TEXT NOT NULL,
                category_cn TEXT NOT NULL,
                source_page TEXT NOT NULL,
                mp3_url TEXT NOT NULL,
                txt_url TEXT,
                lrc_url TEXT,
                fetched_at INTEGER NOT NULL
            )
        """

        private const val CREATE_PROGRESS_TABLE = """
            CREATE TABLE IF NOT EXISTS $PROGRESS_TABLE_NAME (
                article_id TEXT PRIMARY KEY NOT NULL,
                last_segment_index INTEGER NOT NULL,
                last_position_ms INTEGER NOT NULL,
                completed INTEGER NOT NULL,
                last_practiced_at_ms INTEGER NOT NULL,
                completed_at_ms INTEGER,
                total_segments INTEGER NOT NULL DEFAULT 0
            )
        """

        private const val CREATE_SEGMENT_SCORE_TABLE = """
            CREATE TABLE IF NOT EXISTS $SEGMENT_SCORE_TABLE_NAME (
                article_id TEXT NOT NULL,
                segment_index INTEGER NOT NULL,
                sentence_score INTEGER NOT NULL,
                band TEXT NOT NULL,
                words_json TEXT NOT NULL,
                scored_at_ms INTEGER NOT NULL,
                PRIMARY KEY(article_id, segment_index)
            )
        """

        private const val CREATE_SEGMENT_COMPLETION_TABLE = """
            CREATE TABLE IF NOT EXISTS $SEGMENT_COMPLETION_TABLE_NAME (
                article_id TEXT NOT NULL,
                segment_index INTEGER NOT NULL,
                mode TEXT NOT NULL,
                completed_at_ms INTEGER NOT NULL,
                PRIMARY KEY(article_id, segment_index)
            )
        """

        private const val CREATE_PRACTICE_EVENT_TABLE = """
            CREATE TABLE IF NOT EXISTS $PRACTICE_EVENT_TABLE_NAME (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                article_id TEXT NOT NULL,
                event_type TEXT NOT NULL,
                segment_index INTEGER,
                occurred_at_ms INTEGER NOT NULL
            )
        """

        private const val CREATE_PRACTICE_EVENT_INDEX = """
            CREATE INDEX IF NOT EXISTS index_practice_events_article_time
            ON $PRACTICE_EVENT_TABLE_NAME(article_id, occurred_at_ms)
        """

        /** 单词本：`word` 小写主键去重；音标与释义为收藏时快照。 */
        private const val CREATE_SAVED_WORD_TABLE = """
            CREATE TABLE IF NOT EXISTS $SAVED_WORD_TABLE_NAME (
                word TEXT PRIMARY KEY NOT NULL,
                ipa_gb TEXT NOT NULL DEFAULT '',
                ipa_us TEXT NOT NULL DEFAULT '',
                meaning TEXT NOT NULL DEFAULT '',
                source_article_id TEXT,
                created_at_ms INTEGER NOT NULL
            )
        """
    }
}
