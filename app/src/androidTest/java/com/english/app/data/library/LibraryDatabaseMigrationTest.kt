package com.english.app.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LibraryDatabaseMigrationTest {

    private lateinit var context: Context
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        databaseFile.parentFile?.mkdirs()
    }

    @After
    fun tearDown() {
        databaseFile.parentFile?.let { dir ->
            databaseFile.delete()
            dir.delete()
        }
    }

    @Test
    fun upgradeFromV1_keepsLibraryRowsAndAddsProgressTable() {
        createV1Database()

        val database = LibraryDatabase(context)
        val db = database.writableDatabase
        try {
            assertEquals(2, count(db, LibraryDatabase.TABLE_NAME))
            assertEquals(LibraryDatabase.DATABASE_VERSION, userVersion(db))
            assertTrue(progressTableExists(db))
            assertTrue(segmentScoreTableExists(db))
        } finally {
            database.close()
        }
    }

    @Test
    fun upgradeFromV2_createsSegmentScoresAndKeepsProgress() {
        createV2Database()

        val database = LibraryDatabase(context)
        val db = database.writableDatabase
        try {
            assertEquals(LibraryDatabase.DATABASE_VERSION, userVersion(db))
            assertTrue(segmentScoreTableExists(db))
            assertEquals(1, count(db, LibraryDatabase.PROGRESS_TABLE_NAME))
            assertEquals(2, count(db, LibraryDatabase.TABLE_NAME))
        } finally {
            database.close()
        }
    }

    private fun createV2Database() {
        val db = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
        try {
            db.execSQL(
                """
                CREATE TABLE ${LibraryDatabase.TABLE_NAME} (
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
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                    "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                    "VALUES ('a', 't1', '2025-03-19', 'c', 'cn', '1', 'https://e/a.mp3', 1)",
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                    "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                    "VALUES ('b', 't2', '2025-03-18', 'c', 'cn', '1', 'https://e/b.mp3', 1)",
            )
            db.execSQL(
                """
                CREATE TABLE ${LibraryDatabase.PROGRESS_TABLE_NAME} (
                    article_id TEXT PRIMARY KEY NOT NULL,
                    last_segment_index INTEGER NOT NULL,
                    last_position_ms INTEGER NOT NULL,
                    completed INTEGER NOT NULL,
                    last_practiced_at_ms INTEGER NOT NULL,
                    completed_at_ms INTEGER
                )
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.PROGRESS_TABLE_NAME} " +
                    "(article_id, last_segment_index, last_position_ms, completed, " +
                    "last_practiced_at_ms, completed_at_ms) VALUES ('a', 3, 1200, 0, 77, NULL)",
            )
            db.execSQL("PRAGMA user_version = 2")
        } finally {
            db.close()
        }
    }

    private fun createV1Database() {
        val db = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
        try {
            db.execSQL(
                """
                CREATE TABLE ${LibraryDatabase.TABLE_NAME} (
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
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                    "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                    "VALUES ('a', 't1', '2025-03-19', 'c', 'cn', '1', 'https://e/a.mp3', 1)",
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                    "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                    "VALUES ('b', 't2', '2025-03-18', 'c', 'cn', '1', 'https://e/b.mp3', 1)",
            )
            db.execSQL("PRAGMA user_version = 1")
        } finally {
            db.close()
        }
    }

    private fun count(db: SQLiteDatabase, table: String): Int =
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun userVersion(db: SQLiteDatabase): Int =
        db.rawQuery("PRAGMA user_version", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun progressTableExists(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(LibraryDatabase.PROGRESS_TABLE_NAME),
        ).use { cursor -> cursor.moveToFirst() }

    private fun segmentScoreTableExists(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(LibraryDatabase.SEGMENT_SCORE_TABLE_NAME),
        ).use { cursor -> cursor.moveToFirst() }
}
