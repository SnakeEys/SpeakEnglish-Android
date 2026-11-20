package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.AccentResult
import com.english.app.domain.pronunciation.PhoneScore
import com.english.app.domain.pronunciation.SentenceResult
import com.english.app.domain.pronunciation.WordResult
import com.english.app.domain.pronunciation.WordScore
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentJsonTest {

    @Test
    fun word_serializesFieldsInReferenceOrder() {
        val result = WordResult(
            word = "thought",
            enGb = validWord(phones = listOf(phone("θ", -0.5, 10, 19))),
            enUs = validWord(phones = listOf(phone("θ", -6.0, emptyList()))),
            best = 88,
            reason = null,
        )

        val json = JsonParser.parseString(
            AssessmentJson.word(result, "w2v2-espeak-cv-ft-v1"),
        ).asJsonObject

        assertEquals(listOf("word", "en-gb", "en-us", "best"), json.keySet().toList())
        assertEquals("thought", json.get("word").asString)
        assertEquals(88, json.get("best").asInt)

        val gb = json.getAsJsonObject("en-gb")
        assertEquals(
            listOf("valid", "model_version", "speech_seconds", "phones", "word_score", "align_score"),
            gb.keySet().toList(),
        )
        assertEquals("w2v2-espeak-cv-ft-v1", gb.get("model_version").asString)
        assertEquals(2.5, gb.get("speech_seconds").asDouble, 0.0)
        assertEquals(73, gb.get("word_score").asInt)
        assertEquals(-12.3456, gb.get("align_score").asDouble, 0.01)

        val phone = gb.getAsJsonArray("phones")[0].asJsonObject
        assertEquals(
            listOf("phone", "gop", "score", "label", "frames"),
            phone.keySet().toList(),
        )
        assertEquals("θ", phone.get("phone").asString)
        assertEquals(-0.5, phone.get("gop").asDouble, 1e-9)
        assertEquals(88, phone.get("score").asInt)
        assertEquals("correct", phone.get("label").asString)
        assertEquals(2, phone.getAsJsonArray("frames").size())
        assertEquals(10, phone.getAsJsonArray("frames")[0].asInt)
        assertEquals(19, phone.getAsJsonArray("frames")[1].asInt)

        val us = json.getAsJsonObject("en-us")
        val usPhone = us.getAsJsonArray("phones")[0].asJsonObject
        assertEquals(0, usPhone.getAsJsonArray("frames").size())
        assertEquals("wrong", usPhone.get("label").asString)
    }

    @Test
    fun word_whenBothAccentsInvalidKeepsBestNullAndReason() {
        val result = WordResult(
            word = "world",
            enGb = AccentResult.Invalid("有效语音过短(0.10s)"),
            enUs = AccentResult.Invalid("有效语音过短(0.10s)"),
            best = null,
            reason = "有效语音过短(0.10s)",
        )

        val json = JsonParser.parseString(AssessmentJson.word(result, "v1")).asJsonObject

        assertEquals(listOf("word", "en-gb", "en-us", "best", "reason"), json.keySet().toList())
        assertTrue(json.get("best").isJsonNull)
        val gb = json.getAsJsonObject("en-gb")
        assertEquals(listOf("valid", "reason"), gb.keySet().toList())
        assertFalse(gb.get("valid").asBoolean)
        assertEquals("有效语音过短(0.10s)", gb.get("reason").asString)
    }

    @Test
    fun sentence_serializesWordsAndPhones() {
        val phones = listOf(
            phone("θ", -0.4, 5, 9, score = 90, label = "correct"),
            phone("ɔː", -3.0, 10, 14, score = 25, label = "ok-ish"),
        )
        val result = SentenceResult(
            text = "thought world",
            enGb = AccentResult.ValidSentence(
                speechSeconds = 1.234,
                words = listOf(
                    WordScore("thought", 57, listOf(5, 14), phones),
                ),
                sentenceScore = 57,
                alignScore = -20.777,
            ),
            enUs = AccentResult.Invalid("有效语音过短(0.05s)"),
            best = 57,
            reason = null,
        )

        val json = JsonParser.parseString(AssessmentJson.sentence(result)).asJsonObject

        assertEquals(listOf("text", "en-gb", "en-us", "best"), json.keySet().toList())
        assertEquals("thought world", json.get("text").asString)

        val gb = json.getAsJsonObject("en-gb")
        assertEquals(
            listOf("valid", "speech_seconds", "words", "sentence_score", "align_score"),
            gb.keySet().toList(),
        )
        assertEquals(1.23, gb.get("speech_seconds").asDouble, 0.0)
        assertEquals(-20.78, gb.get("align_score").asDouble, 0.0)

        val word = gb.getAsJsonArray("words")[0].asJsonObject
        assertEquals(listOf("word", "score", "frames", "phones"), word.keySet().toList())
        assertEquals(2, word.getAsJsonArray("frames").size())
        assertEquals(5, word.getAsJsonArray("frames")[0].asInt)
        assertEquals(14, word.getAsJsonArray("frames")[1].asInt)
        assertEquals(2, word.getAsJsonArray("phones").size())

        assertEquals(
            listOf("valid", "reason"),
            json.getAsJsonObject("en-us").keySet().toList(),
        )
    }

    private fun phone(
        symbol: String,
        gop: Double,
        first: Int,
        last: Int,
        score: Int = 88,
        label: String = "correct",
    ) = PhoneScore(symbol, gop, score, label, (first..last).toList())

    private fun phone(symbol: String, gop: Double, frames: List<Int>) =
        PhoneScore(symbol, gop, 0, "wrong", frames)

    private fun validWord(phones: List<PhoneScore>) = AccentResult.Valid(
        speechSeconds = 2.5,
        phones = phones,
        wordScore = 73,
        alignScore = -12.3456,
    )
}
