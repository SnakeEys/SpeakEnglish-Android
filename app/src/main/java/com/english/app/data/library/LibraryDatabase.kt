package com.english.app.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** 内容库本地列表库：单表 `library_items`，整表覆盖写入。 */
class LibraryDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_TABLE)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    companion object {
        const val DATABASE_NAME = "library.db"
        const val DATABASE_VERSION = 1
        const val TABLE_NAME = "library_items"

        private const val CREATE_TABLE = """
            CREATE TABLE $TABLE_NAME (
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
    }
}
