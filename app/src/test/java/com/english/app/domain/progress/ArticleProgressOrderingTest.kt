package com.english.app.domain.progress

import com.english.app.domain.model.ArticleProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleProgressOrderingTest {

    @Test
    fun latestInProgress_sameMillis_returnsSmallestArticleId() {
        val all = listOf(
            ArticleProgress("z", 0, 0L, false, 1000L, null),
            ArticleProgress("a", 0, 0L, false, 1000L, null),
            ArticleProgress("m", 0, 0L, false, 1000L, null),
        )

        assertEquals("a", latestInProgress(all)?.articleId)
    }

    @Test
    fun latestInProgress_picksLargestPracticedAt() {
        val all = listOf(
            ArticleProgress("old", 0, 0L, false, 100L, null),
            ArticleProgress("new", 0, 0L, false, 900L, null),
        )

        assertEquals("new", latestInProgress(all)?.articleId)
    }
}
