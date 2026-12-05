package com.english.app.domain.pronunciation

/**
 * 把「每词音素」压平成一条待对齐序列，并记录每个词的音素区间与原文 span。
 *
 * [spellings] 与 [words] 等长；`null` 表示该词无法生成音素（G2P 失败/vocab 缺失），
 * 只跳过该词、不拖垮整句。全部词都失败时返回 `null`，由调用方给出具体失败原因。
 * [skippedWords] 记录被跳过的词数，用于 UI 提示与「分数虚高」核对。
 */
internal data class SentenceReference(
    val words: List<String>,
    val phones: List<String>,
    val wordSpans: List<IntRange>,
    val displaySpans: List<IntRange>,
    val skippedWords: Int,
)

internal object SentenceReferenceBuilder {

    fun build(
        words: List<String>,
        spellings: List<List<String>?>,
        displaySpans: List<IntRange> = emptyList(),
    ): SentenceReference? {
        val keptWords = ArrayList<String>(words.size)
        val spans = ArrayList<IntRange>(words.size)
        val keptDisplaySpans = ArrayList<IntRange>(words.size)
        val phones = ArrayList<String>()
        for (i in words.indices) {
            val wordPhones = spellings.getOrNull(i) ?: continue
            if (wordPhones.isEmpty()) continue
            spans += phones.size until phones.size + wordPhones.size
            phones.addAll(wordPhones)
            keptWords += words[i]
            keptDisplaySpans += displaySpans.getOrNull(i) ?: IntRange(-1, -1)
        }
        if (keptWords.isEmpty()) return null
        return SentenceReference(
            words = keptWords,
            phones = phones,
            wordSpans = spans,
            displaySpans = keptDisplaySpans,
            skippedWords = words.size - keptWords.size,
        )
    }
}