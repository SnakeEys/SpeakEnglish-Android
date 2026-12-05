package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormalizerTest {

    private fun spoken(raw: String): List<String> =
        TextNormalizer.normalizeForScoring(raw).tokens.map { it.spoken }

    @Test
    fun year_readsAsCenturyPairs() {
        assertEquals(listOf("nineteen ninety nine"), spoken("1999"))
        assertEquals(listOf("twenty twenty four"), spoken("2024"))
        assertEquals(listOf("nineteen hundred"), spoken("1900"))
        assertEquals(listOf("two thousand"), spoken("2000"))
        assertEquals(listOf("two thousand eight"), spoken("2008"))
        assertEquals(listOf("twenty twenty"), spoken("2020"))
    }

    @Test
    fun date_monthDayYear_expandsOrdinal() {
        val tokens = TextNormalizer.normalizeForScoring("December 4, 2024").tokens

        assertEquals(3, tokens.size)
        assertEquals("December", tokens[0].display)
        assertEquals("4", tokens[1].display)
        assertEquals("fourth", tokens[1].spoken)
        assertEquals("2024", tokens[2].display)
        assertEquals("twenty twenty four", tokens[2].spoken)
        assertEquals("4", "December 4, 2024".substring(tokens[1].spanStart, tokens[1].spanEnd))
    }

    @Test
    fun email_readsAtAndDot() {
        assertEquals(listOf("you at example dot com"), spoken("you@example.com"))
    }

    @Test
    fun acronym_readsLetterByLetter() {
        assertEquals(listOf("V O A"), spoken("VOA"))
        assertEquals(listOf("U S A"), spoken("USA"))
    }

    @Test
    fun punctuationOnly_andUrls_areDropped() {
        assertTrue(TextNormalizer.normalizeForScoring("... ,;: !?").tokens.isEmpty())
        assertTrue(TextNormalizer.normalizeForScoring("https://example.com/a?b=1").tokens.isEmpty())
    }

    @Test
    fun htmlAndMarkdown_leaveOnlyRealWords() {
        val tokens = TextNormalizer.normalizeForScoring("<b>**hello**</b> _world_")

        assertEquals(listOf("hello", "world"), tokens.tokens.map { it.display })
        assertEquals(listOf("hello", "world"), tokens.tokens.map { it.spoken })
    }

    @Test
    fun spans_mapBackToOriginalText() {
        val raw = "In 1999, VOA said: hello!"
        val tokens = TextNormalizer.normalizeForScoring(raw).tokens

        assertEquals(listOf("In", "1999", "VOA", "said", "hello"), tokens.map { it.display })
        for (token in tokens) {
            assertEquals(
                token.display,
                raw.substring(token.spanStart, token.spanEnd),
            )
        }
    }

    @Test
    fun plainNumbers_areLeftForEspeakExpansion() {
        assertEquals(listOf("42"), spoken("42"))
        assertEquals(listOf("3"), spoken("3"))
    }

    @Test
    fun nonYearFourDigitNumber_keepsDigits() {
        assertEquals(listOf("2150"), spoken("2150"))
    }

    @Test
    fun dottedAbbreviation_readsLetterByLetter() {
        assertEquals(listOf("a m"), spoken("a.m"))
        assertEquals(listOf("u s a"), spoken("U.S.A"))
    }
}