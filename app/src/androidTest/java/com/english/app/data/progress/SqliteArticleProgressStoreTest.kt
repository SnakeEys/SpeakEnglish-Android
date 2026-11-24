package com.english.app.data.progress

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.ArticleProgress
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SqliteArticleProgressStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: SqliteArticleProgressStore
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = SqliteArticleProgressStore(database)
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
    fun upsert_thenGet_roundTripsAllFields() {
        val progress = ArticleProgress("a1", 2, 4321L, false, 1000L, null)

        store.upsert(progress)

        assertEquals(progress, store.get("a1"))
    }

    @Test
    fun upsert_completedRow_roundTripsCompletedAt() {
        val progress = ArticleProgress("a1", 7, 0L, true, 1000L, 1005L)

        store.upsert(progress)

        assertEquals(progress, store.get("a1"))
        assertNull(store.get("missing"))
    }

    @Test
    fun upsert_twice_sameId_keepsSingleRow() {
        store.upsert(ArticleProgress("a1", 0, 0L, false, 100L, null))
        store.upsert(ArticleProgress("a1", 3, 50L, false, 200L, null))

        val loaded = store.loadAll()
        assertEquals(1, loaded.size)
        assertEquals(3, loaded.single().lastSegmentIndex)
    }

    @Test
    fun reset_viaRepository_zeroesFields() {
        val repository = DefaultArticleProgressRepository(store)
        repository.save(ArticleProgress("a1", 4, 900L, true, 100L, 110L))

        repository.reset("a1", practicedAtMs = 500L, totalSegments = 8)

        val row = requireNotNull(repository.get("a1"))
        assertEquals(0, row.lastSegmentIndex)
        assertEquals(0L, row.lastPositionMs)
        assertEquals(false, row.completed)
        assertNull(row.completedAtMs)
        assertEquals(500L, row.lastPracticedAtMs)
        assertEquals(8, row.totalSegments)
    }

    @Test
    fun loadAll_ordersByLastPracticedDescThenIdAsc() {
        store.upsert(ArticleProgress("b", 0, 0L, false, 100L, null))
        store.upsert(ArticleProgress("a", 0, 0L, false, 100L, null))
        store.upsert(ArticleProgress("c", 0, 0L, false, 300L, null))

        assertEquals(listOf("c", "a", "b"), store.loadAll().map { it.articleId })
    }
}
