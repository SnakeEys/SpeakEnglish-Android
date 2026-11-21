package com.english.app.data.pronunciation

import android.content.Context
import android.util.Log
import com.english.app.domain.pronunciation.CtcAligner
import com.english.app.domain.pronunciation.OnnxSessions
import com.english.app.domain.pronunciation.PronunciationAssessor
import com.english.app.domain.pronunciation.SileroVad
import com.english.app.domain.pronunciation.Wav2Vec2Session
import com.google.gson.JsonParser
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * 发音模型运行时：把 assets 里的模型首拷到 `filesDir/models`，再建 ONNX 会话与评测器。
 *
 * 规则固定：幂等单飞（重复调用只在首次真正拷贝/建会话）、失败不抛给调用方而落在
 * [state] 里、模型只从 APK assets 拷贝，不发网络请求。
 */
class PronunciationModels(private val context: Context) {

    private val gate = PrepareGate()
    private val mutableState = MutableStateFlow<ModelState>(ModelState.NotPrepared)
    val state: StateFlow<ModelState> = mutableState.asStateFlow()

    @Volatile
    private var built: PronunciationAssessor? = null

    suspend fun prepare(): ModelState = gate.once {
        val current = mutableState.value
        if (current is ModelState.Ready && built != null) return@once current
        mutableState.value = ModelState.Copying
        withContext(Dispatchers.IO) { install() }.also { mutableState.value = it }
    }

    /** 本地是否已有完整模型文件；有则调用方可以 prepare() 走版本相同的快路径。 */
    fun isInstalled(): Boolean {
        val dir = modelsDir(context.filesDir)
        return AssetModelSource.REQUIRED.all { File(dir, it).isFile }
    }

    /** 未就绪时返回 null；UI 据此显示「发音评分未就绪」。 */
    fun assessor(): PronunciationAssessor? = built

    private suspend fun install(): ModelState {
        val assets = AndroidAssetProvider(context.assets)
        val models = ModelInstaller(AssetModelSource(assets)).install(modelsDir(context.filesDir))
        if (models !is ModelInstall.Ready) return models.toState()

        val espeak = EspeakDataInstaller(assets)
            .install(EspeakDataInstaller.targetDir(context.filesDir))
        if (espeak is DataInstall.Failed) return ModelState.Failed(espeak.message)

        return try {
            built = buildAssessor(models)
            Log.i(TAG, "ready, model=${models.version}")
            ModelState.Ready(models.version)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ModelState.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun buildAssessor(models: ModelInstall.Ready): PronunciationAssessor {
        val phoneToIndex = JsonParser.parseString(File(models.dir, "vocab.json").readText())
            .asJsonObject
            .entrySet()
            .associate { (phone, index) -> phone to index.asInt }
        val vadSession = OnnxSessions.sileroVad(File(models.dir, "silero_vad.onnx"))
        val acousticSession = OnnxSessions.wav2vec2(File(models.dir, "wav2vec2_espeak_int8.onnx"))
        val provider = EspeakPhonemeProvider(
            dataParentDir = EspeakDataInstaller.dataParentDir(context.filesDir),
            vocab = phoneToIndex.keys,
        )
        return PronunciationAssessor(
            vad = SileroVad(vadSession),
            acoustic = Wav2Vec2Session(acousticSession),
            aligner = CtcAligner(phoneToIndex),
            phoneToIndex = phoneToIndex,
            phonemes = provider,
            modelVersion = models.version,
        )
    }

    private fun ModelInstall.toState(): ModelState = when (this) {
        is ModelInstall.Ready -> ModelState.Ready(version)
        is ModelInstall.Missing -> ModelState.NotReady(missing)
        is ModelInstall.Failed -> ModelState.Failed(message)
        ModelInstall.NotImplemented -> ModelState.Failed("服务端模型下载尚未实现")
    }

    companion object {
        private const val TAG = "PronunciationModels"

        fun modelsDir(filesDir: File): File = File(filesDir, "models")
    }
}

/**
 * 进程级模型单例：会话创建昂贵（339 MB 模型），多个跟读页共用同一份。
 *
 * 与 [com.english.app.data.player.AudioPlayerProvider] 一样不提供释放入口，
 * 持有方只读状态，不负责销毁。
 */
object PronunciationProvider {

    private var instance: PronunciationModels? = null

    @Synchronized
    fun models(context: Context): PronunciationModels {
        return instance ?: PronunciationModels(context.applicationContext).also { instance = it }
    }
}
