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
            assertTrue(completionTableExists(db))
            assertTrue(practiceEventTableExists(db))
            assertTrue(progressHasTotalSegments(db))
            assertTrue(savedWordTableExists(db))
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
            assertTrue(completionTableExists(db))
            assertTrue(practiceEventTableExists(db))
            assertTrue(progressHasTotalSegments(db))
            assertEquals(1, count(db, LibraryDatabase.PROGRESS_TABLE_NAME))
            assertEquals(2, count(db, LibraryDatabase.TABLE_NAME))
        } finally {
            database.close()
        }
    }

    @Test
    fun upgradeFromV3_keepsProgressAndScoresAndSeedsCompletions() {
        createV3Database()

        val database = LibraryDatabase(context)
        val db = database.writableDatabase
        try {
            assertEquals(LibraryDatabase.DATABASE_VERSION, userVersion(db))
            assertEquals(2, count(db, LibraryDatabase.TABLE_NAME))
            assertEquals(1, count(db, LibraryDatabase.PROGRESS_TABLE_NAME))
            assertEquals(2, count(db, LibraryDatabase.SEGMENT_SCORE_TABLE_NAME))
            assertEquals(0, count(db, LibraryDatabase.PRACTICE_EVENT_TABLE_NAME))
            inProgressTotalSegments(db)
            assertEquals(2, count(db, LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME))
            db.rawQuery(
                "SELECT DISTINCT mode FROM ${LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME}",
                null,
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("SCORE", cursor.getString(0))
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun upgradeFromV4_addsSavedWordsTable() {
        val seed = LibraryDatabase(context)
        seed.writableDatabase.apply {
            execSQL("DROP TABLE IF EXISTS ${LibraryDatabase.SAVED_WORD_TABLE_NAME}")
            execSQL("PRAGMA user_version = 4")
        }
        seed.close()

        val database = LibraryDatabase(context)
        val db = database.writableDatabase
        try {
            assertEquals(LibraryDatabase.DATABASE_VERSION, userVersion(db))
            assertTrue(savedWordTableExists(db))
        } finally {
            database.close()
        }
    }

    private fun inProgressTotalSegments(db: SQLiteDatabase) {
        db.rawQuery(
            "SELECT total_segments FROM ${LibraryDatabase.PROGRESS_TABLE_NAME}",
            null,
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    private fun createV3Database() {
        val db = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
        try {
            db.execSQL(CREATE_LIBRARY_TABLE)
            db.execSQL(LIBRARY_ROW_A)
            db.execSQL(LIBRARY_ROW_B)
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
            db.execSQL(
                """
                CREATE TABLE ${LibraryDatabase.SEGMENT_SCORE_TABLE_NAME} (
                    article_id TEXT NOT NULL,
                    segment_index INTEGER NOT NULL,
                    sentence_score INTEGER NOT NULL,
                    band TEXT NOT NULL,
                    words_json TEXT NOT NULL,
                    scored_at_ms INTEGER NOT NULL,
                    PRIMARY KEY(article_id, segment_index)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.SEGMENT_SCORE_TABLE_NAME} " +
                    "(article_id, segment_index, sentence_score, band, words_json, scored_at_ms) " +
                    "VALUES ('a', 0, 80, 'GOOD', '[]', 101)",
            )
            db.execSQL(
                "INSERT INTO ${LibraryDatabase.SEGMENT_SCORE_TABLE_NAME} " +
                    "(article_id, segment_index, sentence_score, band, words_json, scored_at_ms) " +
                    "VALUES ('a', 2, 60, 'FAIR', '[]', 102)",
            )
            db.execSQL("PRAGMA user_version = 3")
        } finally {
            db.close()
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

    private fun completionTableExists(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME),
        ).use { cursor -> cursor.moveToFirst() }

    private fun practiceEventTableExists(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(LibraryDatabase.PRACTICE_EVENT_TABLE_NAME),
        ).use { cursor -> cursor.moveToFirst() }

    private fun savedWordTableExists(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(LibraryDatabase.SAVED_WORD_TABLE_NAME),
        ).use { cursor -> cursor.moveToFirst() }

    private fun progressHasTotalSegments(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "PRAGMA table_info(${LibraryDatabase.PROGRESS_TABLE_NAME})",
            null,
        ).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == "total_segments") return true
            }
            false
        }

    private companion object {
        val CREATE_LIBRARY_TABLE = """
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
        """.trimIndent()

        val LIBRARY_ROW_A =
            "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                "VALUES ('a', 't1', '2025-03-19', 'c', 'cn', '1', 'https://e/a.mp3', 1)"

        val LIBRARY_ROW_B =
            "INSERT INTO ${LibraryDatabase.TABLE_NAME} " +
                "(id, title, date, category, category_cn, source_page, mp3_url, fetched_at) " +
                "VALUES ('b', 't2', '2025-03-18', 'c', 'cn', '1', 'https://e/b.mp3', 1)"
    }
}
