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
}
