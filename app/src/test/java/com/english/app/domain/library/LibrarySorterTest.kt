package com.english.app.domain.library

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySorterTest {

    @Test
    fun sort_movesCompletedToEnd_preservingOrderWithinGroups() {
        val items = listOf(
            item("a", "2025-03-19"),
            item("b", "2025-03-18"),
            item("c", "2025-03-17"),
            item("d", "2025-03-16"),
            item("e", "2025-03-15"),
        )
        val progress = mapOf(
            "b" to done("b"),
            "e" to done("e"),
            "c" to active("c"),
        )

        val sorted = LibrarySorter.sort(items, progress)

        assertEquals(listOf("a", "c", "d", "b", "e"), sorted.map { it.id })
    }

    @Test
    fun sort_withoutProgress_keepsInputOrder() {
        val items = listOf(
            item("a", "2025-03-19"),
            item("b", "2025-03-18"),
            item("c", "2025-03-18"),
            item("d", "2025-03-17"),
            item("e", "2025-03-16"),
        )

        assertEquals(items.map { it.id }, LibrarySorter.sort(items, emptyMap()).map { it.id })
    }

    private fun item(id: String, date: String) = LibraryItem(
        id = id,
        title = "title-$id",
        date = date,
        category = "Health-and-Lifestyle",
        categoryCn = "健康生活",
        sourcePage = "1",
        mp3Url = "https://example.com/$id.mp3",
        txtUrl = null,
        lrcUrl = null,
    )

    private fun done(id: String) = ArticleProgress(id, 3, 0L, true, 100L, 100L)

    private fun active(id: String) = ArticleProgress(id, 1, 0L, false, 100L, null)
}
