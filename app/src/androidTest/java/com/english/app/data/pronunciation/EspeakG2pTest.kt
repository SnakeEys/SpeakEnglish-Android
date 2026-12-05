package com.english.app.data.pronunciation

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.english.app.domain.pronunciation.Accent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 真机 G2P 验收：端侧 eSpeak 输出必须与 `build_lexicon.py`（PC 侧 phonemizer）
 * 的词表逐项一致，且所有音素都落在 `vocab.json` 中。
 *
 * 期望值来自 `resources/scripts/build_lexicon.py --words "thought receive comfortable world"`。
 */
@RunWith(AndroidJUnit4::class)
class EspeakG2pTest {

    private lateinit var context: Context
    private lateinit var provider: EspeakPhonemeProvider
    private lateinit var vocab: Set<String>

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        val installer = EspeakDataInstaller(AndroidAssetProvider(context.assets))
        val install = runBlocking {
            installer.install(EspeakDataInstaller.targetDir(context.filesDir))
        }
        assertTrue("eSpeak 数据安装失败: $install", install is DataInstall.Ready)

        vocab = InstrumentationRegistry.getInstrumentation().context.assets
            .open("vocab.json").use {
                EspeakPhonemeProvider.vocabOf(it.bufferedReader().readText())
            }
        assertTrue("vocab 过小: ${vocab.size}", vocab.size > 300)
        provider = EspeakPhonemeProvider(EspeakDataInstaller.dataParentDir(context.filesDir), vocab)
    }

    @Test
    fun phones_matchLexiconForEnGb() {
        assertPhones("thought", Accent.EnGb, listOf("θ", "ɔː", "t"))
        assertPhones("receive", Accent.EnGb, listOf("ɹ", "ɪ", "s", "iː", "v"))
        assertPhones("comfortable", Accent.EnGb, listOf("k", "ʌ", "m", "f", "t", "ə", "b", "əl"))
        assertPhones("world", Accent.EnGb, listOf("w", "ɜː", "l", "d"))
    }

    @Test
    fun phones_matchLexiconForEnUs() {
        assertPhones("thought", Accent.EnUs, listOf("θ", "ɔː", "t"))
        assertPhones("receive", Accent.EnUs, listOf("ɹ", "ᵻ", "s", "iː", "v"))
        assertPhones("comfortable", Accent.EnUs, listOf("k", "ʌ", "m", "f", "t", "ə", "b", "əl"))
        assertPhones("world", Accent.EnUs, listOf("w", "ɜː", "l", "d"))
    }

    @Test
    fun unknownWord_fallsBackToLetterRules() {
        // 词表外的词走 eSpeak 字母规则，结果仍是合法音素序列（不会崩）
        val phones = provider.phones("zzzq", Accent.EnGb)

        assertTrue("音素序列为空", phones.isNotEmpty())
        EspeakOutput.requireInVocab(phones, vocab)
    }

    @Test
    fun phones_coverAllSegmentsOfPunctuatedText() {
        // "December 4, 2024" 会被 eSpeak 在逗号处截断成多段；循环取尽后音素必须覆盖整句，
        // 而不是只返回第一段。
        val phones = provider.phones("December 4, 2024", Accent.EnGb)

        assertTrue("音素序列为空", phones.isNotEmpty())
        EspeakOutput.requireInVocab(phones, vocab)
        assertTrue(
            "多段音素应明显多于第一段: $phones",
            phones.size > 8,
        )
    }

    @Test
    fun phones_consecutiveCallsAreStable() {
        val first = provider.phones("world", Accent.EnGb)
        val second = provider.phones("world", Accent.EnGb)

        assertEquals("连续调用结果不一致（eSpeak 状态残留）", first, second)
    }

    private fun assertPhones(word: String, accent: Accent, expected: List<String>) {
        assertEquals("$word/$accent", expected, provider.phones(word, accent))
    }
}
