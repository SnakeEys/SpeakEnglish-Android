package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceWordHighlighterTest {

    @Test
    fun highlights_alignsCaseInsensitiveWordsAndSkipsTrailingPunctuation() {
        val text = "I am fine, thank you"
        val words = listOf(
            WordScoreView("i", 95, ScoreBand.EXCELLENT),
            WordScoreView("am", 85, ScoreBand.GOOD),
            WordScoreView("fine,", 75, ScoreBand.FAIR),
            WordScoreView("thank", 65, ScoreBand.WEAK),
            WordScoreView("you", 40, ScoreBand.POOR),
        )

        val highlights = SentenceWordHighlighter.highlights(text, words)

        assertEquals(5, highlights.size)
        assertEquals(
            listOf("I", "am", "fine", "thank", "you"),
            highlights.map { text.substring(it.start, it.end) },
        )
        assertEquals(
            listOf(
                ScoreBand.EXCELLENT,
                ScoreBand.GOOD,
                ScoreBand.FAIR,
                ScoreBand.WEAK,
                ScoreBand.POOR,
            ),
            highlights.map { it.band },
        )
        assertEquals("逗号不应被包含", text.indexOf(','), highlights[2].end)
    }

    @Test
    fun highlights_punctuationOnlyTokenGetsNoColorAndKeepsAlignment() {
        val text = "hello — world"
        val words = listOf(
            WordScoreView("hello", 95, ScoreBand.EXCELLENT),
            WordScoreView("—", 50, ScoreBand.POOR),
            WordScoreView("world", 85, ScoreBand.GOOD),
        )

        val highlights = SentenceWordHighlighter.highlights(text, words)

        assertEquals(
            listOf("hello", "world"),
            highlights.map { text.substring(it.start, it.end) },
        )
    }

    @Test
    fun highlights_keepsInternalApostrophe() {
        val text = "don't go"
        val words = listOf(
            WordScoreView("don't", 95, ScoreBand.EXCELLENT),
            WordScoreView("go", 85, ScoreBand.GOOD),
        )

        val highlights = SentenceWordHighlighter.highlights(text, words)

        assertEquals(2, highlights.size)
        assertEquals("don't", text.substring(highlights[0].start, highlights[0].end))
    }

    @Test
    fun highlights_unmatchedWordsGetNoColor() {
        val text = "hello world"
        val words = listOf(
            WordScoreView("goodbye", 95, ScoreBand.EXCELLENT),
            WordScoreView("earth", 85, ScoreBand.GOOD),
        )

        assertTrue(SentenceWordHighlighter.highlights(text, words).isEmpty())
    }

    @Test
    fun highlights_stopsAtShorterWordList() {
        val text = "a b c"
        val words = listOf(WordScoreView("a", 95, ScoreBand.EXCELLENT))

        val highlights = SentenceWordHighlighter.highlights(text, words)

        assertEquals(1, highlights.size)
        assertEquals("a", text.substring(highlights[0].start, highlights[0].end))
    }

    @Test
    fun highlights_emptyWordsReturnsEmpty() {
        assertTrue(SentenceWordHighlighter.highlights("hello", emptyList()).isEmpty())
        assertTrue(
            SentenceWordHighlighter.highlights(
                "",
                listOf(WordScoreView("hello", 95, ScoreBand.EXCELLENT)),
            ).isEmpty(),
        )
    }
}
