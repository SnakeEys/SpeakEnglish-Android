package com.english.app.data.pronunciation

/**
 * `libespeakg2p.so` 的 JNI 入口（实现见 `app/src/main/cpp/espeak_g2p_jni.c`）。
 *
 * eSpeak 内部状态是全局的，调用方必须串行调用（[EspeakPhonemeProvider] 已加锁）。
 */
internal object EspeakBridge {

    init {
        System.loadLibrary("espeakg2p")
    }

    /** eSpeak 全局状态串行锁：G2P 与语音合成必须共用同一把锁。 */
    val lock = Any()

    /**
     * @param dataParentDir 含 `espeak-ng-data/` 子目录的目录（`filesDir/espeak`）。
     * @return 初始化成功返回采样率（`>= 0`），失败返回负数。
     */
    external fun initialize(dataParentDir: String): Int

    /** @return 0 表示成功（`EE_OK`），其余为 eSpeak 错误码。 */
    external fun setVoice(voiceName: String): Int

    /** @return IPA 音素串（`_` 分隔），失败返回 null。 */
    external fun textToPhonemes(text: String): String?

    /**
     * 用 eSpeak 合成单词读音到 16-bit 单声道 WAV。
     *
     * @param voice eSpeak 语音名（[com.english.app.domain.pronunciation.Accent.espeakVoice]）
     * @return 0 成功；负数为失败码。
     */
    external fun synthesizeToFile(text: String, voice: String, path: String): Int
}
