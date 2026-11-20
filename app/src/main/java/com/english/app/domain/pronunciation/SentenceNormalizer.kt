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

/** 无法给出分数的原因。 */
enum class InvalidReason { TOO_SHORT, UNKNOWN }

/** 词级展示项：分数与档位一起给，UI 不再自行换算。 */
data class WordScoreView(val word: String, val score: Int, val band: ScoreBand)

/** 整句展示口径。[focusWord] 仅在总分低于 80 时给出最弱单词。 */
data class NormalizedSentence(
    val sentenceScore: Int,
    val band: ScoreBand,
    val words: List<WordScoreView>,
    val focusWord: WordScoreView?,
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

    private const val TOO_SHORT_MARK = "有效语音过短"

    fun normalize(result: SentenceResult): NormalizedOutcome {
        val candidates = listOf(result.enUs, result.enGb).filter { it.isValid }
        if (candidates.isEmpty()) return NormalizedOutcome.Invalid(reasonOf(result.reason))
        val block = candidates
            .filterIsInstance<AccentResult.ValidSentence>()
            .maxByOrNull { it.sentenceScore }
            ?: return NormalizedOutcome.Invalid(InvalidReason.UNKNOWN)
        val words = block.words.map { WordScoreView(it.word, it.score, ScoreBand.of(it.score)) }
        val band = ScoreBand.of(block.sentenceScore)
        return NormalizedOutcome.Scored(
            NormalizedSentence(
                sentenceScore = block.sentenceScore,
                band = band,
                words = words,
                focusWord = focusWordOf(words, band),
            ),
        )
    }

    /** 低于「良好」才提示重点练；80 分及以上不再挑刺。 */
    fun focusWordOf(words: List<WordScoreView>, band: ScoreBand): WordScoreView? =
        if (band.minScore >= ScoreBand.GOOD.minScore) null else words.minByOrNull { it.score }

    private fun reasonOf(reason: String?): InvalidReason =
        if (reason.orEmpty().contains(TOO_SHORT_MARK)) InvalidReason.TOO_SHORT else InvalidReason.UNKNOWN
}
