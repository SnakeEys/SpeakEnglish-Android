package com.english.app.data.progress

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.data.library.LibraryDatabase
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SqliteSegmentScoreStoreTest {

    private lateinit var database: LibraryDatabase
    private lateinit var store: SqliteSegmentScoreStore
    private lateinit var databaseFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        databaseFile = context.getDatabasePath(LibraryDatabase.DATABASE_NAME)
        context.deleteDatabase(LibraryDatabase.DATABASE_NAME)
        database = LibraryDatabase(context)
        store = SqliteSegmentScoreStore(database)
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
    fun save_thenGet_roundTripsAllFields() {
        val score = score(articleId = "a1", index = 2, sentenceScore = 84)

        store.save(score)

        assertEquals(score, store.get("a1", 2))
    }

    @Test
    fun get_unknownSegment_returnsNull() {
        assertNull(store.get("missing", 0))
    }

    @Test
    fun loadForArticle_ordersBySegmentIndexAndFiltersOtherArticles() {
        store.save(score(articleId = "a1", index = 2, sentenceScore = 60))
        store.save(score(articleId = "a1", index = 0, sentenceScore = 90))
        store.save(score(articleId = "a2", index = 1, sentenceScore = 70))

        val segments = store.loadForArticle("a1")

        assertEquals(listOf(0, 2), segments.map { it.segmentIndex })
        assertEquals(listOf(90, 60), segments.map { it.sentenceScore })
    }

    @Test
    fun save_sameSegment_overwritesInsteadOfDuplicating() {
        store.save(score(articleId = "a1", index = 0, sentenceScore = 55))
        store.save(score(articleId = "a1", index = 0, sentenceScore = 92))

        val segments = store.loadForArticle("a1")

        assertEquals(1, segments.size)
        assertEquals(92, segments.single().sentenceScore)
        assertEquals(ScoreBand.EXCELLENT, segments.single().band)
    }

    private fun score(articleId: String, index: Int, sentenceScore: Int): SegmentScore =
        SegmentScore(
            articleId = articleId,
            segmentIndex = index,
            sentenceScore = sentenceScore,
            band = ScoreBand.of(sentenceScore),
            words = listOf(
                WordScoreView("hello", sentenceScore, ScoreBand.of(sentenceScore)),
                WordScoreView("world", (sentenceScore - 10).coerceAtLeast(0), ScoreBand.of(sentenceScore - 10)),
            ),
            scoredAtMs = 1_700_000_000_000L + index,
        )
}
