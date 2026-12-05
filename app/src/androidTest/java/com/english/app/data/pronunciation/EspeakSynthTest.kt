package com.english.app.data.pronunciation

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.english.app.domain.pronunciation.Accent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** eSpeak 离线合成兜底：WAV 头合法、PCM 非空、重复合成稳定。 */
@RunWith(AndroidJUnit4::class)
class EspeakSynthTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        val installer = EspeakDataInstaller(AndroidAssetProvider(context.assets))
        val install = runBlocking {
            installer.install(EspeakDataInstaller.targetDir(context.filesDir))
        }
        assertTrue("eSpeak 数据安装失败: $install", install is DataInstall.Ready)
        val rate = EspeakBridge.initialize(EspeakDataInstaller.dataParentDir(context.filesDir).absolutePath)
        assertTrue("eSpeak 初始化失败: $rate", rate >= 0)
    }

    @Test
    fun synthesize_producesNonEmptyWav() {
        val file = File(context.cacheDir, "synth_test.wav")
        file.delete()

        val result = EspeakBridge.synthesizeToFile("hello", Accent.EnGb.espeakVoice, file.path)

        assertEquals(0, result)
        assertTrue("WAV 为空", file.length() > 44)
        val bytes = file.readBytes()
        assertEquals('R'.code.toByte(), bytes[0])
        assertEquals('I'.code.toByte(), bytes[1])
        assertEquals('F'.code.toByte(), bytes[2])
        assertEquals('F'.code.toByte(), bytes[3])
        assertTrue("PCM 数据为空", (file.length() - 44) > 1000)
        file.delete()
    }

    @Test
    fun synthesize_repeatedCallsStayStableAndKeepG2pWorking() {
        val first = File(context.cacheDir, "synth_a.wav")
        val second = File(context.cacheDir, "synth_b.wav")

        assertEquals(0, EspeakBridge.synthesizeToFile("world", Accent.EnGb.espeakVoice, first.path))
        assertEquals(0, EspeakBridge.synthesizeToFile("world", Accent.EnGb.espeakVoice, second.path))

        assertTrue(first.length() > 44)
        assertTrue(second.length() > 44)
        val raw = EspeakBridge.textToPhonemes("world")
        assertTrue("合成后 G2P 失效", raw != null && raw.isNotEmpty())
        first.delete()
        second.delete()
    }
}