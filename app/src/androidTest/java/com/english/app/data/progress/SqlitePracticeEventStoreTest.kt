package com.english.app.data.progress

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SqlitePracticeEventStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: SqlitePracticeEventStore
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = SqlitePracticeEventStore(database)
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
    fun loadForArticle_ordersByTimeThenInsertion() {
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 1, 30L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 10L))
        store.append(PracticeEvent("a2", PracticeEventType.ARTICLE_COMPLETED, null, 20L))

        assertEquals(
            listOf(
                PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 10L),
                PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 1, 30L),
            ),
            store.loadForArticle("a1"),
        )
    }

    @Test
    fun loadForArticle_unknownType_skipsRow() {
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 10L))
        database.writableDatabase.insertOrThrow(
            LibraryDatabase.PRACTICE_EVENT_TABLE_NAME,
            null,
            ContentValues().apply {
                put("article_id", "a1")
                put("event_type", "FUTURE_EVENT")
                put("segment_index", 1)
                put("occurred_at_ms", 20L)
            },
        )

        assertEquals(1, store.loadForArticle("a1").size)
    }

    @Test
    fun append_keepsMultipleEventsPerSegment() {
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 10L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 20L))

        assertEquals(2, store.loadForArticle("a1").size)
    }

    @Test
    fun loadBetween_includesStartExcludesEndAndOrders() {
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 99L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 1, 100L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 2, 150L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 3, 199L))
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 4, 200L))

        assertEquals(
            listOf(100L, 150L, 199L),
            store.loadBetween(100L, 200L).map { it.occurredAtMs },
        )
    }

    @Test
    fun loadBetween_includesOtherArticles() {
        store.append(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 0, 120L))
        store.append(PracticeEvent("a2", PracticeEventType.ARTICLE_COMPLETED, null, 140L))

        assertEquals(
            listOf("a1", "a2"),
            store.loadBetween(100L, 200L).map { it.articleId },
        )
    }
}
