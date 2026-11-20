package com.english.app.domain.pronunciation

/** 评测口音。[espeakVoice] 是 eSpeak-NG 的语音名（en-GB 用 "en"）。 */
enum class Accent(val key: String, val espeakVoice: String) {
    EnGb("en-gb", "en"),
    EnUs("en-us", "en-us"),
}

/** 单词→音素来源。[MapPhonemeProvider] 供单测与离线词表使用，T11 起由 eSpeak 提供。 */
interface PhonemeProvider {

    fun phones(word: String, accent: Accent): List<String>
}

/** 固定词表实现；未收录单词抛 [MissingPhonemeException] 而不是返回空序列。 */
class MapPhonemeProvider(
    private val entries: Map<String, Map<Accent, List<String>>>,
) : PhonemeProvider {

    override fun phones(word: String, accent: Accent): List<String> {
        val key = word.lowercase()
        return entries[key]?.get(accent) ?: throw MissingPhonemeException(key)
    }
}
