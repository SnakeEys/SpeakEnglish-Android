package com.english.app.domain.pronunciation

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File

/**
 * 发音评测用 ONNX 会话工厂。
 *
 * 会话创建代价高（本机冷路径预算 15000 ms），因此整个应用只持有一次 [OrtEnvironment]，
 * 由使用方（探针 ViewModel）在创建后复用会话，避免每次评测重复加载 339 MB 模型。
 */
object OnnxSessions {

    private val environment: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    fun wav2vec2(modelFile: File): OrtSession = create(modelFile)

    fun sileroVad(modelFile: File): OrtSession = create(modelFile)

    private fun create(modelFile: File): OrtSession {
        require(modelFile.isFile) { "模型文件不存在: ${modelFile.absolutePath}" }
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
        }
        return environment.createSession(modelFile.absolutePath, options)
    }
}
