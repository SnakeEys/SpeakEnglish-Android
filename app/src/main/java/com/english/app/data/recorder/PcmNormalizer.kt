package com.english.app.data.recorder

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** 录音电平归一化：按峰值求增益（上限 [MAX_GAIN]），放大后按 Short 范围截断。 */
object PcmNormalizer {
    const val TARGET_PEAK = 0.7f
    const val MAX_GAIN = 16f

    fun gainFor(peak: Int): Float {
        if (peak <= 0) return 1f
        return min(MAX_GAIN, TARGET_PEAK * Short.MAX_VALUE / peak)
    }

    fun peakOf(samples: ShortArray): Int {
        var peak = 0
        for (sample in samples) {
            val magnitude = abs(sample.toInt())
            if (magnitude > peak) peak = magnitude
        }
        return peak
    }

    fun amplify(samples: ShortArray, gain: Float): ShortArray {
        if (gain == 1f) return samples.copyOf()
        return ShortArray(samples.size) { index ->
            (samples[index] * gain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }
}
