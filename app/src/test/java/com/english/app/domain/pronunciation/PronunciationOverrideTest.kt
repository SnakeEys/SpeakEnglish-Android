package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PronunciationOverrideTest {

    private val vocab = setOf("ɑː", "n", "s", "ə", "æ", "ɚ")

    @Test
    fun answerEnGb_returnsBritishOverride() {
        assertEquals(
            listOf("ɑː", "n", "s", "ə"),
            PronunciationOverride.phonesOf("answer", Accent.EnGb, vocab),
        )
    }

    @Test
    fun answer_enUsIsNotOverridden() {
        assertNull(PronunciationOverride.phonesOf("answer", Accent.EnUs, vocab))
    }

    @Test
    fun override_isCaseInsensitive() {
        assertEquals(
            listOf("ɑː", "n", "s", "ə"),
            PronunciationOverride.phonesOf("Answer", Accent.EnGb, vocab),
        )
    }

    @Test
    fun override_fallsBackWhenVocabMissesSymbol() {
        val narrow = vocab - "ɑː"
        assertNull(PronunciationOverride.phonesOf("answer", Accent.EnGb, narrow))
    }

    @Test
    fun override_returnsNullForUnknownWord() {
        assertNull(PronunciationOverride.phonesOf("hello", Accent.EnGb, vocab))
    }
}