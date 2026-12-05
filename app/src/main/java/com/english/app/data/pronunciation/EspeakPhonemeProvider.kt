package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.Accent
import com.english.app.domain.pronunciation.PhonemeProvider
import java.io.File

/**
 * 运行时 G2P：用打包的 eSpeak-NG 把单词转成与 `vocab.json` 一致的 IPA 音素序列。
 *
 * eSpeak 全局状态非线程安全，这里用锁串行化；一个实例对应一次 [initialize]。
 */
class EspeakPhonemeProvider(
    dataParentDir: File,
    private val vocab: Set<String>,
) : PhonemeProvider {

    private val lock = EspeakBridge.lock

    init {
        val rate = EspeakBridge.initialize(dataParentDir.absolutePath)
        if (rate < 0) {
            throw IllegalStateException("espeak-ng 数据加载失败: ${dataParentDir.absolutePath}")
        }
    }

    override fun phones(word: String, accent: Accent): List<String> = synchronized(lock) {
        val voice = EspeakBridge.setVoice(accent.espeakVoice)
        if (voice != 0) {
            throw IllegalStateException("espeak 语音不可用: ${accent.espeakVoice} (rc=$voice)")
        }
        val raw = EspeakBridge.textToPhonemes(word.lowercase())
            ?: throw IllegalStateException("eSpeak 未返回音素: $word")
        val phones = EspeakOutput.parse(raw)
        if (phones.isEmpty()) {
            throw IllegalStateException("eSpeak 音素为空: $word")
        }
        EspeakOutput.requireInVocab(phones, vocab)
        phones
    }

    companion object {

        /** 从 `vocab.json` 的 key 集合构造音素白名单。 */
        fun vocabOf(json: String): Set<String> =
            com.google.gson.JsonParser.parseString(json).asJsonObject.keySet()
    }
}
