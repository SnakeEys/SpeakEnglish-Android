package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.MissingPhonemeException

/**
 * eSpeak IPA 输出的清洗：去掉重音/长音边界符号与语言切换标记，
 * 按 `_` 切成音素序列。
 *
 * 例：`"θ_ˈɔː_t"` → `["θ", "ɔː", "t"]`；`"(en)h_ə_l_ˈəʊ"` → `["h", "ə", "l", "əʊ"]`。
 */
object EspeakOutput {

    private val LANGUAGE_SWITCH = Regex("\\([^)]*\\)")
    private const val STRESS_MARKS = "ˈˌ'-"

    fun parse(raw: String): List<String> {
        val cleaned = LANGUAGE_SWITCH.replace(raw, "")
        return cleaned
            .split('_')
            .map { token -> token.filter { it !in STRESS_MARKS }.trim() }
            .filter { it.isNotEmpty() }
    }

    /** 白名单校验：模型 vocab 之外的音素无法对齐，必须显式报错而不是静默丢弃。 */
    fun requireInVocab(phones: List<String>, vocab: Set<String>) {
        for (phone in phones) {
            if (phone !in vocab) throw MissingPhonemeException(phone)
        }
    }
}
