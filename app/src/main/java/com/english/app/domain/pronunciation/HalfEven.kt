package com.english.app.domain.pronunciation

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 复刻 Python 内置 `round()` 的舍入：对 double 的精确二进制值做
 * round-half-even（`BigDecimal(double)` 正好取精确值）。
 */
object HalfEven {

    fun round2(value: Double): Double = round(value, 2)

    fun round3(value: Double): Double = round(value, 3)

    fun roundInt(value: Double): Int =
        BigDecimal(value).setScale(0, RoundingMode.HALF_EVEN).toInt()

    private fun round(value: Double, scale: Int): Double =
        BigDecimal(value).setScale(scale, RoundingMode.HALF_EVEN).toDouble()
}
