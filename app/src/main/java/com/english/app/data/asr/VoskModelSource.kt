package com.english.app.data.asr

import com.english.app.data.pronunciation.AssetProvider
import com.english.app.data.pronunciation.ModelDownloader
import java.io.File
import java.io.IOException

/**
 * Vosk 模型压缩包来源：debug 变体复制 APK 内置资产，release 变体从远端桶下载。
 * 只负责把压缩包落到 [targetZip]；SHA-256 校验、解压与目录替换统一由 [VoskModelManager] 执行。
 */
interface VoskModelSource {

    /** 把模型压缩包写入 [targetZip]；失败抛出 [IOException]。 */
    suspend fun obtainZip(targetZip: File, onProgress: (percent: Int) -> Unit)
}

/** debug：从 assets 复制内置模型包；内置包不压缩，进度只有 0 与 100。 */
class AssetVoskModelSource(
    private val assets: AssetProvider,
    private val assetPath: String = DEFAULT_ASSET_PATH,
) : VoskModelSource {

    override suspend fun obtainZip(targetZip: File, onProgress: (percent: Int) -> Unit) {
        targetZip.parentFile?.mkdirs()
        val part = File(targetZip.parentFile, targetZip.name + PART_SUFFIX)
        part.delete()
        onProgress(0)
        try {
            assets.copyTo(assetPath, part)
        } catch (e: IOException) {
            part.delete()
            throw IOException("无法读取内置模型包 $assetPath: ${e.message}", e)
        } catch (e: RuntimeException) {
            part.delete()
            throw IOException("无法读取内置模型包 $assetPath: ${e.message}", e)
        }
        if (targetZip.exists()) targetZip.delete()
        if (!part.renameTo(targetZip)) {
            part.delete()
            throw IOException("无法保存模型包")
        }
        onProgress(100)
    }

    companion object {
        const val DEFAULT_ASSET_PATH = "models/${VoskModelFiles.ZIP_FILE}"
        private const val PART_SUFFIX = ".part"
    }
}

/** release：从远端桶下载；复用 [ModelDownloader] 的 `.part` 续传。 */
class RemoteVoskModelSource : VoskModelSource {

    override suspend fun obtainZip(targetZip: File, onProgress: (percent: Int) -> Unit) {
        val dir = targetZip.parentFile ?: throw IOException("模型下载目录不可用")
        val download = ModelDownloader(dir).download(VoskModelRemote.zipUrl(), onProgress)
        val error = download.exceptionOrNull()
        if (error != null) {
            throw IOException(error.message ?: error.javaClass.simpleName, error)
        }
        val part = File(dir, ModelDownloader.PART_FILE)
        if (!part.isFile) {
            throw IOException("模型包不存在")
        }
        if (targetZip.exists()) targetZip.delete()
        if (!part.renameTo(targetZip)) {
            throw IOException("无法保存模型包")
        }
    }
}
