package com.english.app.domain.pronunciation

/** 对齐不可行（音频太短或状态序列走不完）。 */
class AlignmentException(message: String) : Exception(message)

/** 参考音素不在模型 vocab 中（例如 G2P 输出了未收录的符号）。 */
class MissingPhonemeException(val phone: String) : Exception("vocab 中无该音素: $phone")

/** 每音素分到的帧（升序）与对齐总得分。 */
data class AlignResult(val framesPerPhone: List<List<Int>>, val score: Double)

/**
 * 已知音素序列的 CTC Viterbi 强制对齐，逐行移植 `pipeline.py::align`。
 *
 * 状态序列 `b p1 b p2 b ... pn b`；先把后验限制在 blank + 目标音素子集并重新
 * 归一化（否则 blank 占压倒优势，音素会被压成每音素 1 帧），音素状态每帧扣
 * `PHONE_EPS` 作为时长先验；平局时保持当前状态（与参考实现的严格 `>` 判定一致）。
 */
class CtcAligner(
    private val phoneToIndex: Map<String, Int>,
    private val blank: Int = PronunciationConstants.CTC_BLANK,
) {

    fun align(logPost: Array<FloatArray>, phones: List<String>): AlignResult {
        require(phones.isNotEmpty()) { "参考音素序列为空" }
        require(logPost.isNotEmpty()) { "后验帧数为 0" }
        val frames = logPost.size
        val classes = logPost[0].size
        val states = 1 + 2 * phones.size

        val sub = renormalizeSubset(logPost, classes, phones)
        val seq = IntArray(states)
        for (k in phones.indices) {
            seq[2 * k + 1] = k + 1
        }

        val neg = PronunciationConstants.NEG
        val dp = DoubleArray(frames * states) { neg }
        val backPtr = ByteArray(frames * states)
        dp[0] = sub[0]
        for (t in 1 until frames) {
            val rowBase = t * states
            val prevBase = rowBase - states
            val lp = t * (phones.size + 1)
            for (s in 0 until states) {
                val stay = dp[prevBase + s]
                val move = if (s > 0) dp[prevBase + s - 1] else neg
                dp[rowBase + s] = if (move > stay) {
                    backPtr[rowBase + s] = 1
                    move + sub[lp + seq[s]]
                } else {
                    stay + sub[lp + seq[s]]
                }
                if (s % 2 == 1) {
                    dp[rowBase + s] -= PronunciationConstants.PHONE_EPS
                }
            }
        }

        val best = dp[frames * states - 1]
        if (best < neg / 2) {
            throw AlignmentException("音频过短，无法完成对齐")
        }

        val counts = IntArray(states)
        var state = states - 1
        for (t in frames - 1 downTo 0) {
            counts[state]++
            if (t > 0 && backPtr[t * states + state].toInt() == 1) {
                state--
            }
        }
        val offsets = IntArray(states)
        for (s in 1 until states) {
            offsets[s] = offsets[s - 1] + counts[s - 1]
        }
        val ordered = IntArray(frames)
        val filled = IntArray(states)
        state = states - 1
        for (t in frames - 1 downTo 0) {
            ordered[offsets[state] + counts[state] - 1 - filled[state]] = t
            filled[state]++
            if (t > 0 && backPtr[t * states + state].toInt() == 1) {
                state--
            }
        }

        val result = phones.indices.map { k ->
            val s = 2 * k + 1
            val from = offsets[s]
            ordered.copyOfRange(from, from + counts[s]).toList()
        }
        return AlignResult(result, best)
    }

    /**
     * 取 blank + 目标音素列，转 Double 后再做一次行内 log-softmax，
     * 返回 `frames × (1 + phones)` 的扁平数组。
     */
    private fun renormalizeSubset(
        logPost: Array<FloatArray>,
        classes: Int,
        phones: List<String>,
    ): DoubleArray {
        val cols = IntArray(phones.size + 1)
        cols[0] = blank
        for (k in phones.indices) {
            cols[k + 1] = phoneToIndex[phones[k]] ?: throw MissingPhonemeException(phones[k])
        }
        val width = cols.size
        val flat = DoubleArray(logPost.size * width)
        for (t in logPost.indices) {
            val row = logPost[t]
            require(row.size == classes) { "后验列数不一致: ${row.size} != $classes" }
            val base = t * width
            var max = Double.NEGATIVE_INFINITY
            for (c in 0 until width) {
                val v = row[cols[c]].toDouble()
                flat[base + c] = v
                if (v > max) max = v
            }
            var sum = 0.0
            for (c in 0 until width) {
                val e = kotlin.math.exp(flat[base + c] - max)
                flat[base + c] = e
                sum += e
            }
            for (c in 0 until width) {
                flat[base + c] = kotlin.math.ln(flat[base + c] / sum + 1e-9)
            }
        }
        return flat
    }
}
