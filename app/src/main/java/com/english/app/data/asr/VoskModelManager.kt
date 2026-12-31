package com.english.app.data.asr

import android.content.Context
import android.os.StatFs
import android.util.Log
import com.english.app.data.pronunciation.ModelDownloader
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface VoskModelState {
    data object NotInstalled : VoskModelState
    data class Downloading(val percent: Int) : VoskModelState
    data object Installing : VoskModelState
    data object Ready : VoskModelState
    data class Failed(val message: String) : VoskModelState
}

/**
 * 进程内单例：Vosk 模型下载 → 校验 → 解压 → 目录原子替换。
 *
 * 单飞（进行中再次触发直接返回）；不提供主动取消，进程结束即中止，`.part` 保留供续传。
 * 与发音评分模型目录互不影响。
 */
class VoskModelManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow<VoskModelState>(VoskModelState.NotInstalled)
    val state: StateFlow<VoskModelState> = mutableState.asStateFlow()

    private val gate = Any()
    private var job: Job? = null

    /** 读取磁盘判定已安装/未安装；下载中不覆盖。 */
    fun refresh() {
        synchronized(gate) {
            if (job?.isActive == true) return
            mutableState.value =
                if (VoskModelFiles.isInstalled(appContext.filesDir)) {
                    VoskModelState.Ready
                } else {
                    VoskModelState.NotInstalled
                }
        }
    }

    /** 幂等：已有任务在跑时直接返回。 */
    fun download() {
        synchronized(gate) {
            if (job?.isActive == true) return
            job = scope.launch { runDownload() }
        }
    }

    private suspend fun runDownload() {
        try {
            val filesDir = appContext.filesDir
            val downloadDir = VoskModelFiles.downloadDir(filesDir)
            val staging = VoskModelFiles.stagingDir(filesDir)
            val modelDir = VoskModelFiles.modelDir(filesDir)

            val available = StatFs(filesDir.path).availableBytes
            if (available < MIN_FREE_BYTES) {
                fail("存储空间不足，需至少 150 MB")
                return
            }

            mutableState.value = VoskModelState.Downloading(0)
            val downloader = ModelDownloader(downloadDir)
            val download = downloader.download(VoskModelRemote.zipUrl()) { percent ->
                mutableState.value = VoskModelState.Downloading(percent)
            }
            if (download.isFailure) {
                val error = download.exceptionOrNull()
                fail("下载失败：${error?.message ?: error?.javaClass?.simpleName ?: "未知错误"}")
                return
            }

            // 复用 ModelDownloader 的 models.zip.part；收成正式 zip 文件再校验/解压。
            val part = File(downloadDir, ModelDownloader.PART_FILE)
            val zip = File(downloadDir, VoskModelFiles.ZIP_FILE)
            if (!part.isFile) {
                fail("模型包不存在")
                return
            }
            if (zip.exists()) zip.delete()
            if (!part.renameTo(zip)) {
                fail("无法保存模型包")
                return
            }

            if (VoskModelRemote.ZIP_SHA256.isNotBlank()) {
                val actual = sha256Of(zip)
                if (!actual.equals(VoskModelRemote.ZIP_SHA256, ignoreCase = true)) {
                    zip.delete()
                    fail("模型包校验失败")
                    return
                }
            } else {
                Log.w(TAG, "sha256 not pinned; skipping integrity check")
            }

            mutableState.value = VoskModelState.Installing
            val unzip = VoskModelUnzipper.unzipInto(zip, staging)
            if (unzip.isFailure) {
                val error = unzip.exceptionOrNull()
                fail(error?.message ?: "模型包解压失败")
                return
            }
            File(staging, VoskModelFiles.VERSION_FILE).writeText(VoskModelRemote.VERSION)
            replaceModelDir(staging, modelDir)
            zip.delete()
            mutableState.value = VoskModelState.Ready
            Log.i(TAG, "vosk model installed, version=${VoskModelRemote.VERSION}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e.message ?: e.javaClass.simpleName)
        }
    }

    /** 目录替换：旧目录先改名备份，新目录就位后删除备份；失败回滚。 */
    private fun replaceModelDir(staging: File, modelDir: File) {
        val backup = File(modelDir.parentFile, VoskModelFiles.BACKUP_DIR)
        backup.deleteRecursively()
        if (modelDir.exists()) {
            if (!modelDir.renameTo(backup)) {
                throw IOException("无法替换模型目录")
            }
            if (!staging.renameTo(modelDir)) {
                backup.renameTo(modelDir)
                throw IOException("无法替换模型目录")
            }
            backup.deleteRecursively()
        } else {
            modelDir.parentFile?.mkdirs()
            if (!staging.renameTo(modelDir)) {
                throw IOException("无法替换模型目录")
            }
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun fail(message: String) {
        Log.w(TAG, "vosk model download failed: $message")
        mutableState.value = VoskModelState.Failed(message)
    }

    companion object {
        private const val TAG = "VoskModel"
        private const val MIN_FREE_BYTES = 150L * 1024 * 1024

        @Volatile
        private var instance: VoskModelManager? = null

        fun get(context: Context): VoskModelManager =
            instance ?: synchronized(this) {
                instance ?: VoskModelManager(context.applicationContext).also { instance = it }
            }
    }
}
