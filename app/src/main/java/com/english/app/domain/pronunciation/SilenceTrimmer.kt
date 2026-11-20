package com.english.app.domain.pronunciation

import kotlin.math.max
import kotlin.math.min

/** 静音裁剪结果。[startSample] 是裁剪后音频在原始音频中的起点，用于前端高亮。 */
data class TrimResult(
    val audio: FloatArray,
    val speechSeconds: Double,
    val valid: Boolean,
    val startSample: Int,
)

/**
 * 依据 silero-vad 的逐帧语音概率裁掉首尾静音（纯函数，便于 JVM 单测）。
 *
 * 判定与 `pipeline.py::trim_silence` 一致：有效语音时长 = 语音帧数 × 0.032 s，
 * 不足 0.15 s 视为无有效语音，原样返回并标记无效。
 */
object SilenceTrimmer {

    fun trim(audio: FloatArray, probabilities: FloatArray): TrimResult {
        var voicedCount = 0
        var first = -1
        var last = -1
        for (i in probabilities.indices) {
            if (probabilities[i] > PronunciationConstants.VAD_THRESHOLD) {
                voicedCount++
                if (first < 0) first = i
                last = i
            }
        }
        val speechSeconds = voicedCount * PronunciationConstants.VAD_FRAME_SECONDS
        if (speechSeconds < PronunciationConstants.MIN_SPEECH_SECONDS || probabilities.isEmpty()) {
            return TrimResult(audio, speechSeconds, false, 0)
        }
        val frame = PronunciationConstants.VAD_FRAME_SAMPLES
        val pad = PronunciationConstants.VAD_PAD_SAMPLES
        val start = max(0, first * frame - pad)
        val end = min(audio.size, (last + 1) * frame + pad)
        return TrimResult(audio.copyOfRange(start, end), speechSeconds, true, start)
    }
}
