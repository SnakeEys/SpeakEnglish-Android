package com.english.app.ui.shadowing

import androidx.annotation.StringRes
import com.english.app.R
import kotlin.random.Random

/** 跟读完成页标题文案池：每次进入随机取一条。 */
object ShadowingCompletionMessages {

    @StringRes
    val ALL: List<Int> = listOf(
        R.string.shadowing_result_complete_1,
        R.string.shadowing_result_complete_2,
        R.string.shadowing_result_complete_3,
        R.string.shadowing_result_complete_4,
        R.string.shadowing_result_complete_5,
        R.string.shadowing_result_complete_6,
    )

    @StringRes
    fun pick(random: Random = Random.Default): Int = ALL[random.nextInt(ALL.size)]
}
