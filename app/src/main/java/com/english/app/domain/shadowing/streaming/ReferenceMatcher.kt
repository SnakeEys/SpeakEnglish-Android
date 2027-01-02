package com.english.app.domain.shadowing.streaming

import com.english.app.domain.pronunciation.WordToken
import java.util.SortedSet

/**
 * 把流式 ASR 识别出的词匹配到参考句子的词上。
 *
 * 不依赖单次 partial 的顺序（Vosk 的 partial 会先出现后词、再补前词），
 * 每个识别词直接映射到参考中的下一个未匹配位置；多段词（如 engine-powered）
 * 需要所有片段都匹配后才变绿。置信度低于阈值的词忽略。
 */
class ReferenceMatcher(tokens: List<WordToken>) {

    private val wordParts: List<List<String>>
    private val partIndexByWord: List<Map<String, Int>>
    private val wordMatchedParts: Array<MutableSet<Int>>
    private val partToWords: Map<String, List<Int>>
    val greenWords: SortedSet<Int> = sortedSetOf()

    init {
        val parts = ArrayList<List<String>>()
        val partIndex = ArrayList<Map<String, Int>>()
        val reverse = HashMap<String, MutableList<Int>>()
        tokens.forEachIndexed { wordIndex, token ->
            val normalizedParts = normalize(token.word)
            parts += normalizedParts
            val index = HashMap<String, Int>()
            normalizedParts.forEachIndexed { partIdx, part ->
                index[part] = partIdx
                reverse.getOrPut(part) { ArrayList() } += wordIndex
            }
            partIndex += index
        }
        wordParts = parts
        partIndexByWord = partIndex
        wordMatchedParts = Array(tokens.size) { HashSet() }
        partToWords = reverse
    }

    /** 处理一个识别词；返回本次新变绿的参考词下标。 */
    fun onRecognized(raw: String, confidence: Float?): List<Int> {
        if (confidence != null && confidence < MIN_CONFIDENCE) return emptyList()
        val newlyGreen = ArrayList<Int>()
        for (part in normalize(raw)) {
            matchPart(part, newlyGreen)
        }
        return newlyGreen
    }

    private fun matchPart(part: String, newlyGreen: MutableList<Int>) {
        val candidates = partToWords[part] ?: return
        // 优先补全已开始的多段词，其次选择最先出现且未完成的参考词。
        val wordIndex = candidates
            .filter { it !in greenWords && wordMatchedParts[it].size < wordParts[it].size }
            .minWithOrNull(
                compareBy<Int>(
                    { if (wordMatchedParts[it].isNotEmpty()) 0 else 1 },
                    { it },
                ),
            )
            ?: return
        val partIdx = partIndexByWord[wordIndex][part] ?: return
        if (!wordMatchedParts[wordIndex].add(partIdx)) return
        if (wordMatchedParts[wordIndex].size == wordParts[wordIndex].size) {
            if (greenWords.add(wordIndex)) newlyGreen += wordIndex
        }
    }

    private fun normalize(raw: String): List<String> {
        val lower = raw.lowercase().replace('’', '\'')
        return PART.findAll(lower).map { it.value }.toList()
    }

    private companion object {
        const val MIN_CONFIDENCE = 0.35f
        val PART = Regex("[a-z0-9']+")
    }
}
