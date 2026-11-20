package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.Accent
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** eSpeak 数据安装结果。 */
sealed interface DataInstall {

    data object Ready : DataInstall

    data class Failed(val message: String) : DataInstall
}

/**
 * 把 `assets/espeak-ng-data/` 复制到可写目录：eSpeak 用 `fopen` 读数据，
 * APK 内的 assets 不是真实文件路径，必须先落盘。
 *
 * 用 `.installed` 标记文件记录版本，命中则跳过（避免每次启动复制 832 KB）。
 */
class EspeakDataInstaller(private val assets: AssetProvider) {

    suspend fun install(targetParent: File): DataInstall {
        val marker = File(targetParent, MARKER)
        if (marker.isFile && marker.readText().trim() == VERSION) {
            return DataInstall.Ready
        }
        val target = File(targetParent, ASSET_DIR)
        return try {
            copyTree(ASSET_DIR, target)
            if (!targetParent.isDirectory && !targetParent.mkdirs()) {
                return DataInstall.Failed("无法创建目录: ${targetParent.absolutePath}")
            }
            marker.delete()
            marker.writeText(VERSION)
            DataInstall.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            DataInstall.Failed("复制 eSpeak 数据失败: ${e.message}")
        }
    }

    private fun copyTree(assetDir: String, targetDir: File) {
        val children = assets.list(assetDir)
        if (children.isEmpty()) return
        if (!targetDir.isDirectory && !targetDir.mkdirs()) {
            throw IOException("无法创建目录: ${targetDir.absolutePath}")
        }
        for (child in children) {
            val childAsset = "$assetDir/$child"
            if (assets.list(childAsset).isNotEmpty()) {
                copyTree(childAsset, File(targetDir, child))
                continue
            }
            val part = File(targetDir, "$child.part")
            val dest = File(targetDir, child)
            try {
                assets.copyTo(childAsset, part)
                dest.delete()
                if (!part.renameTo(dest)) {
                    throw IOException("改名为 ${dest.name} 失败")
                }
            } catch (e: IOException) {
                part.delete()
                throw e
            }
        }
    }

    companion object {
        const val ASSET_DIR = "espeak-ng-data"
        const val MARKER = ".installed"
        const val VERSION = "espeak-ng-1.52.0"

        /** 安装到 `filesDir/espeak/`，eSpeak 数据目录为 `filesDir/espeak/espeak-ng-data`。 */
        fun targetDir(filesDir: File): File = File(filesDir, "espeak")

        /** 传给 [EspeakBridge.initialize] 的父目录。 */
        fun dataParentDir(filesDir: File): File = targetDir(filesDir)
    }
}
