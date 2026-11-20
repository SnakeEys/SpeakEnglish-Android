package com.english.app.domain.pronunciation

import kotlin.math.exp
import kotlin.math.ln

/**
 * 逐帧 log-softmax（与 `pipeline.py::posteriors` 的数值写法一致：
 * 先减每帧最大值，再加 `1e-9` 防止 log(0)）。
 */
object LogPosteriors {

    fun logSoftmax(logits: FloatArray, frames: Int, classes: Int): Array<FloatArray> {
        require(logits.size >= frames * classes) {
            "logits 长度不足: ${logits.size} < ${frames * classes}"
        }
        val out = Array(frames) { FloatArray(classes) }
        for (t in 0 until frames) {
            val base = t * classes
            var max = logits[base]
            for (c in 1 until classes) {
                if (logits[base + c] > max) max = logits[base + c]
            }
            var sum = 0.0
            for (c in 0 until classes) {
                val e = exp((logits[base + c] - max).toDouble())
                out[t][c] = e.toFloat()
                sum += e
            }
            for (c in 0 until classes) {
                out[t][c] = ln(out[t][c] / sum + 1e-9).toFloat()
            }
        }
        return out
    }
}
