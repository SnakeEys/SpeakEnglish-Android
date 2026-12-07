package com.english.app.domain.pronunciation

/** 单词弹窗/单词本音标形态：strong 为单独朗读口径，weak 为句中弱读（无则 null）。 */
data class WordIpaForms(val strong: List<String>, val weak: List<String>?, val source: IpaSource)

enum class IpaSource { OVERRIDE, ESPEAK }

/**
 * 发音口径唯一入口（2.12.2）：
 * - 评分参考 reference：override > weak > eSpeak（plainWord=false 时仅 eSpeak）；
 * - 展示 display：strong = override > eSpeak；weak = WeakForms（vocab 校验）。
 * 全部经 vocab 校验，不把表外符号送进对齐。
 */
class WordPhonesResolver(
    private val phonemes: PhonemeProvider,
    private val vocab: Set<String>,
) {

    fun reference(word: String, plainWord: Boolean, accent: Accent): List<String> {
        if (plainWord) {
            PronunciationOverride.phonesOf(word, accent, vocab)?.let { return it }
            WeakForms.weakFormOf(word, vocab)?.let { return it }
        }
        return phonemes.phones(word, accent)
    }

    fun display(word: String, accent: Accent): WordIpaForms {
        val key = word.lowercase()
        val override = PronunciationOverride.phonesOf(key, accent, vocab)
        val strong = override ?: try {
            phonemes.phones(key, accent)
        } catch (e: Exception) {
            emptyList()
        }
        return WordIpaForms(
            strong = strong,
            weak = WeakForms.weakFormOf(key, vocab),
            source = if (override != null) IpaSource.OVERRIDE else IpaSource.ESPEAK,
        )
    }
}