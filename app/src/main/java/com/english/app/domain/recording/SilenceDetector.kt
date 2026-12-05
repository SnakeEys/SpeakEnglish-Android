package com.english.app.domain.recording

/** 静音检测结论：继续录音 / 未检测到语音 / 说完 / 到达时长上限。 */
enum class SilenceDecision {
    CONTINUE,
    STOP_NO_SPEECH,
    STOP_COMPLETE,
    STOP_MAX_DURATION,
}

/**
 * 录音端点的纯函数状态机：起始 400ms 采样噪声底，阈值 = 噪声底 × 2 并限制在 4..25；
 * 首静音 3 秒（从未开口）→ `STOP_NO_SPEECH`；有效语音 ≥500ms 后尾静音 3 秒 → `STOP_COMPLETE`；
 * 30 秒硬上限 → `STOP_MAX_DURATION`。不做机器学习端点检测。
 *
 * 输入是录音器每缓冲一帧的 RMS 电平（0..100），帧时长固定 [frameMs]；
 * 每次录音新建一个实例，状态不跨录音复用。
 */
class SilenceDetector(
    private val frameMs: Long = 200L,
    private val noiseFloorMs: Long = 400L,
    private val leadingSilenceLimitMs: Long = 3_000L,
    private val trailingSilenceLimitMs: Long = 3_000L,
    private val minSpeechMs: Long = 500L,
    private val maxRecordingMs: Long = 30_000L,
    private val noiseMargin: Double = 2.0,
    private val minThreshold: Int = 4,
    private val maxThreshold: Int = 25,
) {

    private var elapsedMs = 0L
    private var warmupMs = 0L
    private var noisePeak = 0
    private var speechMs = 0L
    private var silenceMs = 0L
    private var speechStarted = false
    private var finished = false

    /** 当前生效阈值（噪声底采样完成后确定；便于日志与单测核对）。 */
    var threshold: Int = minThreshold
        private set

    fun onFrame(level: Int): SilenceDecision {
        if (finished) return SilenceDecision.CONTINUE
        elapsedMs += frameMs
        if (elapsedMs >= maxRecordingMs) {
            finished = true
            return SilenceDecision.STOP_MAX_DURATION
        }
        if (warmupMs < noiseFloorMs) {
            warmupMs += frameMs
            noisePeak = maxOf(noisePeak, level)
            if (warmupMs >= noiseFloorMs) {
                threshold = (noisePeak * noiseMargin).toInt().coerceIn(minThreshold, maxThreshold)
            }
            return SilenceDecision.CONTINUE
        }
        if (level > threshold) {
            speechStarted = true
            speechMs += frameMs
            silenceMs = 0L
        } else if (speechStarted) {
            silenceMs += frameMs
        }

        if (!speechStarted && elapsedMs >= leadingSilenceLimitMs) {
            finished = true
            return SilenceDecision.STOP_NO_SPEECH
        }
        if (speechStarted && silenceMs >= trailingSilenceLimitMs) {
            finished = true
            return if (speechMs < minSpeechMs) {
                SilenceDecision.STOP_NO_SPEECH
            } else {
                SilenceDecision.STOP_COMPLETE
            }
        }
        return SilenceDecision.CONTINUE
    }
}