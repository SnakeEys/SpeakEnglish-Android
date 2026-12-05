package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordTokenizerTest {

    @Test
    fun tokenize_keepsWordSpansAndDropsPunctuation() {
        val text = "Hello, world! -- 2024"
        val tokens = WordTokenizer.tokenize(text)

        assertEquals(listOf("Hello", "world", "2024"), tokens.map { it.word })
        for (token in tokens) {
            assertEquals(token.word, text.substring(token.spanStart, token.spanEnd))
        }
        assertTrue(tokens[0].isWordLike)
        assertTrue(tokens[1].isWordLike)
        assertFalse(tokens[2].isWordLike)
    }

    @Test
    fun tokenize_keepsInnerApostrophe() {
        val tokens = WordTokenizer.tokenize("Don't stop")

        assertEquals(listOf("Don't", "stop"), tokens.map { it.word })
        assertTrue(tokens[0].isWordLike)
    }

    @Test
    fun tokenize_punctuationOnlyTextIsEmpty() {
        assertTrue(WordTokenizer.tokenize("... ,;: !?").isEmpty())
        assertTrue(WordTokenizer.tokenize("").isEmpty())
    }

    @Test
    fun tokenize_emailStaysOneToken() {
        val tokens = WordTokenizer.tokenize("mail you@example.com now")

        assertEquals(listOf("mail", "you@example.com", "now"), tokens.map { it.word })
        assertTrue(tokens[1].isWordLike)
    }
}