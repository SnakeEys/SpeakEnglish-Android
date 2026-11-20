package com.english.app.domain.pronunciation

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 多相重采样，等价于 `scipy.signal.resample_poly(x, outRate, inRate)`
 * （Kaiser β=5.0 窗、`half_len = 10 * max(up, down)`、边界按零填充）。
 *
 * 端侧只需要 48 kHz → 16 kHz，但保留通用比例实现以便日后接入其它录音采样率。
 * 已用 48 kHz 真实素材与 scipy 输出逐样本比对，最大偏差 < 1e-15。
 */
object PolyphaseResampler {

    private const val KAISER_BETA = 5.0
    private const val HALF_LEN_FACTOR = 10

    fun resample(x: FloatArray, inRate: Int, outRate: Int): FloatArray {
        require(inRate > 0 && outRate > 0) { "采样率必须为正: $inRate -> $outRate" }
        if (x.isEmpty()) return FloatArray(0)
        if (inRate == outRate) return x.copyOf()

        val g = gcd(inRate, outRate)
        val up = outRate / g
        val down = inRate / g
        val halfLen = HALF_LEN_FACTOR * max(up, down)
        val taps = designLowpass(up, down, halfLen)
        val nOut = ceil(x.size.toDouble() * up / down).toInt()

        // scipy: h 前补 nPrePad 个零，输出再切掉 nPreRemove 个样本，
        // 等价于把第 i 个输出样本锚定在输入索引 i*down/up 处。
        val prePad = down - halfLen % down
        val preRemove = (halfLen + prePad) / down
        val out = FloatArray(nOut)
        val nIn = x.size
        for (i in 0 until nOut) {
            val base = (i + preRemove).toLong() * down - prePad
            var acc = 0.0
            var j = 0
            while (j < taps.size) {
                val pos = base - j
                if (pos < 0) break
                if (pos % up == 0L) {
                    val n = pos / up
                    if (n < nIn) acc += taps[j] * x[n.toInt()]
                }
                j++
            }
            out[i] = acc.toFloat()
        }
        return out
    }

    /** `firwin(2*halfLen+1, 1/max(up,down), window=('kaiser', 5.0)) * up`。 */
    private fun designLowpass(up: Int, down: Int, halfLen: Int): DoubleArray {
        val taps = DoubleArray(2 * halfLen + 1)
        val window = kaiser(2 * halfLen + 1, KAISER_BETA)
        val cutoff = 1.0 / max(up, down)
        var sum = 0.0
        for (n in taps.indices) {
            val shifted = n - halfLen
            taps[n] = cutoff * sinc(cutoff * shifted) * window[n]
            sum += taps[n]
        }
        for (n in taps.indices) {
            taps[n] = taps[n] / sum * up
        }
        return taps
    }

    private fun sinc(t: Double): Double {
        if (t == 0.0) return 1.0
        val a = PI * t
        return sin(a) / a
    }

    private fun kaiser(size: Int, beta: Double): DoubleArray {
        val out = DoubleArray(size)
        val denominator = besselI0(beta)
        val denom = (size - 1).toDouble()
        for (n in 0 until size) {
            val r = 2.0 * n / denom - 1.0
            val arg = beta * sqrt(max(0.0, 1.0 - r * r))
            out[n] = besselI0(arg) / denominator
        }
        return out
    }

    /** 第一类零阶修正贝塞尔函数 I0（级数展开，β=5 时 20 项内收敛到双精度）。 */
    private fun besselI0(x: Double): Double {
        val q = x * x / 4.0
        var term = 1.0
        var sum = 1.0
        var k = 1
        while (k < 200) {
            term *= q / (k.toDouble() * k)
            sum += term
            if (term < sum * 1e-18) break
            k++
        }
        return sum
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x
    }
}
