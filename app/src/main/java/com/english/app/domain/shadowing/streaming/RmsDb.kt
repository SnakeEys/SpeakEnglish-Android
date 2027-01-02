package com.english.app.domain.shadowing.streaming

import kotlin.math.log10

/** 16 bit PCM 帧的均方根电平（dBFS）。 */
object RmsDb {
    fun of(samples: ShortArray): Double {
        if (samples.isEmpty()) return -120.0
        var sum = 0.0
        for (sample in samples) {
            val v = sample.toDouble()
            sum += v * v
        }
        return 10.0 * log10(sum / samples.size / (32768.0 * 32768.0) + 1e-12)
    }
}
