package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 真实文章风格句子的回归：归一化 + 弱读表之后，交给 G2P 的每个词都必须是
 * 纯单词（无空白/标点残留），数字/年份/日期/邮箱/缩写有稳定读法。
 */
class ScoringTextRegressionTest {

    private val samples = listOf(
        "In 1999, VOA began broadcasting with a new microphone.",
        "The meeting is on December 4, 2024 at 9 a.m.",
        "Send your feedback to you@example.com before Friday.",
        "Have a nice day and thanks for listening.",
        "2024 was a year of change for the whole world.",
    )

    @Test
    fun regression_everySpokenWordIsClean() {
        for (sentence in samples) {
            val tokens = TextNormalizer.normalizeForScoring(sentence).tokens
            assertTrue("句子没有 token: $sentence", tokens.isNotEmpty())
            for (token in tokens) {
                assertTrue("空读音: ${token.display}", token.spoken.isNotBlank())
                val words = token.spoken.split(Regex("\\s+")).filter { it.isNotEmpty() }
                assertTrue("读音为空: ${token.display}", words.isNotEmpty())
                for (word in words) {
                    assertTrue(
                        "读音残留标点/空白: '$word'（${token.display}）",
                        word.all { it.isLetterOrDigit() || it == '\'' },
                    )
                }
            }
        }
    }

    @Test
    fun regression_spansCoverOriginalSentence() {
        for (sentence in samples) {
            for (token in TextNormalizer.normalizeForScoring(sentence).tokens) {
                assertTrue(token.spanStart in sentence.indices)
                assertTrue(token.spanEnd in (token.spanStart + 1)..sentence.length)
                assertEquals(token.display, sentence.substring(token.spanStart, token.spanEnd))
            }
        }
    }

    @Test
    fun regression_yearAndAcronymReadings() {
        val tokens = TextNormalizer.normalizeForScoring(
            "In 1999, VOA began broadcasting with a new microphone.",
        ).tokens

        assertEquals("nineteen ninety nine", tokens.first { it.display == "1999" }.spoken)
        assertEquals("V O A", tokens.first { it.display == "VOA" }.spoken)
        assertEquals("a", tokens.first { it.display == "a" }.spoken)
        assertEquals(listOf("ə"), WeakForms.weakFormOf("a", setOf("ə")))
    }

    @Test
    fun regression_dateAndEmailReadings() {
        val dateTokens = TextNormalizer.normalizeForScoring(
            "The meeting is on December 4, 2024 at 9 a.m.",
        ).tokens
        assertEquals("fourth", dateTokens.first { it.display == "4" }.spoken)
        assertEquals("twenty twenty four", dateTokens.first { it.display == "2024" }.spoken)

        val emailTokens = TextNormalizer.normalizeForScoring(
            "Send your feedback to you@example.com before Friday.",
        ).tokens
        assertEquals("you at example dot com", emailTokens.first { it.display == "you@example.com" }.spoken)
    }
}