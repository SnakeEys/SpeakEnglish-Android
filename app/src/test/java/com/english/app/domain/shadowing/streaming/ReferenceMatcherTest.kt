package com.english.app.domain.shadowing.streaming

import com.english.app.domain.pronunciation.WordTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceMatcherTest {

    private val sentence =
        "Wilbur and Orville Wright are the American inventors who made a small engine-powered flying machine."

    private fun matcher() = ReferenceMatcher(WordTokenizer.tokenize(sentence))

    @Test
    fun partialRevisionsCanGreenEarlierWords() {
        val matcher = matcher()
        assertEquals(listOf(2), matcher.onRecognized("orville", 0.9f))
        assertEquals(listOf(0), matcher.onRecognized("wilbur", 0.9f))
        assertEquals(listOf(1), matcher.onRecognized("and", 0.9f))
        assertTrue(matcher.greenWords.containsAll(listOf(0, 1, 2)))
    }

    @Test
    fun skippedWordStaysUncoloredWhileLaterWordsMatch() {
        val matcher = matcher()
        val words = sentence.lowercase().split(" ")
        for (word in words) {
            val normalized = word.trim('.', ',', '-')
            if (normalized == "inventors") continue
            matcher.onRecognized(normalized, 0.9f)
        }
        assertFalse(7 in matcher.greenWords)
        assertTrue(6 in matcher.greenWords)
        assertTrue(8 in matcher.greenWords)
        assertTrue(14 in matcher.greenWords)
    }

    @Test
    fun hyphenatedWordNeedsAllParts() {
        val matcher = matcher()
        assertTrue(matcher.onRecognized("engine", 0.9f).isEmpty())
        assertEquals(listOf(12), matcher.onRecognized("powered", 0.9f))
    }

    @Test
    fun lowConfidenceIsIgnored() {
        val matcher = matcher()
        assertTrue(matcher.onRecognized("wilbur", 0.2f).isEmpty())
        assertTrue(matcher.greenWords.isEmpty())
    }
}
