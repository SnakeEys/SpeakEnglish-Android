package com.english.app.domain.pronunciation

/** 单音素成绩。[gop] 已按参考实现保留 3 位小数；[frames] 为完整帧号（升序）。 */
data class PhoneScore(
    val phone: String,
    val gop: Double,
    val score: Int,
    val label: String,
    val frames: List<Int>,
)

/** 句子中单个词的聚合成绩；[frames] 为整词覆盖的帧号列表（空表示未覆盖）。 */
data class WordScore(
    val word: String,
    val score: Int,
    val frames: List<Int>,
    val phones: List<PhoneScore>,
    /** 该词在原文中的字符区间（含 start、不含 end）；未知时 `-1`。 */
    val spanStart: Int = -1,
    val spanEnd: Int = -1,
)

/** 单个口音的结果；无效时只带原因。 */
sealed interface AccentResult {

    val isValid: Boolean

    data class Valid(
        val speechSeconds: Double,
        val phones: List<PhoneScore>,
        val wordScore: Int,
        val alignScore: Double,
    ) : AccentResult {
        override val isValid: Boolean = true
    }

    data class ValidSentence(
        val speechSeconds: Double,
        val words: List<WordScore>,
        val sentenceScore: Int,
        val alignScore: Double,
        /** 因 G2P/词表失败被跳过、未参与计分的词数。 */
        val skippedWords: Int = 0,
    ) : AccentResult {
        override val isValid: Boolean = true
    }

    data class Invalid(val reason: String) : AccentResult {
        override val isValid: Boolean = false
    }
}

/** 单词评测的双口音结果。[best] 为两个有效口音中的较高分；都无效时为 null 并带 [reason]。 */
data class WordResult(
    val word: String,
    val enGb: AccentResult,
    val enUs: AccentResult,
    val best: Int?,
    val reason: String?,
)

/** 句子评测的双口音结果。 */
data class SentenceResult(
    val text: String,
    val enGb: AccentResult,
    val enUs: AccentResult,
    val best: Int?,
    val reason: String?,
)
