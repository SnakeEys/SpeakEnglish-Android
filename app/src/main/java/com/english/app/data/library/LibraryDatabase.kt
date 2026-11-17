package com.english.app.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** 内容库本地库：`library_items` 列表缓存 + `article_shadowing_progress` 跟读进度。 */
class LibraryDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_TABLE)
        db.execSQL(CREATE_PROGRESS_TABLE)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 增量迁移：保留已有列表缓存，只补建缺失的表。
        if (oldVersion < 1) db.execSQL(CREATE_TABLE)
        if (oldVersion < 2) db.execSQL(CREATE_PROGRESS_TABLE)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (newVersion < 2) db.execSQL("DROP TABLE IF EXISTS $PROGRESS_TABLE_NAME")
    }

    companion object {
        const val DATABASE_NAME = "library.db"
        const val DATABASE_VERSION = 2
        const val TABLE_NAME = "library_items"
        const val PROGRESS_TABLE_NAME = "article_shadowing_progress"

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
                completed_at_ms INTEGER
            )
        """
    }
}
