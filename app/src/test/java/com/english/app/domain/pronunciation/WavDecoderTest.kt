package com.english.app.domain.pronunciation

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WavDecoderTest {

    @Test
    fun decode_skipsUnknownChunksAndDownmixesToMono() {
        val bytes = wavBytes(
            channels = 2,
            sampleRate = 48_000,
            frames = 300,
            left = 1000,
            right = 3000,
            junkSize = 28,
        )

        val decoded = WavDecoder.decode(bytes)

        assertEquals(48_000, decoded.sampleRate)
        assertEquals(300, decoded.samples.size)
        val expected = 2000.0 / 32768.0
        for (v in decoded.samples) {
            assertEquals(expected, v.toDouble(), 1e-7)
        }
    }

    @Test
    fun decodeAs16k_resamplesToTargetRate() {
        val bytes = wavBytes(channels = 1, sampleRate = 48_000, frames = 480, left = 8000, right = 8000)

        val samples = WavDecoder.decodeAs16k(bytes)

        assertEquals(160, samples.size)
        // 首尾各若干样本受零填充边界影响，取中段验证直流增益
        assertEquals(8000.0 / 32768.0, samples[80].toDouble(), 1e-3)
    }

    @Test
    fun decode_keepsNativeRateFor16kInput() {
        val bytes = wavBytes(channels = 1, sampleRate = 16_000, frames = 100, left = 100, right = 100)

        val decoded = WavDecoder.decode(bytes)

        assertEquals(16_000, decoded.sampleRate)
        assertEquals(100, decoded.samples.size)
    }

    @Test
    fun decode_rejectsNonPcmFormat() {
        val bytes = wavBytes(channels = 1, sampleRate = 16_000, frames = 10, left = 0, right = 0, formatTag = 3)

        assertThrows(WavFormatException::class.java) { WavDecoder.decode(bytes) }
    }

    @Test
    fun decode_rejectsMissingDataChunk() {
        val bytes = wavBytes(channels = 1, sampleRate = 16_000, frames = 10, left = 0, right = 0, withData = false)

        val error = assertThrows(WavFormatException::class.java) { WavDecoder.decode(bytes) }
        assertTrue(error.message!!.contains("data"))
    }

    @Test
    fun decode_rejectsEmptyDataChunk() {
        val bytes = wavBytes(channels = 1, sampleRate = 16_000, frames = 0, left = 0, right = 0)

        assertThrows(WavFormatException::class.java) { WavDecoder.decode(bytes) }
    }

    @Test
    fun decode_rejectsNonRiffHeader() {
        val bytes = ByteArray(64)

        assertThrows(WavFormatException::class.java) { WavDecoder.decode(bytes) }
    }

    @Test
    fun decode_rejectsWrongBlockAlign() {
        val bytes = wavBytes(channels = 2, sampleRate = 16_000, frames = 10, left = 0, right = 0, blockAlignOverride = 2)

        assertThrows(WavFormatException::class.java) { WavDecoder.decode(bytes) }
    }

    private fun wavBytes(
        channels: Int,
        sampleRate: Int,
        frames: Int,
        left: Int,
        right: Int,
        formatTag: Int = 1,
        junkSize: Int = 0,
        withData: Boolean = true,
        blockAlignOverride: Int? = null,
    ): ByteArray {
        val dataSize = frames * channels * 2
        val blockAlign = blockAlignOverride ?: (channels * 2)
        val out = ByteArrayOutputStream()
        fun str(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun le32(v: Int) = out.write(
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array(),
        )
        fun le16(v: Int) = out.write(
            ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array(),
        )

        str("RIFF")
        le32(36 + junkSize + 8 + 8 + dataSize)
        str("WAVE")
        if (junkSize > 0) {
            str("JUNK")
            le32(junkSize)
            repeat(junkSize) { out.write(0) }
        }
        str("fmt ")
        le32(16)
        le16(formatTag)
        le16(channels)
        le32(sampleRate)
        le32(sampleRate * blockAlign)
        le16(blockAlign)
        le16(16)
        if (withData) {
            str("data")
            le32(dataSize)
            repeat(frames) {
                le16(left)
                if (channels > 1) le16(right)
            }
        }
        return out.toByteArray()
    }
}
