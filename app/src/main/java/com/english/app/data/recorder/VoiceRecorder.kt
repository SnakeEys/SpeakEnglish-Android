package com.english.app.data.recorder

import java.io.File

data class RecordingResult(
    val file: File,
    val durationMs: Long,
    val peakAmplitude: Int,
)

interface VoiceRecorder {
    val isRecording: Boolean

    /** 开始录音到 [outputFile]；失败返回 false 且不留下部分文件。 */
    fun start(outputFile: File): Boolean

    /** 停止并返回录音结果；没有有效样本时删除文件并返回 null。 */
    fun stop(): RecordingResult?

    /** 停止并丢弃当前录音；可重复调用。 */
    fun cancel()
}
