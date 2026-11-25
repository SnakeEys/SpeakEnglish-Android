package com.english.app.domain.library

import com.english.app.domain.model.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryDateOrderTest {

    @Test
    fun byDateDesc_ordersByDateDescending() {
        val items = listOf(
            item("b", "2025-03-18"),
            item("c", "2025-03-17"),
            item("a", "2025-03-19"),
        )

        assertEquals(
            listOf("a", "b", "c"),
            LibraryDateOrder.byDateDesc(items).map { it.id },
        )
    }

    @Test
    fun byDateDesc_keepsInputOrderForSameDate() {
        val items = listOf(
            item("b", "2025-03-18"),
            item("a", "2025-03-18"),
        )

        assertEquals(
            listOf("b", "a"),
            LibraryDateOrder.byDateDesc(items).map { it.id },
        )
    }

    @Test
    fun byDateDesc_emptyInput_returnsEmpty() {
        assertEquals(emptyList<LibraryItem>(), LibraryDateOrder.byDateDesc(emptyList()))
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
}
