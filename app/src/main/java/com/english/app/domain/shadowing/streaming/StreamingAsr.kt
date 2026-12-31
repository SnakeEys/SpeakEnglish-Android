package com.english.app.domain.shadowing.streaming

/** 识别出的一个词；confidence 为 null 表示结果不带置信度字段。 */
data class AsrWord(val word: String, val confidence: Float?)

/** 一条识别结果；partial 会被后续 partial/final 修订。 */
data class AsrResult(
    val words: List<AsrWord>,
    val displayText: String,
    val isFinal: Boolean,
)

/** 流式识别器抽象：送 16 kHz 单声道 PCM16，收 partial/final 结果。 */
interface StreamingAsr {
    /** 送入 16 kHz 单声道 PCM16 样本；返回自上次调用以来新产生的结果，按产生顺序。 */
    fun accept(samples: ShortArray, length: Int): List<AsrResult>

    /** 会话结束收敛；返回尚未输出的 final 结果，可为空。 */
    fun finish(): List<AsrResult>

    fun close()
}
