package com.english.app.domain.shadowing.streaming

/**
 * 跟读完成判定（VAD）：以"识别器是否产出新词"作为语音活动信号（不受环境噪声影响、
 * 不会因语音门被噪声顶开而失效）。至少产出过一次词后，连续 [endSilenceFrames] 帧
 * 没有任何新词视为该段读完；[canComplete] 为 false（示范未播完）时只累计不触发。
 * 纯静默（从未产出词）永不触发；中途停顿短于阈值不触发，恢复说话后重新计时；
 * 同一次会话只触发一次。
 */
class ShadowingCompletionDetector(
    private val endSilenceFrames: Int = DEFAULT_END_SILENCE_FRAMES,
) {
    private var spoke = false
    private var silentFrames = 0
    private var fired = false

    fun reset() {
        spoke = false
        silentFrames = 0
        fired = false
    }

    /** 每帧调用一次；[wordActivity] 表示本帧识别器产出了词，[canComplete] 表示示范已播完。 */
    fun onFrame(wordActivity: Boolean, canComplete: Boolean = true): Boolean {
        if (fired) return false
        if (wordActivity) {
            spoke = true
            silentFrames = 0
        } else if (spoke) {
            silentFrames++
        }
        if (canComplete && spoke && silentFrames >= endSilenceFrames) {
            fired = true
            return true
        }
        return false
    }

    companion object {
        /** 10 ms 帧 × 150 = 1.5 s 无新词，约说话结束（含 Vosk 端点收尾）后 2 s 判定完成。 */
        const val DEFAULT_END_SILENCE_FRAMES = 150
    }
}
