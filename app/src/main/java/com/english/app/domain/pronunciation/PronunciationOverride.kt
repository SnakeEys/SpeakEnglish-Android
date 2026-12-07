package com.english.app.domain.pronunciation

/**
 * 手工发音覆盖表：修正 eSpeak G2P 的已知偏差；表内音素须在 vocab 内，缺失即回退。
 *
 * 覆盖只属于发音解析层，不改变评分算法与词表；新增条目必须同时补单测与 vocab 校验。
 */
object PronunciationOverride {

    private val OVERRIDE: Map<String, Map<Accent, List<String>>> = mapOf(
        // eSpeak 英音实际输出 /ˈansə/（去重音后 /ansə/）；标准英音为 /ˈɑːnsə/。美音 eSpeak 正常，不覆盖。
        "answer" to mapOf(Accent.EnGb to listOf("ɑː", "n", "s", "ə")),
    )

    /** @return 已通过 vocab 校验的覆盖音素序列；无覆盖或音素缺失返回 null。 */
    fun phonesOf(word: String, accent: Accent, vocab: Set<String>): List<String>? {
        val phones = OVERRIDE[word.lowercase()]?.get(accent) ?: return null
        return phones.takeIf { sequence -> sequence.all { it in vocab } }
    }
}