package com.english.app.data.progress

import com.english.app.domain.model.ArticleProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ArticleProgressRepositoryTest {

    private val store = FakeArticleProgressStore()
    private val repository = DefaultArticleProgressRepository(store)

    @Test
    fun save_thenGet_roundTripsAllFields() {
        val progress = ArticleProgress(
            articleId = "a1",
            lastSegmentIndex = 3,
            lastPositionMs = 1234L,
            completed = false,
            lastPracticedAtMs = 1000L,
            completedAtMs = null,
        )
        repository.save(progress)

        assertEquals(progress, repository.get("a1"))
    }

    @Test
    fun reset_preservesRowAndClearsCompletionAndPosition() {
        repository.save(
            ArticleProgress("a1", 4, 900L, completed = true, 1000L, 1100L),
        )

        repository.reset("a1", practicedAtMs = 2000L, totalSegments = 6)

        val reset = requireNotNull(repository.get("a1"))
        assertEquals("a1", reset.articleId)
        assertEquals(0, reset.lastSegmentIndex)
        assertEquals(0L, reset.lastPositionMs)
        assertFalse(reset.completed)
        assertNull(reset.completedAtMs)
        assertEquals(2000L, reset.lastPracticedAtMs)
        assertEquals(6, reset.totalSegments)
        assertEquals(1, store.rowCount())
    }

    @Test
    fun reset_missingRow_insertsZeroedRow() {
        repository.reset("a9", practicedAtMs = 500L, totalSegments = 4)

        val row = requireNotNull(repository.get("a9"))
        assertEquals(ArticleProgress("a9", 0, 0L, false, 500L, null, 4), row)
    }

    @Test
    fun latestInProgress_returnsNull_whenNoProgress() {
        assertNull(repository.latestInProgress())
    }

    @Test
    fun latestInProgress_tiesBreakByArticleIdAsc() {
        repository.save(ArticleProgress("b", 0, 0L, false, 100L, null))
        repository.save(ArticleProgress("a", 0, 0L, false, 100L, null))

        assertEquals("a", repository.latestInProgress()?.articleId)
    }

    @Test
    fun latestInProgress_ignoresCompleted() {
        repository.save(ArticleProgress("done", 2, 0L, true, 300L, 300L))
        repository.save(ArticleProgress("active", 1, 0L, false, 200L, null))

        assertEquals("active", repository.latestInProgress()?.articleId)
    }

    @Test
    fun reset_makesCompletedArticleInProgress() {
        repository.save(ArticleProgress("a1", 2, 0L, true, 100L, 100L))

        assertEquals(setOf("a1"), repository.completedIds())

        repository.reset("a1", practicedAtMs = 200L, totalSegments = 3)

        assertEquals(emptySet<String>(), repository.completedIds())
        assertEquals(setOf("a1"), repository.inProgressIds())
    }
}
