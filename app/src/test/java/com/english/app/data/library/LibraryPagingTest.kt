package com.english.app.data.library

import com.english.app.domain.model.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryPagingTest {

    private val items = (1..45).map { index ->
        item("item-$index", if (index % 3 == 0) "A" else "B")
    }

    @Test
    fun filter_null_keepsAllItemsInOrder() {
        assertEquals(items.map { it.id }, LibraryPaging.filter(items, null).map { it.id })
    }

    @Test
    fun filter_category_keepsOnlyMatchingItems() {
        val filtered = LibraryPaging.filter(items, "A")

        assertEquals(15, filtered.size)
        assertEquals(true, filtered.all { it.category == "A" })
    }

    @Test
    fun page_pagesAreContiguousWithoutDuplicatesOrGaps() {
        val first = LibraryPaging.page(items, 1)
        val two = LibraryPaging.page(items, 2)
        val three = LibraryPaging.page(items, 3)

        assertEquals(20, first.size)
        assertEquals(40, two.size)
        assertEquals(45, three.size)
        assertEquals(items.map { it.id }, three.map { it.id })
        assertEquals(5, three.size - two.size)
    }

    @Test
    fun page_zeroOrNegative_isEmpty() {
        assertEquals(emptyList<LibraryItem>(), LibraryPaging.page(items, 0))
        assertEquals(emptyList<LibraryItem>(), LibraryPaging.page(items, -1))
    }

    private fun item(id: String, category: String): LibraryItem {
        return LibraryItem(
            id = id,
            title = "Title $id",
            date = "2026-11-14",
            category = category,
            categoryCn = category,
            sourcePage = "https://example.com/$id",
            mp3Url = "https://cdn.example.com/$id.mp3",
            txtUrl = null,
            lrcUrl = null,
        )
    }
}
