package com.english.app.data.recorder

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class WavWriterTest {

    @Test
    fun header_hasCanonicalChunkLayout() {
        val header = WavWriter.header(
            dataBytes = 32000,
            sampleRate = 16000,
            channels = 1,
            bitsPerSample = 16,
        )

        assertEquals(WavWriter.HEADER_SIZE, header.size)
        assertArrayEquals("RIFF".toByteArray(), header.copyOfRange(0, 4))
        assertArrayEquals("WAVE".toByteArray(), header.copyOfRange(8, 12))
        assertArrayEquals("fmt ".toByteArray(), header.copyOfRange(12, 16))
        assertArrayEquals("data".toByteArray(), header.copyOfRange(36, 40))
    }

    @Test
    fun header_encodesLengthsAndFormatLittleEndian() {
        val header = WavWriter.header(
            dataBytes = 32000,
            sampleRate = 16000,
            channels = 1,
            bitsPerSample = 16,
        )

        assertEquals(32036, header.intLe(4))
        assertEquals(16, header.intLe(16))
        assertEquals(1, header.shortLe(20))
        assertEquals(1, header.shortLe(22))
        assertEquals(16000, header.intLe(24))
        assertEquals(32000, header.intLe(28))
        assertEquals(2, header.shortLe(32))
        assertEquals(16, header.shortLe(34))
        assertEquals(32000, header.intLe(40))
    }

    @Test
    fun header_stereoReflectsBlockAlign() {
        val header = WavWriter.header(
            dataBytes = 100,
            sampleRate = 44100,
            channels = 2,
            bitsPerSample = 16,
        )

        assertEquals(4, header.shortLe(32))
        assertEquals(176400, header.intLe(28))
    }

    private fun ByteArray.intLe(offset: Int): Int {
        return (this[offset].toInt() and 0xFF) or
            ((this[offset + 1].toInt() and 0xFF) shl 8) or
            ((this[offset + 2].toInt() and 0xFF) shl 16) or
            ((this[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun ByteArray.shortLe(offset: Int): Int {
        return (this[offset].toInt() and 0xFF) or ((this[offset + 1].toInt() and 0xFF) shl 8)
    }
}
