package com.english.app.data.dictionary

import android.content.Context
import android.util.Log
import com.english.app.data.wordbook.savedWordRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * 进程内词典单任务：安装状态流、查词入口与「就绪后回填空白释义」。
 *
 * 首次查词由 UI 显式触发 [ensureReady]，不后台自动下载、不在蜂窝下静默消耗流量；
 * 安装前关闭旧连接，安装失败保留旧版本与失败状态供重试。
 */
class DictionaryManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val filesDir: File = appContext.filesDir

    private val mutableState = MutableStateFlow<DictionaryState>(initialState(filesDir))
    val state: StateFlow<DictionaryState> = mutableState.asStateFlow()

    private val repository = DictionaryRepository(filesDir) { mutableState.value }
    private val installer = DictionaryInstaller(filesDir)
    private val source: DictionarySource = createDictionarySource(appContext, installer)
    private val savedWords = savedWordRepository(appContext)

    private val gate = Any()
    private var job: Job? = null

    fun ensureReady() {
        if (DictionaryFiles.isInstalled(filesDir)) {
            mutableState.value = DictionaryState.Ready(
                DictionaryFiles.localVersion(filesDir) ?: 1,
            )
            return
        }
        synchronized(gate) {
            if (job?.isActive == true) return
            job = scope.launch { runInstall() }
        }
    }

    private suspend fun runInstall() {
        mutableState.value = DictionaryState.Downloading(0)
        val result = try {
            source.ensureReady { percent ->
                if (percent >= 100) {
                    mutableState.value = DictionaryState.Installing
                } else {
                    mutableState.value = DictionaryState.Downloading(percent)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "词典安装异常", e)
            DictionaryInstallResult.Failed(e.message ?: "词典安装失败")
        }
        when (result) {
            is DictionaryInstallResult.Ready -> {
                repository.close()
                mutableState.value = DictionaryState.Ready(result.version)
                backfillEmptyMeanings()
            }
            is DictionaryInstallResult.Failed -> {
                mutableState.value = DictionaryState.Failed(result.reason)
            }
        }
    }

    /** 只回填 `meaning = ''` 的收藏词；不覆盖用户已有快照。 */
    private fun backfillEmptyMeanings() {
        try {
            val words = savedWords.loadAll().filter { it.meaning.isBlank() }
            for (word in words) {
                val outcome = repository.lookup(word.word)
                if (outcome is LookupOutcome.Found) {
                    savedWords.updateMeaningIfEmpty(word.word, outcome.meaning)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "回填词典释义失败", e)
        }
    }

    fun lookup(word: String): LookupOutcome = repository.lookup(word)

    companion object {

        private const val TAG = "DictionaryManager"

        @Volatile
        private var instance: DictionaryManager? = null

        private fun initialState(filesDir: File): DictionaryState {
            val version = DictionaryFiles.localVersion(filesDir)
            return if (version != null && DictionaryFiles.isInstalled(filesDir)) {
                DictionaryState.Ready(version)
            } else {
                DictionaryState.NotInstalled
            }
        }

        fun get(context: Context): DictionaryManager =
            instance ?: synchronized(this) {
                instance ?: DictionaryManager(context).also { instance = it }
            }
    }
}