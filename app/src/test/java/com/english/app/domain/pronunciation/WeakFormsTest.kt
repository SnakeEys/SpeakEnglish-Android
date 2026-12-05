package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeakFormsTest {

    private val vocab = setOf("ə", "ð", "t", "v", "n", "f", "b", "z", "ɹ", "m", "k", "w", "h", "d", "j", "s")

    @Test
    fun weakForm_mapsFunctionWordsToSchwaForms() {
        assertEquals(listOf("ə"), WeakForms.weakFormOf("a", vocab))
        assertEquals(listOf("ð", "ə"), WeakForms.weakFormOf("the", vocab))
        assertEquals(listOf("t", "ə"), WeakForms.weakFormOf("to", vocab))
        assertEquals(listOf("ə", "v"), WeakForms.weakFormOf("of", vocab))
        assertEquals(listOf("ə", "n"), WeakForms.weakFormOf("and", vocab))
        assertEquals(listOf("f", "ɹ", "ə", "m"), WeakForms.weakFormOf("from", vocab))
    }

    @Test
    fun weakForm_isCaseInsensitive() {
        assertEquals(listOf("ð", "ə"), WeakForms.weakFormOf("The", vocab))
    }

    @Test
    fun weakForm_returnsNullForContentWords() {
        assertNull(WeakForms.weakFormOf("hello", vocab))
        assertNull(WeakForms.weakFormOf("VOA", vocab))
        assertNull(WeakForms.weakFormOf("December", vocab))
    }

    @Test
    fun weakForm_fallsBackWhenVocabMissesSymbol() {
        val narrow = setOf("ə", "t")
        assertNull(WeakForms.weakFormOf("the", narrow))
        assertEquals(listOf("ə"), WeakForms.weakFormOf("a", narrow))
    }
}