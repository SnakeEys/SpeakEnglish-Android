package com.english.app.ui.shadowing

import kotlin.math.abs
import kotlin.math.min

/**
 * 录音波形的包络计算（纯逻辑，无 Android 依赖）：
 *
 * - 柱数以中心为对称轴（奇数，中心柱唯一），最新电平落在中心柱；
 * - 距中心越远的柱取越早的电平，因此波形从中心向两侧延展，不再横向滚动；
 * - 包络自中心向外取「累计最小值」，形状自中心单调递减：中心永远是波峰，
 *   音量越大中心波峰越高；
 * - 距离权重中心为 1、向两端线性衰减到 [EDGE_WEIGHT]，能量进一步向中间集中。
 */
object WaveformEnvelope {

    /** 柱数取奇数，保证存在唯一的中心柱。 */
    const val BAR_COUNT = 49

    const val CENTER_INDEX = BAR_COUNT / 2

    /** 最外侧柱保留的最小权重，避免两侧过早归零。 */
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

    /**
     * 由「最新在前」的电平序列（长度不限，超过中心半径的样本被忽略）生成各柱的高度比例，
     * 结果写入 [out]（长度须为 [BAR_COUNT]），避免绘制期间分配。
     * 第 d 段（距中心 d 个柱）取前 d+1 个电平的累计最小值，故结果自中心向外单调不增，
     * 中心柱恒为最高；无样本的位置为 0。
     */
    fun fractionsNewestFirst(newestFirst: FloatArray, out: FloatArray = FloatArray(BAR_COUNT)): FloatArray {
        out.fill(0f)
        var running = 0f
        for (distance in 0..CENTER_INDEX) {
            val level = newestFirst.getOrElse(distance) { 0f }
            running = if (distance == 0) level.coerceIn(0f, 1f) else min(running, level.coerceIn(0f, 1f))
            val left = CENTER_INDEX - distance
            val right = CENTER_INDEX + distance
            out[left] = fractionFor(running, left)
            out[right] = fractionFor(running, right)
        }
        return out
    }
}
