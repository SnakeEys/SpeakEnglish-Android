package com.english.app.ui.shadowing

import kotlin.math.abs

/**
 * 录音波形的包络计算（纯逻辑，无 Android 依赖）：
 *
 * - 柱数以中心为对称轴（奇数，中心柱唯一），最新电平落在中心柱；
 * - 距中心越远的柱取越早的电平，因此波形从中心向两侧延展，不再横向滚动；
 * - 柱高比例 = 电平 × 距离权重，权重中心为 1、向两端线性衰减到 [EDGE_WEIGHT]，
 *   使能量集中在中间，音量越大中心波峰越高。
 */
object WaveformEnvelope {

    /** 柱数取奇数，保证存在唯一的中心柱。 */
    const val BAR_COUNT = 49

    const val CENTER_INDEX = BAR_COUNT / 2

    /** 最外侧柱保留的最小权重，避免两侧恒为空白。 */
    const val EDGE_WEIGHT = 0.45f

    /** 距中心 [distance] 的柱取倒数第 [distance] 个（0 = 最新）样本。 */
    fun sampleDistance(index: Int): Int = abs(index - CENTER_INDEX)

    /** 该位置的距离权重，中心 1.0，最外端 [EDGE_WEIGHT]。 */
    fun weightFor(index: Int): Float {
        val maxDistance = CENTER_INDEX
        if (maxDistance <= 0) return 1f
        val ratio = sampleDistance(index).toFloat() / maxDistance
        return 1f - (1f - EDGE_WEIGHT) * ratio
    }

    /** 柱高占视图高度的比例（0..1）：电平先截断到 0..1，再乘距离权重。 */
    fun fractionFor(level: Float, index: Int): Float =
        level.coerceIn(0f, 1f) * weightFor(index)

    /** 中心柱对应的电平，供「音量越大波峰越高」的观测口径使用。 */
    fun centerFraction(level: Float): Float = fractionFor(level, CENTER_INDEX)
}
