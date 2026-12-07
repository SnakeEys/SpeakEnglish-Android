package com.english.app.data.tts

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.english.app.data.pronunciation.EspeakBridge
import com.english.app.domain.pronunciation.Accent
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 单词发音：优先系统 TTS，缺失语言包/引擎不可用时回退 eSpeak-NG 离线合成。
 *
 * - TTS 首选项走 `TextToSpeech`，语言不可用不静默换口音（按钮由调用方置灰）；
 * - 回退合成在单线程执行器里跑，并与 G2P 共用 `EspeakBridge.lock` 串行化；
 * - 合成/播放失败通过 [onError] 通知调用方提示，不抛异常。
 */
class WordSpeaker(
    context: Context,
    private val onError: () -> Unit,
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null

    @Volatile
    private var ready = false

    fun init() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun isLanguageAvailable(accent: Accent): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        return try {
            selectCountryVoice(engine, accent) != null
        } catch (e: Exception) {
            false
        }
    }

    /** 播放单词读音；无对应 country voice 时回退 eSpeak（同样按口音区分 voice）。 */
    fun speak(word: String, accent: Accent) {
        val engine = tts
        if (engine != null) {
            val voice = if (ready) {
                try {
                    selectCountryVoice(engine, accent)
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
            if (voice != null) {
                Log.i(TAG, "tts voice=${voice.name} locale=${voice.locale} word=$word")
                engine.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) = Unit
                        override fun onError(utteranceId: String?) {
                            speakWithEspeak(word, accent)
                        }
                    },
                )
                val result = engine.speak(
                    word,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "word-${System.currentTimeMillis()}",
                )
                if (result == TextToSpeech.SUCCESS) return
            }
        }
        Log.i(TAG, "tts 不可用回退 eSpeak: word=$word accent=${accent.key}")
        speakWithEspeak(word, accent)
    }

    /** 选定指定 country 的 voice；无法精确匹配返回 null，不静默共用其它口音 voice。 */
    private fun selectCountryVoice(engine: TextToSpeech, accent: Accent): android.speech.tts.Voice? {
        val locale = localeOf(accent)
        val match = engine.voices.orEmpty()
            .filter {
                it.locale.language == locale.language &&
                    it.locale.country == locale.country &&
                    !it.isNetworkConnectionRequired
            }
            .minByOrNull { it.name }
        val applied = if (match != null) {
            engine.setVoice(match) == TextToSpeech.SUCCESS
        } else {
            engine.setLanguage(locale) >= TextToSpeech.LANG_COUNTRY_AVAILABLE
        }
        val voice = engine.voice
        return if (applied && voice != null) voice else null
    }

    private fun speakWithEspeak(word: String, accent: Accent) {
        executor.execute {
            val file = File(
                appContext.cacheDir,
                "word_speech/${accent.key}_${word.lowercase().hashCode()}.wav",
            )
            file.parentFile?.mkdirs()
            val result = try {
                synchronized(EspeakBridge.lock) {
                    EspeakBridge.synthesizeToFile(word, accent.espeakVoice, file.absolutePath)
                }
            } catch (e: Throwable) {
                Log.w(TAG, "eSpeak 合成失败: $word", e)
                -1
            }
            if (result != 0 || file.length() <= WAV_HEADER_BYTES) {
                Log.w(TAG, "eSpeak 合成不可用: $word rc=$result")
                mainHandler.post(onError)
                return@execute
            }
            mainHandler.post { play(file) }
        }
    }

    private fun play(file: File) {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    it.release()
                    if (player === it) player = null
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (player === mp) player = null
                    onError()
                    true
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.w(TAG, "播放合成音频失败", e)
            onError()
        }
    }

    fun shutdown() {
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "关闭 TTS 失败", e)
        }
        tts = null
        ready = false
        player?.release()
        player = null
        executor.shutdown()
    }

    private fun localeOf(accent: Accent): Locale = when (accent) {
        Accent.EnGb -> Locale.UK
        Accent.EnUs -> Locale.US
    }

    private companion object {
        const val TAG = "WordSpeaker"
        const val WAV_HEADER_BYTES = 44L
    }
}