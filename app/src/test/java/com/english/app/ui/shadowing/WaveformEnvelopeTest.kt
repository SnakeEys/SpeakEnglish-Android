package com.english.app.ui.shadowing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformEnvelopeTest {

    @Test
    fun barCount_isOddWithUniqueCenter() {
        assertEquals(1, WaveformEnvelope.BAR_COUNT % 2)
        assertEquals(
            WaveformEnvelope.BAR_COUNT - 1 - WaveformEnvelope.CENTER_INDEX,
            WaveformEnvelope.CENTER_INDEX,
        )
    }

    @Test
    fun weight_isSymmetricAroundCenter() {
        val center = WaveformEnvelope.CENTER_INDEX
        for (distance in 1..center) {
            assertEquals(
                WaveformEnvelope.weightFor(center - distance),
                WaveformEnvelope.weightFor(center + distance),
                1e-6f,
            )
            assertEquals(distance, WaveformEnvelope.sampleDistance(center - distance))
            assertEquals(distance, WaveformEnvelope.sampleDistance(center + distance))
        }
    }

    @Test
    fun weight_decreasesToEdgeWeight() {
        val center = WaveformEnvelope.CENTER_INDEX
        assertEquals(1f, WaveformEnvelope.weightFor(center), 1e-6f)
        assertEquals(WaveformEnvelope.EDGE_WEIGHT, WaveformEnvelope.weightFor(0), 1e-6f)
        assertEquals(
            WaveformEnvelope.EDGE_WEIGHT,
            WaveformEnvelope.weightFor(WaveformEnvelope.BAR_COUNT - 1),
            1e-6f,
        )
        for (index in 1..center) {
            assertTrue(
                WaveformEnvelope.weightFor(center + index) <
                    WaveformEnvelope.weightFor(center + index - 1),
            )
        }
    }

    @Test
    fun centerFraction_growsWithLevel() {
        val quiet = WaveformEnvelope.centerFraction(0.2f)
        val normal = WaveformEnvelope.centerFraction(0.6f)
        val loud = WaveformEnvelope.centerFraction(1f)
        assertTrue(quiet < normal)
        assertTrue(normal < loud)
        assertEquals(1f, loud, 1e-6f)
        assertTrue(normal / quiet >= 1.5f)
    }

    @Test
    fun fraction_clampsLevelAndKeepsCenterHighest() {
        assertEquals(0f, WaveformEnvelope.fractionFor(-1f, WaveformEnvelope.CENTER_INDEX), 0f)
        assertEquals(1f, WaveformEnvelope.fractionFor(3f, WaveformEnvelope.CENTER_INDEX), 0f)
        for (index in 0 until WaveformEnvelope.BAR_COUNT) {
            if (index == WaveformEnvelope.CENTER_INDEX) continue
            assertTrue(
                WaveformEnvelope.fractionFor(0.8f, index) <
                    WaveformEnvelope.fractionFor(0.8f, WaveformEnvelope.CENTER_INDEX),
            )
        }
    }

    @Test
    fun fractions_areSymmetricAndPeakAtCenter() {
        val newestFirst = floatArrayOf(0.9f, 0.3f, 0.7f, 0.2f, 0.05f)
        val fractions = WaveformEnvelope.fractionsNewestFirst(newestFirst)
        val center = WaveformEnvelope.CENTER_INDEX
        assertEquals(0.9f, fractions[center], 1e-6f)
        for (distance in 1..center) {
            assertEquals(fractions[center - distance], fractions[center + distance], 1e-6f)
            assertTrue(fractions[center + distance] <= fractions[center + distance - 1])
        }
    }

    @Test
    fun fractions_decayMonotonicallyEvenWhenOlderSampleIsLouder() {
        // 历史里有比当前更响的样本时，包络仍自中心向外单调递减，中心保持最高。
        val fractions = WaveformEnvelope.fractionsNewestFirst(floatArrayOf(0.2f, 1f, 1f, 1f))
        val center = WaveformEnvelope.CENTER_INDEX
        assertEquals(0.2f, fractions[center], 1e-6f)
        for (distance in 1..center) {
            assertTrue(fractions[center + distance] <= fractions[center + distance - 1])
        }
    }

    @Test
    fun fractions_ignoreSilenceAndMissingSamples() {
        val silent = WaveformEnvelope.fractionsNewestFirst(FloatArray(0))
        assertTrue(silent.all { it == 0f })
        val empty = WaveformEnvelope.fractionsNewestFirst(floatArrayOf(0f, 0.8f))
        assertTrue(empty.all { it == 0f })
    }

    @Test
    fun fractions_reuseOutBufferWithoutStaleValues() {
        val out = FloatArray(WaveformEnvelope.BAR_COUNT) { 1f }
        WaveformEnvelope.fractionsNewestFirst(FloatArray(WaveformEnvelope.CENTER_INDEX + 1) { 0.6f }, out)
        val first = out.copyOf()
        // 再次调用（电平更低）时必须覆盖旧值，不残留上一次的柱高。
        WaveformEnvelope.fractionsNewestFirst(FloatArray(WaveformEnvelope.CENTER_INDEX + 1) { 0.2f }, out)
        val center = WaveformEnvelope.CENTER_INDEX
        assertEquals(0.2f, out[center], 1e-6f)
        assertTrue(out[center + 5] < first[center + 5])
        for (distance in 1..center) {
            assertEquals(out[center - distance], out[center + distance], 1e-6f)
        }
    }
}
