package com.english.app.data.pronunciation

import java.io.File
import java.io.IOException

/** 下载触发口：让 [RemoteModelSource] 不直接依赖 Android 上下文，可在 JVM 单测注入。 */
interface ModelDownloadTrigger {

    fun ensureDownloading()
}

/**
 * 服务端模型来源：本地已具备完整模型时直接返回 [ModelInstall.Ready]，
 * 否则触发应用内下载并返回 [ModelInstall.Downloading]（下载完成后再由调用方重试安装）。
 *
 * 不回退到 assets，避免掩盖构建变体配置。
 */
class RemoteModelSource(private val trigger: ModelDownloadTrigger) : ModelSource {

    override suspend fun obtain(targetDir: File): ModelInstall {
        if (ModelFiles.REQUIRED.all { File(targetDir, it).isFile }) {
            val version = try {
                File(targetDir, ModelFiles.VERSION_FILE).readText().trim()
            } catch (e: IOException) {
                return ModelInstall.Failed(e.message ?: "读取模型版本失败")
            }
            return ModelInstall.Ready(targetDir, version)
        }
        trigger.ensureDownloading()
        return ModelInstall.Downloading
    }
}
