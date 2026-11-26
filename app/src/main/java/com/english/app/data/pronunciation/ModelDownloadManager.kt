package com.english.app.data.pronunciation

import android.content.Context
import android.os.StatFs
import android.util.Log
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 应用进程内的模型下载：下载 → 校验版本 → 解压 → 目录原子替换。
 *
 * 同一进程只跑一个任务（重复触发直接返回），不提供主动取消；进程结束即中止，
 * 已下载的 `models.zip.part` 保留供下次续传。
 */
class ModelDownloadManager private constructor(private val appContext: Context) :
    ModelDownloadTrigger {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow<ModelDownloadState>(ModelDownloadState.Idle)
    val state: StateFlow<ModelDownloadState> = mutableState.asStateFlow()

    private val gate = Any()
    private var job: Job? = null

    /** 幂等：已有任务在跑时直接返回；否则从下载开始。 */
    override fun ensureDownloading() {
        start()
    }

    /** 失败后重试：与 [ensureDownloading] 同一入口，语义上由 UI 决定何时点。 */
    fun retry() {
        start()
    }

    private fun start() {
        synchronized(gate) {
            if (job?.isActive == true) return
            mutableState.value = ModelDownloadState.Downloading(0)
            job = scope.launch { runDownload() }
        }
    }

    private suspend fun runDownload() {
        try {
            val filesDir = appContext.filesDir
            val downloadDir = File(filesDir, DOWNLOAD_DIR)
            val staging = File(filesDir, STAGING_DIR)
            val models = PronunciationModels.modelsDir(filesDir)

            val available = StatFs(filesDir.path).availableBytes
            if (available < MIN_FREE_BYTES) {
                fail("存储空间不足，需至少 600 MB")
                return
            }

            val checker = ModelVersionChecker.create(appContext)
            val startVersion = checker.fetchRemoteVersion().getOrElse { error ->
                fail("获取模型版本失败：${error.message ?: error.javaClass.simpleName}")
                return
            }

            val downloader = ModelDownloader(downloadDir)
            val download = downloader.download(ModelRemote.zipUrl()) { percent ->
                mutableState.value = ModelDownloadState.Downloading(percent)
            }
            if (download.isFailure) {
                val error = download.exceptionOrNull()
                fail("下载失败：${error?.message ?: error?.javaClass?.simpleName ?: "未知错误"}")
                return
            }

            mutableState.value = ModelDownloadState.Verifying
            val currentVersion = checker.fetchRemoteVersion().getOrElse { error ->
                fail("获取模型版本失败：${error.message ?: error.javaClass.simpleName}")
                return
            }
            if (currentVersion != startVersion) {
                fail("模型版本已更新，请重试")
                return
            }

            mutableState.value = ModelDownloadState.Installing
            val zip = File(downloadDir, ModelDownloader.PART_FILE)
            val unzip = ModelUnzipper.unzipInto(zip, staging)
            if (unzip.isFailure) {
                val error = unzip.exceptionOrNull()
                fail(error?.message ?: "模型包解压失败")
                return
            }
            File(staging, ModelFiles.VERSION_FILE).writeText(currentVersion)
            replaceModels(staging, models)
            zip.delete()
            mutableState.value = ModelDownloadState.Completed(currentVersion)
            Log.i(TAG, "model downloaded, version=$currentVersion")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e.message ?: e.javaClass.simpleName)
        }
    }

    /** 目录替换：旧目录先改名备份，新目录就位后删除备份；失败回滚。 */
    private fun replaceModels(staging: File, models: File) {
        val backup = File(models.parentFile, BACKUP_DIR)
        backup.deleteRecursively()
        if (models.exists()) {
            if (!models.renameTo(backup)) {
                throw IOException("无法替换模型目录")
            }
            if (!staging.renameTo(models)) {
                backup.renameTo(models)
                throw IOException("无法替换模型目录")
            }
            backup.deleteRecursively()
        } else {
            models.parentFile?.mkdirs()
            if (!staging.renameTo(models)) {
                throw IOException("无法替换模型目录")
            }
        }
    }

    private fun fail(message: String) {
        Log.w(TAG, "model download failed: $message")
        mutableState.value = ModelDownloadState.Failed(message)
    }

    companion object {
        private const val TAG = "ModelDownloadManager"
        private const val DOWNLOAD_DIR = "models-download"
        private const val STAGING_DIR = "models-staging"
        private const val BACKUP_DIR = "models.old"
        private const val MIN_FREE_BYTES = 600L * 1024 * 1024

        @Volatile
        private var instance: ModelDownloadManager? = null

        fun get(context: Context): ModelDownloadManager =
            instance ?: synchronized(this) {
                instance ?: ModelDownloadManager(context.applicationContext).also { instance = it }
            }
    }
}
