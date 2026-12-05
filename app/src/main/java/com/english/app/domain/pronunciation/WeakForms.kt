package com.english.app.domain.pronunciation

/**
 * 功能词弱读表：逐词 G2P 会丢上下文，`a` 会被读成强读 `/eɪ/`；
 * 句子评分参考统一按常见弱读形式，避免与自然朗读的对齐偏差。
 *
 * 表内是 eSpeak IPA 音素序列；使用前必须用 vocab 校验，任一音素缺失则回退强读，
 * 不允许把 vocab 外的符号送进对齐。专有名词与全大写缩写由调用方排除（见
 * [PronunciationAssessor] 的 `spoken == display.lowercase()` 判定）。
 */
object WeakForms {

    private val WEAK: Map<String, List<String>> = mapOf(
        "a" to listOf("ə"),
        "an" to listOf("ə", "n"),
        "the" to listOf("ð", "ə"),
        "to" to listOf("t", "ə"),
        "of" to listOf("ə", "v"),
        "and" to listOf("ə", "n"),
        "for" to listOf("f", "ə"),
        "but" to listOf("b", "ə", "t"),
        "at" to listOf("ə", "t"),
        "as" to listOf("ə", "z"),
        "from" to listOf("f", "ɹ", "ə", "m"),
        "that" to listOf("ð", "ə", "t"),
        "than" to listOf("ð", "ə", "n"),
        "them" to listOf("ð", "ə", "m"),
        "some" to listOf("s", "ə", "m"),
        "can" to listOf("k", "ə", "n"),
        "was" to listOf("w", "ə", "z"),
        "were" to listOf("w", "ə"),
        "have" to listOf("h", "ə", "v"),
        "has" to listOf("h", "ə", "z"),
        "had" to listOf("h", "ə", "d"),
        "do" to listOf("d", "ə"),
        "does" to listOf("d", "ə", "z"),
        "or" to listOf("ə"),
        "are" to listOf("ə"),
        "your" to listOf("j", "ə"),
    )

    /** @return 已通过 vocab 校验的弱读音素序列；词不在表中或音素缺失时返回 null。 */
    fun weakFormOf(word: String, vocab: Set<String>): List<String>? {
        val phones = WEAK[word.lowercase()] ?: return null
        return phones.takeIf { sequence -> sequence.all { it in vocab } }
    }
}