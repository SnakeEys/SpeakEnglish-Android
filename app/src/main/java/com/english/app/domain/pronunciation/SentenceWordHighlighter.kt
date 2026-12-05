package com.english.app.domain.pronunciation

/**
 * 原句词级高亮的纯映射：把归一化后的词级档位对回原文的字符区间。
 * 文本与词序列同源（评测侧按同一句文本按空白分词），因此按空白 token 顺序对齐；
 * 比较时只忽略大小写与首尾标点；比较失败或纯标点 token 不着色、不抛异常。
 */
object SentenceWordHighlighter {

    private val TOKEN = Regex("\\S+")

    fun highlights(text: String, words: List<WordScoreView>): List<WordHighlight> {
        if (text.isEmpty() || words.isEmpty()) return emptyList()
        if (words.all { it.spanStart >= 0 && it.spanEnd in (it.spanStart + 1)..text.length }) {
            return words.map { WordHighlight(it.spanStart, it.spanEnd, it.band) }
        }
        val tokens = TOKEN.findAll(text).toList()
        val count = minOf(tokens.size, words.size)
        val result = ArrayList<WordHighlight>(count)
        for (i in 0 until count) {
            val core = coreBounds(text, tokens[i].range) ?: continue
            val textCore = text.substring(core.first, core.last + 1).lowercase()
            if (textCore != coreOf(words[i].word)) continue
            result += WordHighlight(core.first, core.last + 1, words[i].band)
        }
        return result
    }

    /** 首个字母/数字到末个字母/数字；纯标点返回 null。 */
    private fun coreBounds(text: String, token: IntRange): IntRange? {
        var start = -1
        var end = -1
        for (i in token) {
            if (text[i].isLetterOrDigit()) {
                if (start < 0) start = i
                end = i
            }
        }
        return if (start < 0) null else start..end
    }

    private fun coreOf(word: String): String {
        val bounds = coreBounds(word, word.indices) ?: return ""
        return word.substring(bounds.first, bounds.last + 1).lowercase()
    }
}

/** [start] 含、[end] 不含。 */
data class WordHighlight(val start: Int, val end: Int, val band: ScoreBand)
