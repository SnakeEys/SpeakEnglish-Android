package com.english.app.data.pronunciation

import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** 模型来源。两条实现（assets / 服务端）互斥选择。 */
interface ModelSource {

    suspend fun obtain(targetDir: File): ModelInstall
}

/**
 * 从 APK assets 搬迁内置模型到可写目录（ONNX Runtime 需要真实文件路径）。
 *
 * 规则固定为四条：先查齐必需文件 → 版本相同直接返回 → 逐文件
 * `.<name>.part` 拷贝后原子改名 → 任何异常清理半成品。
 */
class AssetModelSource(private val assets: AssetProvider) : ModelSource {

    override suspend fun obtain(targetDir: File): ModelInstall {
        val available = assets.list(ModelFiles.ASSET_DIR).toSet()
        val missing = ModelFiles.REQUIRED.filterNot { it in available }
        if (missing.isNotEmpty()) {
            return ModelInstall.Missing(missing)
        }

        val assetVersion = try {
            assets.readText("${ModelFiles.ASSET_DIR}/${ModelFiles.VERSION_FILE}").trim()
        } catch (e: IOException) {
            return ModelInstall.Failed(
                "无法读取 ${ModelFiles.ASSET_DIR}/${ModelFiles.VERSION_FILE}: ${e.message}",
            )
        }

        val versionFile = File(targetDir, ModelFiles.VERSION_FILE)
        if (versionFile.isFile && versionFile.readText().trim() == assetVersion) {
            return ModelInstall.Ready(targetDir, assetVersion)
        }

        if (!targetDir.isDirectory && !targetDir.mkdirs()) {
            return ModelInstall.Failed("无法创建模型目录: ${targetDir.absolutePath}")
        }

        for (name in ModelFiles.REQUIRED) {
            val part = File(targetDir, "$name.part")
            try {
                assets.copyTo("${ModelFiles.ASSET_DIR}/$name", part)
                val dest = File(targetDir, name)
                dest.delete()
                if (!part.renameTo(dest)) {
                    throw IOException("改名为 ${dest.name} 失败")
                }
            } catch (e: CancellationException) {
                part.delete()
                throw e
            } catch (e: IOException) {
                part.delete()
                return ModelInstall.Failed("写入 ${name} 失败: ${e.message}")
            }
        }
        return ModelInstall.Ready(targetDir, assetVersion)
    }
}
