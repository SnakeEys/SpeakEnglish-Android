package com.english.app.domain.detail

import com.english.app.data.shadowing.LrcLine
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcHighlighterTest {

    @Test
    fun currentLineIndex_emptyLines_returnsMinusOne() {
        assertEquals(-1, LrcHighlighter.currentLineIndex(emptyList(), 5_000L))
    }

    @Test
    fun currentLineIndex_firstLineAtZero_returnsZero() {
        val lines = listOf(LrcLine(0L, "a"), LrcLine(1_000L, "b"))

        assertEquals(0, LrcHighlighter.currentLineIndex(lines, 0L))
    }

    @Test
    fun currentLineIndex_beforeFirstLine_returnsMinusOne() {
        val lines = listOf(LrcLine(1_000L, "a"), LrcLine(2_000L, "b"))

        assertEquals(-1, LrcHighlighter.currentLineIndex(lines, 999L))
    }

    @Test
    fun currentLineIndex_betweenLines_returnsPreviousLine() {
        val lines = listOf(LrcLine(0L, "a"), LrcLine(1_000L, "b"), LrcLine(2_000L, "c"))

        assertEquals(1, LrcHighlighter.currentLineIndex(lines, 1_999L))
    }

    @Test
    fun currentLineIndex_afterLastLine_returnsLastIndex() {
        val lines = listOf(LrcLine(0L, "a"), LrcLine(1_000L, "b"))

        assertEquals(1, LrcHighlighter.currentLineIndex(lines, 60_000L))
    }
}
