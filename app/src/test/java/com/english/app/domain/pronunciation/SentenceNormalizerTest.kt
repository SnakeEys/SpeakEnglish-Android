package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceNormalizerTest {

    @Test
    fun band_boundaries_matchFiveStepThresholds() {
        assertEquals(ScoreBand.EXCELLENT, ScoreBand.of(90))
        assertEquals(ScoreBand.GOOD, ScoreBand.of(89))
        assertEquals(ScoreBand.GOOD, ScoreBand.of(80))
        assertEquals(ScoreBand.FAIR, ScoreBand.of(79))
        assertEquals(ScoreBand.FAIR, ScoreBand.of(70))
        assertEquals(ScoreBand.WEAK, ScoreBand.of(69))
        assertEquals(ScoreBand.WEAK, ScoreBand.of(60))
        assertEquals(ScoreBand.POOR, ScoreBand.of(59))
        assertEquals(ScoreBand.POOR, ScoreBand.of(0))
    }

    @Test
    fun normalize_picksHigherScoringAccent() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = validSentence(score = 72, words = listOf("hello" to 72)),
                enUs = validSentence(score = 88, words = listOf("hello" to 88)),
            ),
        ) as NormalizedOutcome.Scored

        assertEquals(88, outcome.sentence.sentenceScore)
        assertEquals(ScoreBand.GOOD, outcome.sentence.band)
    }

    @Test
    fun normalize_tiePrefersEnUs() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = validSentence(score = 81, words = listOf("a" to 81)),
                enUs = validSentence(score = 81, words = listOf("b" to 81)),
            ),
        ) as NormalizedOutcome.Scored

        assertEquals(listOf("b"), outcome.sentence.words.map { it.word })
    }

    @Test
    fun normalize_givesNoFocusWordAtOrAbove80() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = validSentence(
                    score = 84,
                    words = listOf("say" to 91, "it" to 80, "loud" to 81),
                ),
                enUs = invalid("评测失败"),
            ),
        ) as NormalizedOutcome.Scored

        assertNull(outcome.sentence.focusWord)
    }

    @Test
    fun normalize_picksLowestScoringWordAsFocusBelow80() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = validSentence(
                    score = 75,
                    words = listOf("say" to 70, "it" to 55, "loud" to 96),
                ),
                enUs = invalid("评测失败"),
            ),
        ) as NormalizedOutcome.Scored

        assertEquals("it", outcome.sentence.focusWord?.word)
        assertEquals(ScoreBand.POOR, outcome.sentence.focusWord?.band)
    }

    @Test
    fun normalize_mapsTooShortReason() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = invalid("有效语音过短(0.10s)"),
                enUs = invalid("有效语音过短(0.10s)"),
            ),
        )

        assertEquals(
            NormalizedOutcome.Invalid(InvalidReason.TOO_SHORT),
            outcome,
        )
    }

    @Test
    fun normalize_bothAccentsInvalidWithoutTooShort_isUnknown() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(enGb = invalid("对齐失败"), enUs = invalid("对齐失败")),
        )

        assertEquals(NormalizedOutcome.Invalid(InvalidReason.UNKNOWN), outcome)
    }

    @Test
    fun normalize_mapsG2pFailedReason() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = invalid(PronunciationAssessor.REASON_G2P_FAILED),
                enUs = invalid(PronunciationAssessor.REASON_G2P_FAILED),
            ),
        )

        assertEquals(NormalizedOutcome.Invalid(InvalidReason.G2P_FAILED), outcome)
    }

    @Test
    fun normalize_mapsAlignFailedReason() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = invalid(PronunciationAssessor.REASON_ALIGN_FAILED),
                enUs = invalid(PronunciationAssessor.REASON_ALIGN_FAILED),
            ),
        )

        assertEquals(NormalizedOutcome.Invalid(InvalidReason.ALIGN_FAILED), outcome)
    }

    @Test
    fun normalize_mapsUnsupportedTextReason() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = invalid(PronunciationAssessor.REASON_UNSUPPORTED_TEXT),
                enUs = invalid(PronunciationAssessor.REASON_UNSUPPORTED_TEXT),
            ),
        )

        assertEquals(NormalizedOutcome.Invalid(InvalidReason.UNSUPPORTED_TEXT), outcome)
    }

    @Test
    fun normalize_keepsPhoneDetailsAndAccentScores() {
        val phones = listOf(
            PhoneScore("h", -1.0, 95, "correct", listOf(1, 2)),
            PhoneScore("ə", -3.5, 60, "wrong", listOf(3)),
        )
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = AccentResult.ValidSentence(
                    speechSeconds = 1.5,
                    words = listOf(WordScore("hello", 90, listOf(1, 3), phones)),
                    sentenceScore = 90,
                    alignScore = 0.9,
                ),
                enUs = AccentResult.ValidSentence(
                    speechSeconds = 1.5,
                    words = listOf(WordScore("hello", 85, listOf(1, 3), emptyList())),
                    sentenceScore = 85,
                    alignScore = 0.9,
                ),
            ),
        ) as NormalizedOutcome.Scored

        val word = outcome.sentence.words.single()
        assertEquals(2, word.phones.size)
        assertEquals("h", word.phones[0].phone)
        assertEquals(-1.0, word.phones[0].gop, 0.0001)
        assertEquals("wrong", word.phones[1].label)
        assertEquals(90, word.score)
        assertEquals(90, outcome.sentence.accents.enGb)
        assertEquals(85, outcome.sentence.accents.enUs)
        assertEquals(Accent.EnGb, outcome.sentence.accents.used)
    }

    @Test
    fun normalize_passesSkippedWordCount() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = AccentResult.ValidSentence(
                    speechSeconds = 1.5,
                    words = listOf(WordScore("have", 90, emptyList(), emptyList())),
                    sentenceScore = 90,
                    alignScore = 0.9,
                    skippedWords = 1,
                ),
                enUs = invalid(PronunciationAssessor.REASON_G2P_FAILED),
            ),
        ) as NormalizedOutcome.Scored

        assertEquals(1, outcome.sentence.skippedWords)
    }

    @Test
    fun normalize_wordLevelBlock_isUnknown() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = AccentResult.Valid(
                    speechSeconds = 1.0,
                    phones = emptyList(),
                    wordScore = 90,
                    alignScore = 1.0,
                ),
                enUs = invalid("评测失败"),
            ),
        )

        assertEquals(NormalizedOutcome.Invalid(InvalidReason.UNKNOWN), outcome)
    }

    @Test
    fun normalize_marksEveryWordBandFromItsScore() {
        val outcome = SentenceNormalizer.normalize(
            sentenceResult(
                enGb = validSentence(
                    score = 70,
                    words = listOf("a" to 95, "b" to 84, "c" to 71, "d" to 61, "e" to 20),
                ),
                enUs = invalid("评测失败"),
            ),
        ) as NormalizedOutcome.Scored

        val bands = outcome.sentence.words.map { it.band }
        assertEquals(
            listOf(
                ScoreBand.EXCELLENT,
                ScoreBand.GOOD,
                ScoreBand.FAIR,
                ScoreBand.WEAK,
                ScoreBand.POOR,
            ),
            bands,
        )
        assertTrue(outcome.sentence.focusWord?.word == "e")
    }

    private fun sentenceResult(
        enGb: AccentResult,
        enUs: AccentResult,
    ): SentenceResult {
        val scores = listOf(enGb, enUs).filterIsInstance<AccentResult.ValidSentence>()
            .map { it.sentenceScore }
        return SentenceResult(
            text = "say it loud",
            enGb = enGb,
            enUs = enUs,
            best = scores.maxOrNull(),
            reason = if (scores.isEmpty()) {
                (enGb as? AccentResult.Invalid)?.reason
            } else {
                null
            },
        )
    }

    private fun validSentence(score: Int, words: List<Pair<String, Int>>): AccentResult =
        AccentResult.ValidSentence(
            speechSeconds = 1.5,
            words = words.map { (word, wordScore) -> WordScore(word, wordScore, emptyList(), emptyList()) },
            sentenceScore = score,
            alignScore = 0.9,
        )

    private fun invalid(reason: String): AccentResult = AccentResult.Invalid(reason)
}
