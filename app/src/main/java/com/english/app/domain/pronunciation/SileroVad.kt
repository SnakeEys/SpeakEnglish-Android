package com.english.app.domain.pronunciation

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * silero-vad 5.x 流式推理，移植自 `pipeline.py::_vad_frames`。
 *
 * 关键点（经 `vad_diag.py` 验证）：每帧必须喂 64 个前文样本 + 512 个当前样本
 * （共 576），否则语音概率整体趋近 0；`state` 为 (2,1,128) 浮点张量并在帧间回灌；
 * `sr` 必须是 int64，否则模型报类型错误。
 */
class SileroVad(private val session: OrtSession) {

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()

    fun speechProbabilities(audio: FloatArray): FloatArray {
        val frame = PronunciationConstants.VAD_FRAME_SAMPLES
        val ctx = PronunciationConstants.VAD_CONTEXT_SAMPLES
        if (audio.size < frame) return FloatArray(0)

        val stateSize = 2 * 128
        val state = FloatArray(stateSize)
        val probabilities = FloatArray((audio.size - frame) / frame + 1)
        var frameIndex = 0

        val sr = OnnxTensor.createTensor(
            env,
            LongBuffer.wrap(LongArray(1) { PronunciationConstants.SAMPLE_RATE.toLong() }),
            longArrayOf(1),
        )
        try {
            var start = 0
            while (start <= audio.size - frame) {
                val input = FloatArray(ctx + frame)
                if (start > 0) {
                    System.arraycopy(audio, start - ctx, input, 0, ctx)
                }
                System.arraycopy(audio, start, input, ctx, frame)

                val inputTensor = OnnxTensor.createTensor(
                    env,
                    FloatBuffer.wrap(input),
                    longArrayOf(1, (ctx + frame).toLong()),
                )
                val stateTensor = OnnxTensor.createTensor(
                    env,
                    FloatBuffer.wrap(state),
                    longArrayOf(2, 1, 128),
                )
                try {
                    val result = session.run(
                        mapOf("input" to inputTensor, "state" to stateTensor, "sr" to sr),
                    )
                    result.use { outputs ->
                        val probs = outputs.get(0) as ai.onnxruntime.OnnxTensor
                        probabilities[frameIndex++] = probs.floatBuffer.get(0)
                        val nextState = (outputs.get(1) as ai.onnxruntime.OnnxTensor).floatBuffer
                        nextState.get(state)
                    }
                } finally {
                    inputTensor.close()
                    stateTensor.close()
                }
                start += frame
            }
        } finally {
            sr.close()
        }
        return probabilities
    }
}
