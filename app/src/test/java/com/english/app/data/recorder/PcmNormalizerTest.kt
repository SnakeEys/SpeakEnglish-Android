package com.english.app.data.recorder

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class PcmNormalizerTest {

    @Test
    fun gainFor_zeroOrNegative_returnsUnity() {
        assertEquals(1f, PcmNormalizer.gainFor(0), 0f)
        assertEquals(1f, PcmNormalizer.gainFor(-1), 0f)
    }

    @Test
    fun gainFor_quietSignal_clampsToMaxGain() {
        assertEquals(PcmNormalizer.MAX_GAIN, PcmNormalizer.gainFor(1000), 0f)
    }

    @Test
    fun gainFor_loudSignal_targetsPeak() {
        assertEquals(0.7646f, PcmNormalizer.gainFor(30000), 0.001f)
    }

    @Test
    fun amplify_scalesAndClips() {
        val samples = shortArrayOf(1000, -1000, 30000)

        val amplified = PcmNormalizer.amplify(samples, 16f)

        assertArrayEquals(shortArrayOf(16000, -16000, Short.MAX_VALUE), amplified)
    }

    @Test
    fun peakOf_returnsMaxMagnitude() {
        assertEquals(30000, PcmNormalizer.peakOf(shortArrayOf(100, -30000, 200)))
    }

    @Test
    fun amplify_unityGain_returnsCopy() {
        val samples = shortArrayOf(100, -200, 300)

        val amplified = PcmNormalizer.amplify(samples, 1f)

        assertNotSame(samples, amplified)
        assertArrayEquals(samples, amplified)
    }
}
