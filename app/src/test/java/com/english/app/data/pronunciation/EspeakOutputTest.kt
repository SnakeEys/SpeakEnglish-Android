package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.MissingPhonemeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EspeakOutputTest {

    @Test
    fun parse_stripsStressAndSplitsOnUnderscore() {
        assertEquals(listOf("θ", "ɔː", "t"), EspeakOutput.parse("θ_ˈɔː_t"))
        assertEquals(listOf("ɹ", "ɪ", "s", "iː", "v"), EspeakOutput.parse("ɹ_ɪ_'s_iː_v"))
        assertEquals(
            listOf("k", "ʌ", "m", "f", "t", "ə", "b", "əl"),
            EspeakOutput.parse("k_ʌ_m_f_t_ə_b_əl"),
        )
    }

    @Test
    fun parse_removesLanguageSwitchMarkers() {
        assertEquals(listOf("h", "ə", "l", "əʊ"), EspeakOutput.parse("(en)h_ə_l_ˈəʊ"))
    }

    @Test
    fun parse_dropsEmptyTokens() {
        assertEquals(listOf("w", "ɜː", "l", "d"), EspeakOutput.parse("_w__ɜː_l_d_-"))
        assertEquals(emptyList<String>(), EspeakOutput.parse(""))
    }

    @Test
    fun requireInVocab_rejectsUnknownPhoneme() {
        val error = assertThrows(MissingPhonemeException::class.java) {
            EspeakOutput.requireInVocab(listOf("θ", "ʁ"), setOf("θ", "ɔː"))
        }

        assertEquals("ʁ", error.phone)
        EspeakOutput.requireInVocab(listOf("θ", "ɔː"), setOf("θ", "ɔː"))
    }
}
