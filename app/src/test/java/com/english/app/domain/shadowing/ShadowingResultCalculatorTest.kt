package com.english.app.domain.shadowing

import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShadowingResultCalculatorTest {

    @Test
    fun calculate_emptyScores_returnsNoScore() {
        val result = ShadowingResultCalculator.calculate(segments(3), emptyMap())

        assertNull(result.overallScore)
        assertEquals(3, result.totalSegments)
        assertEquals(0, result.scoredSegments)
        assertNull(result.highest)
        assertNull(result.lowest)
    }

    @Test
    fun calculate_allScored_averagesAndCoversAll() {
        val result = ShadowingResultCalculator.calculate(
            segments(3),
            mapOf(0 to 80, 1 to 90, 2 to 70),
        )

        assertEquals(
            ShadowingResult(
                overallScore = 80,
                totalSegments = 3,
                scoredSegments = 3,
                highest = null,
                lowest = null,
            ),
            result,
        )
    }

    @Test
    fun calculate_partialScores_excludesUnscored() {
        val result = ShadowingResultCalculator.calculate(
            segments(4),
            mapOf(0 to 80, 2 to 70),
        )

        assertEquals(75, result.overallScore)
        assertEquals(2, result.scoredSegments)
        assertEquals(4, result.totalSegments)
    }

    @Test
    fun calculate_roundsHalfUp() {
        val result = ShadowingResultCalculator.calculate(
            segments(2),
            mapOf(0 to 80, 1 to 85),
        )

        assertEquals(83, result.overallScore)
    }

    @Test
    fun calculate_scoreBounds() {
        assertEquals(
            0,
            ShadowingResultCalculator.calculate(segments(1), mapOf(0 to 0)).overallScore,
        )
        assertEquals(
            100,
            ShadowingResultCalculator.calculate(segments(1), mapOf(0 to 100)).overallScore,
        )
    }

    @Test
    fun calculate_ignoresInvalidIndexesAndScores() {
        val result = ShadowingResultCalculator.calculate(
            segments(2),
            mapOf(-1 to 90, 0 to 101, 1 to 70, 9 to 90),
        )

        assertEquals(70, result.overallScore)
        assertEquals(1, result.scoredSegments)
    }

    private fun segments(count: Int): List<ShadowingSegment> = List(count) { index ->
        ShadowingSegment(
            id = "s$index",
            text = "segment $index",
            audio = MediaSource.Asset("audio/demo.mp3"),
            startMs = index * 1_000L,
            endMs = (index + 1) * 1_000L,
        )
    }
}
