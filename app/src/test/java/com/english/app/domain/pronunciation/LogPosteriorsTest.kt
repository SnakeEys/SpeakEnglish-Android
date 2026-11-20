package com.english.app.domain.pronunciation

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import org.junit.Assert.assertEquals
import org.junit.Test

class LogPosteriorsTest {

    @Test
    fun logSoftmax_givesNormalizedLogProbabilities() {
        val logits = floatArrayOf(
            0f, 1f, 2f, 3f,
            -1f, -1f, -1f, -1f,
            5f, 0f, -5f, -10f,
        )

        val out = LogPosteriors.logSoftmax(logits, frames = 3, classes = 4)

        assertEquals(3, out.size)
        for (row in out) {
            assertEquals(4, row.size)
            val total = row.fold(0.0) { acc, v -> acc + exp(v.toDouble()) }
            assertEquals(1.0, total, 1e-4)
        }
        // 第二行 logits 全相等 -> 每列 -ln(4)
        val expected = -ln(4.0)
        for (v in out[1]) {
            assertEquals(expected, v.toDouble(), 1e-6)
        }
        // 每行 argmax 与原始 logits 一致
        for (t in 0 until 3) {
            val row = out[t]
            val best = row.indices.maxByOrNull { row[it] }!!
            val raw = logits.copyOfRange(t * 4, t * 4 + 4)
            assertEquals(best, raw.indices.maxByOrNull { raw[it] }!!)
        }
    }

    @Test
    fun logSoftmax_matchesManualComputation() {
        val logits = floatArrayOf(2f, 0f)

        val out = LogPosteriors.logSoftmax(logits, frames = 1, classes = 2)

        val denom = exp(2.0) + exp(0.0)
        assertEquals(ln(exp(2.0) / denom + 1e-9), out[0][0].toDouble(), 1e-6)
        assertEquals(ln(exp(0.0) / denom + 1e-9), out[0][1].toDouble(), 1e-6)
        assert(abs(out[0][0] - out[0][1]) > 1.9)
    }
}
