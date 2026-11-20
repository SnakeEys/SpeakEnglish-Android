package com.english.app.domain.pronunciation

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer

/**
 * wav2vec2 音素分类器（int8 动态量化 ONNX）。
 *
 * 输入名 `audio`、输出名 `logits`，导出时未包含 HF 的波形归一化，
 * 因此必须在喂入前手工做零均值/单位方差（`pipeline.py` 注释：遗漏该步会导致
 * 大量真实语音帧被判为 blank）。
 */
class Wav2Vec2Session(private val session: OrtSession) {

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()

    /** @return `[帧数][音素数]` 的 log-softmax 后验。 */
    fun logPosteriors(audio: FloatArray): Array<FloatArray> {
        require(audio.isNotEmpty()) { "音频为空，无法推理" }
        val normalized = normalize(audio)
        val input = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(normalized),
            longArrayOf(1, normalized.size.toLong()),
        )
        try {
            val result = session.run(mapOf("audio" to input))
            result.use { outputs ->
                val tensor = outputs.get(0) as OnnxTensor
                val classes = tensor.info.shape.last().toInt()
                val buffer = tensor.floatBuffer
                val flat = FloatArray(buffer.remaining())
                buffer.get(flat)
                val frames = flat.size / classes
                return LogPosteriors.logSoftmax(flat, frames, classes)
            }
        } finally {
            input.close()
        }
    }

    private fun normalize(audio: FloatArray): FloatArray {
        var sum = 0.0
        for (v in audio) sum += v
        val mean = sum / audio.size
        var sq = 0.0
        for (v in audio) {
            val d = v - mean
            sq += d * d
        }
        val std = kotlin.math.sqrt(sq / audio.size)
        val scale = 1.0 / (std + 1e-7)
        return FloatArray(audio.size) { ((audio[it] - mean) * scale).toFloat() }
    }
}
