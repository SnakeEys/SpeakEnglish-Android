package com.english.app.domain.pronunciation

/** 原句中的一个词：core span 点击用；标点与纯数字不参与词典交互。 */
data class WordToken(
    val word: String,
    val spanStart: Int,
    val spanEnd: Int,
    /** 含字母且不是纯数字：可打开单词弹窗。 */
    val isWordLike: Boolean,
)

/**
 * 统一分词：评分参考、词级高亮与点击弹窗共用同一套 token 与原文 span。
 *
 * 只按空白切分，再收缩到首尾字母/数字（保留撇号等内部字符）；纯标点 token 直接丢弃，
 * 纯数字保留 span 但 `isWordLike = false`（点击不弹词典）。
 */
object WordTokenizer {

    private val TOKEN = Regex("\\S+")

    fun tokenize(raw: String): List<WordToken> {
        if (raw.isEmpty()) return emptyList()
        val tokens = ArrayList<WordToken>()
        for (match in TOKEN.findAll(raw)) {
            val (start, end) = coreBounds(raw, match.range.first, match.range.last + 1) ?: continue
            val word = raw.substring(start, end)
            tokens += WordToken(
                word = word,
                spanStart = start,
                spanEnd = end,
                isWordLike = word.any { it.isLetter() } && !word.all { it.isDigit() },
            )
        }
        return tokens
    }

    private fun coreBounds(raw: String, from: Int, to: Int): Pair<Int, Int>? {
        var start = from
        var end = to
        while (start < end && !raw[start].isLetterOrDigit()) start++
        while (end > start && !raw[end - 1].isLetterOrDigit()) end--
        return if (start < end) start to end else null
    }
}