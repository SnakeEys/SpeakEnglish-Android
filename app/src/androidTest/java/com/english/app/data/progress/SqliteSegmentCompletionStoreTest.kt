package com.english.app.data.progress

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.SegmentCompletion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SqliteSegmentCompletionStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: SqliteSegmentCompletionStore
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = SqliteSegmentCompletionStore(database)
    }

    @After
    fun tearDown() {
        database.close()
        databaseFile.parentFile?.let { dir ->
            databaseFile.delete()
            dir.delete()
        }
    }

    @Test
    fun loadForArticle_returnsSortedRows() {
        store.markCompleted(SegmentCompletion("a1", 2, CompletionMode.RECORD, 30L))
        store.markCompleted(SegmentCompletion("a1", 0, CompletionMode.SCORE, 10L))
        store.markCompleted(SegmentCompletion("a2", 1, CompletionMode.SCORE, 20L))

        assertEquals(
            listOf(
                SegmentCompletion("a1", 0, CompletionMode.SCORE, 10L),
                SegmentCompletion("a1", 2, CompletionMode.RECORD, 30L),
            ),
            store.loadForArticle("a1"),
        )
    }

    @Test
    fun markCompleted_sameIndex_replacesRow() {
        store.markCompleted(SegmentCompletion("a1", 0, CompletionMode.RECORD, 10L))
        store.markCompleted(SegmentCompletion("a1", 0, CompletionMode.SCORE, 20L))

        val rows = store.loadForArticle("a1")
        assertEquals(1, rows.size)
        assertEquals(CompletionMode.SCORE, rows.single().mode)
        assertEquals(20L, rows.single().completedAtMs)
    }

    @Test
    fun loadForArticle_unknownMode_fallsBackToRecord() {
        database.writableDatabase.insertOrThrow(
            LibraryDatabase.SEGMENT_COMPLETION_TABLE_NAME,
            null,
            ContentValues().apply {
                put("article_id", "a1")
                put("segment_index", 1)
                put("mode", "FUTURE_MODE")
                put("completed_at_ms", 10L)
            },
        )

        assertEquals(CompletionMode.RECORD, store.loadForArticle("a1").single().mode)
    }

    @Test
    fun loadCounts_groupsByArticle() {
        store.markCompleted(SegmentCompletion("a1", 0, CompletionMode.SCORE, 10L))
        store.markCompleted(SegmentCompletion("a1", 1, CompletionMode.RECORD, 20L))
        store.markCompleted(SegmentCompletion("a2", 0, CompletionMode.SCORE, 30L))

        assertEquals(mapOf("a1" to 2, "a2" to 1), store.loadCounts())
    }

    @Test
    fun clearForArticle_removesOnlyTargetArticle() {
        store.markCompleted(SegmentCompletion("a1", 0, CompletionMode.SCORE, 10L))
        store.markCompleted(SegmentCompletion("a2", 0, CompletionMode.SCORE, 10L))

        store.clearForArticle("a1")

        assertTrue(store.loadForArticle("a1").isEmpty())
        assertEquals(1, store.loadForArticle("a2").size)
    }
}
