package com.english.app.domain.pronunciation

import com.google.gson.JsonParser
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 与 `scipy.signal.resample_poly(audio, 16000, 48000)` 的 golden 数据比对。
 *
 * golden 由 `tools/pronunciation/dump_decode.py` 生成，输入是真实的
 * 48 kHz 立体声录音（含 `JUNK` chunk），因此同时覆盖解码与重采样。
 */
class PolyphaseResamplerTest {

    private val meta: Map<String, Meta> = loadMeta()

    @Test
    fun resample21_testWavMatchesGolden() = verifyFixture("test.wav")

    @Test
    fun resample21_test2WavMatchesGolden() = verifyFixture("test2.wav")

    @Test
    fun resample_upSamplesByRatio() {
        val input = FloatArray(100) { it * 0.01f }

        val out = PolyphaseResampler.resample(input, 16_000, 48_000)

        assertEquals(300, out.size)
    }

    private fun verifyFixture(name: String) {
        val wav = resolveFixtureWav(name)
        assumeTrue("缺少素材 $wav", wav.isFile)
        val expectedMeta = meta[name]
        assumeTrue("缺少 golden meta", expectedMeta != null)

        val decoded = WavDecoder.decode(wav)
        assertEquals(expectedMeta!!.inputRate, decoded.sampleRate)
        assertEquals(expectedMeta.samples * 3, decoded.samples.size)

        val resampled = PolyphaseResampler.resample(decoded.samples, decoded.sampleRate, 16_000)
        assertEquals(expectedMeta.samples, resampled.size)

        val golden = readFloat32(openGolden(name.replace(".wav", ".f32")))
        assertEquals(expectedMeta.goldenSamples, golden.size)
        var maxDiff = 0.0
        for (i in golden.indices) {
            maxDiff = max(maxDiff, abs(golden[i] - resampled[i].toDouble()))
        }
        assertTrue("最大偏差过大: $maxDiff", maxDiff <= 1.0 / 32768.0)
    }

    private fun resolveFixtureWav(name: String): File {
        val candidates = listOf(
            File("src/main/assets/testwav/$name"),
            File("app/src/main/assets/testwav/$name"),
        )
        return candidates.firstOrNull { it.isFile } ?: candidates.first()
    }

    private fun openGolden(name: String) =
        requireNotNull(javaClass.getResourceAsStream("/decode/$name")) { "缺少 golden: $name" }

    private fun readFloat32(stream: java.io.InputStream): DoubleArray =
        stream.use { input ->
            val bytes = input.readBytes()
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            DoubleArray(bytes.size / 4) { buffer.float.toDouble() }
        }

    private fun loadMeta(): Map<String, Meta> {
        val stream = javaClass.getResourceAsStream("/decode/meta.json") ?: return emptyMap()
        val root = JsonParser.parseString(stream.bufferedReader().use { it.readText() }).asJsonObject
        return root.entrySet().associate { (key, value) ->
            val obj = value.asJsonObject
            key to Meta(
                samples = obj.get("samples").asInt,
                inputRate = obj.get("input_rate").asInt,
                goldenSamples = obj.get("golden_samples").asInt,
            )
        }
    }

    private data class Meta(val samples: Int, val inputRate: Int, val goldenSamples: Int)
}
