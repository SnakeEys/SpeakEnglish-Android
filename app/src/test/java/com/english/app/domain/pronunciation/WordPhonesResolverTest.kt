package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordPhonesResolverTest {

    private val vocab = setOf("ɑː", "n", "s", "ə", "æ", "ɚ", "eɪ")

    private val g2p = MapPhonemeProvider(
        mapOf(
            "answer" to mapOf(
                Accent.EnGb to listOf("a", "n", "s", "ə"),
                Accent.EnUs to listOf("æ", "n", "s", "ɚ"),
            ),
            "a" to mapOf(
                Accent.EnGb to listOf("eɪ"),
                Accent.EnUs to listOf("eɪ"),
            ),
        ),
    )

    private val resolver = WordPhonesResolver(g2p, vocab)

    @Test
    fun reference_overrideWinsOverG2p() {
        assertEquals(
            listOf("ɑː", "n", "s", "ə"),
            resolver.reference("answer", plainWord = true, accent = Accent.EnGb),
        )
    }

    @Test
    fun reference_usesG2pForAccentWithoutOverride() {
        assertEquals(
            listOf("æ", "n", "s", "ɚ"),
            resolver.reference("answer", plainWord = true, accent = Accent.EnUs),
        )
    }

    @Test
    fun reference_weakFormWinsOverG2p() {
        assertEquals(
            listOf("ə"),
            resolver.reference("a", plainWord = true, accent = Accent.EnGb),
        )
    }

    @Test
    fun reference_nonPlainWordGoesStraightToG2p() {
        assertEquals(
            listOf("eɪ"),
            resolver.reference("a", plainWord = false, accent = Accent.EnGb),
        )
    }

    @Test
    fun reference_propagatesG2pFailure() {
        val result = runCatching {
            resolver.reference("missing", plainWord = true, accent = Accent.EnGb)
        }
        assertTrue(result.exceptionOrNull() is MissingPhonemeException)
    }

    @Test
    fun display_functionWordShowsStrongAndWeak() {
        val forms = resolver.display("a", Accent.EnGb)
        assertEquals(listOf("eɪ"), forms.strong)
        assertEquals(listOf("ə"), forms.weak)
        assertEquals(IpaSource.ESPEAK, forms.source)
    }

    @Test
    fun display_answerEnGbComesFromOverride() {
        val forms = resolver.display("answer", Accent.EnGb)
        assertEquals(listOf("ɑː", "n", "s", "ə"), forms.strong)
        assertNull(forms.weak)
        assertEquals(IpaSource.OVERRIDE, forms.source)
    }

    @Test
    fun display_fallsBackToG2pWhenOverrideSymbolMissingFromVocab() {
        val narrow = WordPhonesResolver(g2p, vocab - "ɑː")
        val forms = narrow.display("answer", Accent.EnGb)
        assertEquals(listOf("a", "n", "s", "ə"), forms.strong)
        assertEquals(IpaSource.ESPEAK, forms.source)
    }

    @Test
    fun display_emptyStrongWhenG2pFails() {
        val forms = resolver.display("missing", Accent.EnGb)
        assertTrue(forms.strong.isEmpty())
        assertNull(forms.weak)
    }
}