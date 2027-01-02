package com.english.app.domain.shadowing.streaming

import kotlin.math.ceil

/** 影子跟读会话的时间线换算：段落毫秒区间 → 16 kHz 样本区间，采集总帧数。 */
object StreamingSessionPlanner {
    const val SAMPLE_RATE = 16_000
    const val FRAME_SAMPLES = 160
    const val FRAME_MS = 10L

    /** 示范结束后继续录制的尾部窗口。 */
    const val TAIL_MS = 8_000L

    /**
     * 把段落 [startMs, endMs) 换算成样本区间 [startSample, endSample)，并夹紧到音频长度。
     * endMs 为 null（最后一段）时取音频末尾；startMs 越界时返回空区间。
     */
    fun sampleRange(startMs: Long, endMs: Long?, totalSamples: Int): IntRange {
        val total = totalSamples.coerceAtLeast(0)
        val start = (startMs * SAMPLE_RATE / 1000).coerceIn(0L, total.toLong()).toInt()
        val rawEnd = endMs?.let { it * SAMPLE_RATE / 1000 } ?: total.toLong()
        val end = rawEnd.coerceIn(start.toLong(), total.toLong()).toInt()
        return if (end > start) start until end else IntRange.EMPTY
    }

    /** 采集总帧数 = 段落帧数（向上取整）+ 尾部窗口帧数。 */
    fun captureFrames(range: IntRange): Int {
        val samples = if (range.isEmpty()) 0 else range.last - range.first + 1
        val segmentFrames = ceil(samples / FRAME_SAMPLES.toDouble()).toInt()
        val tailFrames = (TAIL_MS / FRAME_MS).toInt()
        return segmentFrames + tailFrames
    }
}
