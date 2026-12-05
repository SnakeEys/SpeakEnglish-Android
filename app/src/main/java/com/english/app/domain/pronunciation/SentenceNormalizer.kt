package com.english.app.domain.pronunciation

/** 五档分数带，`minScore` 为该档下限；`of` 向下取第一个满足的档。 */
enum class ScoreBand(val minScore: Int) {
    EXCELLENT(90),
    GOOD(80),
    FAIR(70),
    WEAK(60),
    POOR(0),
    ;

    companion object {
        fun of(score: Int): ScoreBand = entries.first { score >= it.minScore }
    }
}

/** 无法给出分数的原因；与 [PronunciationAssessor] 的失败标记一一对应。 */
enum class InvalidReason {
    TOO_SHORT,
    UNSUPPORTED_TEXT,
    G2P_FAILED,
    ALIGN_FAILED,
    UNKNOWN,
}

/** 音素展示项：与原始 [PhoneScore] 一一对应，UI 不再自行打分。 */
data class PhoneScoreView(
    val phone: String,
    val gop: Double,
    val score: Int,
    val label: String,
)

/** 词级展示项：分数与档位一起给；phones 为采用口音下的逐音素结果。 */
data class WordScoreView(
    val word: String,
    val score: Int,
    val band: ScoreBand,
    val spanStart: Int = -1,
    val spanEnd: Int = -1,
    val phones: List<PhoneScoreView> = emptyList(),
)

/** 双口音整句分：[enGb]/[enUs] 为 null 表示该口音本次不可评；[used] 是面板采用的口音。 */
data class AccentScores(val enGb: Int?, val enUs: Int?, val used: Accent)

/** 整句展示口径。[focusWord] 仅在总分低于 80 时给出最弱单词。 */
data class NormalizedSentence(
    val sentenceScore: Int,
    val band: ScoreBand,
    val words: List<WordScoreView>,
    val focusWord: WordScoreView?,
    /** 本次评分中因不可评被跳过、未参与计分的词数。 */
    val skippedWords: Int = 0,
    /** 采用口音与另一口音的整句分。 */
    val accents: AccentScores = AccentScores(null, null, Accent.EnUs),
)

sealed interface NormalizedOutcome {

    data class Scored(val sentence: NormalizedSentence) : NormalizedOutcome

    data class Invalid(val reason: InvalidReason) : NormalizedOutcome
}

/**
 * 把 [SentenceResult] 归一化成 UI 可直接渲染的展示口径（不暴露原始 JSON）。
 *
 * 口音选择固定：两个都有效取整句分较高者（同分取 en-US），只有一个有效取该个。
 * 参考文本由评测侧决定，这里只做口径收敛。
 */
object SentenceNormalizer {

    fun normalize(result: SentenceResult): NormalizedOutcome {
        val candidates = listOf(result.enUs, result.enGb).filter { it.isValid }
        if (candidates.isEmpty()) return NormalizedOutcome.Invalid(reasonOf(result.reason))
        val block = candidates
            .filterIsInstance<AccentResult.ValidSentence>()
            .maxByOrNull { it.sentenceScore }
            ?: return NormalizedOutcome.Invalid(InvalidReason.UNKNOWN)
        val words = block.words.map {
            WordScoreView(
                word = it.word,
                score = it.score,
                band = ScoreBand.of(it.score),
                spanStart = it.spanStart,
                spanEnd = it.spanEnd,
                phones = it.phones.map { phone ->
                    PhoneScoreView(
                        phone = phone.phone,
                        gop = phone.gop,
                        score = phone.score,
                        label = phone.label,
                    )
                },
            )
        }
        val band = ScoreBand.of(block.sentenceScore)
        val used = if (block === result.enUs) Accent.EnUs else Accent.EnGb
        return NormalizedOutcome.Scored(
            NormalizedSentence(
                sentenceScore = block.sentenceScore,
                band = band,
                words = words,
                focusWord = focusWordOf(words, band),
                skippedWords = block.skippedWords,
                accents = AccentScores(
                    enGb = (result.enGb as? AccentResult.ValidSentence)?.sentenceScore,
                    enUs = (result.enUs as? AccentResult.ValidSentence)?.sentenceScore,
                    used = used,
                ),
            ),
        )
    }

    /** 低于「良好」才提示重点练；80 分及以上不再挑刺。 */
    fun focusWordOf(words: List<WordScoreView>, band: ScoreBand): WordScoreView? =
        if (band.minScore >= ScoreBand.GOOD.minScore) null else words.minByOrNull { it.score }

    fun classify(reason: String?): InvalidReason {
        val text = reason.orEmpty()
        return when {
            text.contains(PronunciationAssessor.REASON_TOO_SHORT) -> InvalidReason.TOO_SHORT
            text.contains(PronunciationAssessor.REASON_UNSUPPORTED_TEXT) -> InvalidReason.UNSUPPORTED_TEXT
            text.contains(PronunciationAssessor.REASON_G2P_FAILED) -> InvalidReason.G2P_FAILED
            text.contains(PronunciationAssessor.REASON_ALIGN_FAILED) -> InvalidReason.ALIGN_FAILED
            else -> InvalidReason.UNKNOWN
        }
    }

    private fun reasonOf(reason: String?): InvalidReason = classify(reason)
}
