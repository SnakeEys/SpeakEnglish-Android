package com.english.app.domain.pronunciation

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SilenceTrimmerTest {

    @Test
    fun trim_allSilenceIsInvalidAndKeepsAudio() {
        val audio = FloatArray(512 * 20)
        val probs = FloatArray(20)

        val result = SilenceTrimmer.trim(audio, probs)

        assertFalse(result.valid)
        assertEquals(0.0, result.speechSeconds, 1e-9)
        assertArrayEquals(audio, result.audio, 0f)
        assertEquals(0, result.startSample)
    }

    @Test
    fun trim_shortBurstIsInvalid() {
        val audio = FloatArray(512 * 70)
        // 2 s 静音（约 62 帧）中间夹 3 帧语音 = 0.096 s < 0.15 s
        val probs = FloatArray(70)
        probs[10] = 0.9f
        probs[11] = 0.9f
        probs[12] = 0.9f

        val result = SilenceTrimmer.trim(audio, probs)

        assertFalse(result.valid)
        assertEquals(0.096, result.speechSeconds, 1e-9)
    }

    @Test
    fun trim_padsAroundVoicedRegion() {
        val audio = FloatArray(512 * 20) { it * 0.001f }
        val probs = FloatArray(20)
        for (i in 10..19) probs[i] = 0.8f

        val result = SilenceTrimmer.trim(audio, probs)

        assertTrue(result.valid)
        assertEquals(10 * 0.032, result.speechSeconds, 1e-9)
        assertEquals(10 * 512 - 3200, result.startSample)
        // 尾部留白被夹到音频长度
        assertEquals(audio.size - result.startSample, result.audio.size)
        assertArrayEquals(audio.copyOfRange(result.startSample, audio.size), result.audio, 0f)
    }

    @Test
    fun trim_clampsStartToZero() {
        val audio = FloatArray(512 * 20) { it * 0.001f }
        val probs = FloatArray(20) { if (it in 0..4) 0.9f else 0f }

        val result = SilenceTrimmer.trim(audio, probs)

        assertTrue(result.valid)
        assertEquals(0, result.startSample)
        assertEquals(5 * 512 + 3200, result.audio.size)
    }
}
