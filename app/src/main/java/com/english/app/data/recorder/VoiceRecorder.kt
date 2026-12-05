package com.english.app.data.recorder

import java.io.File
import kotlinx.coroutines.flow.StateFlow

data class RecordingResult(
    val file: File,
    val durationMs: Long,
    val peakAmplitude: Int,
)

interface VoiceRecorder {
    val isRecording: Boolean

    /** 录音中的相对音量 0..100；非录音状态为 0。 */
    val amplitude: StateFlow<Int>

    /**
     * 逐帧电平（含重复值）。静音检测依赖「每缓冲一帧」的时序，不能用会折叠相同值的
     * [amplitude]；默认回退到 [amplitude] 以便测试替身无需实现。
     */
    val levels: kotlinx.coroutines.flow.Flow<Int>
        get() = amplitude

    /** 开始录音到 [outputFile]；失败返回 false 且不留下部分文件。 */
    fun start(outputFile: File): Boolean

    /** 停止并返回录音结果；没有有效样本时删除文件并返回 null。 */
    fun stop(): RecordingResult?

    /** 停止并丢弃当前录音；可重复调用。 */
    fun cancel()
}
