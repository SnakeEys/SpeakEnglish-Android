package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SentenceReferenceBuilderTest {

    @Test
    fun build_skipsFailedWordsAndKeepsSpansAligned() {
        val built = SentenceReferenceBuilder.build(
            words = listOf("have", "a", "nice", "day"),
            spellings = listOf(
                listOf("h", "æ", "v"),
                null,
                listOf("n", "aɪ", "s"),
                listOf("d", "eɪ"),
            ),
        )!!

        assertEquals(listOf("have", "nice", "day"), built.words)
        assertEquals(
            listOf(
                listOf("h", "æ", "v"),
                listOf("n", "aɪ", "s"),
                listOf("d", "eɪ"),
            ),
            built.wordSpans.map { span -> built.phones.subList(span.first, span.last + 1) },
        )
        assertEquals(1, built.skippedWords)
    }

    @Test
    fun build_returnsNullWhenEveryWordFails() {
        assertNull(
            SentenceReferenceBuilder.build(
                words = listOf("2024", "VOA"),
                spellings = listOf(null, null),
            ),
        )
    }

    @Test
    fun build_keepsMultiWordSpellingAsOneTokenSpan() {
        val built = SentenceReferenceBuilder.build(
            words = listOf("2024"),
            spellings = listOf(listOf("t", "w", "ɛ", "n", "t", "i", "t", "w", "ɛ", "n", "t", "i", "f", "ɔː")),
        )!!

        assertEquals(1, built.words.size)
        assertEquals(14, built.wordSpans.single().count())
        assertEquals(0, built.skippedWords)
    }
}