package com.english.app.domain.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTitleTest {

    @Test
    fun displayTitle_stripsDateAndCategorySegment() {
        assertEquals(
            "Wilbur and Orville Wright_ The First Airplane",
            LibraryTitle.displayTitle(
                "2025-03-18 [Health and Lifestyle] Wilbur and Orville Wright_ The First Airplane",
            ),
        )
    }

    @Test
    fun displayTitle_dateAndCategoryOnly() {
        assertEquals(
            "Sew and Knit",
            LibraryTitle.displayTitle("2025-03-15 [Ask a Teacher] Sew and Knit"),
        )
    }

    @Test
    fun displayTitle_withoutDateOrCategory_keepsText() {
        assertEquals("Plain Title", LibraryTitle.displayTitle("Plain Title"))
    }

    @Test
    fun displayTitle_dateOnly_stripsPrefix() {
        assertEquals("Lonely Date", LibraryTitle.displayTitle("2025-01-02 Lonely Date"))
    }

    @Test
    fun displayTitle_unclosedBracket_keepsBracketSegment() {
        assertEquals(
            "[Broken Title",
            LibraryTitle.displayTitle("2025-01-02 [Broken Title"),
        )
    }

    @Test
    fun displayTitle_everythingStripped_fallsBackToRaw() {
        assertEquals(
            "2025-01-02 [Cat]",
            LibraryTitle.displayTitle("2025-01-02 [Cat]"),
        )
    }
}
