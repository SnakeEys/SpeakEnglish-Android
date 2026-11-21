package com.english.app.domain.pronunciation

import kotlin.random.Random

/** 每个档位的建议条数；展示层据 [pick] 的返回值选 `pron_advice_<band>_<n>`。 */
object AdvicePicker {

    private val variants = mapOf(
        ScoreBand.EXCELLENT to 3,
        ScoreBand.GOOD to 3,
        ScoreBand.FAIR to 3,
        ScoreBand.WEAK to 3,
        ScoreBand.POOR to 3,
    )

    fun pick(band: ScoreBand, random: Random): Int =
        random.nextInt(variants.getValue(band)) + 1
}
