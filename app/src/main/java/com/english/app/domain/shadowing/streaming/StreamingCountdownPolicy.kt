package com.english.app.domain.shadowing.streaming

/** 影子跟读倒计时节奏：首次/手动切段 3 秒开始倒计时，自动续段无开始倒计时且结束倒计时 5 秒。 */
object StreamingCountdownPolicy {
    const val START_SECONDS = 3
    const val AUTO_NEXT_SECONDS = 5

    /** 自动续段（VAD 判定读完）后不再展示开始倒计时。 */
    fun showsStartCountdown(isAutoNext: Boolean): Boolean = !isAutoNext
}
