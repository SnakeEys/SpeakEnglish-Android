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

        assertEquals(80, result.overallScore)
        assertEquals(3, result.totalSegments)
        assertEquals(3, result.scoredSegments)
    }

    @Test
    fun calculate_singleScore_highestAndLowestSame() {
        val result = ShadowingResultCalculator.calculate(
            segmentsOf("only"),
            mapOf(0 to 80),
        )

        val expected = ShadowingScoredSegment(0, "only", 80)
        assertEquals(expected, result.highest)
        assertEquals(expected, result.lowest)
    }

    @Test
    fun calculate_tiedScore_prefersLongest() {
        val result = ShadowingResultCalculator.calculate(
            segmentsOf("short", "much longer"),
            mapOf(0 to 80, 1 to 80),
        )

        val longest = ShadowingScoredSegment(1, "much longer", 80)
        assertEquals(longest, result.highest)
        assertEquals(longest, result.lowest)
    }

    @Test
    fun calculate_tiedScoreAndLength_prefersEarlierIndex() {
        val result = ShadowingResultCalculator.calculate(
            segmentsOf("aa", "bb"),
            mapOf(0 to 80, 1 to 80),
        )

        val earlier = ShadowingScoredSegment(0, "aa", 80)
        assertEquals(earlier, result.highest)
        assertEquals(earlier, result.lowest)
    }

    @Test
    fun calculate_lowestTie_prefersLongestThenEarlier() {
        val result = ShadowingResultCalculator.calculate(
            segmentsOf("best", "lowLong", "lowLong", "other"),
            mapOf(0 to 90, 1 to 50, 2 to 50, 3 to 80),
        )

        assertEquals(ShadowingScoredSegment(1, "lowLong", 50), result.lowest)
    }

    @Test
    fun calculate_allEqualScoreAndLength_bothPickFirst() {
        val result = ShadowingResultCalculator.calculate(
            segmentsOf("aaa", "bbb", "ccc"),
            mapOf(0 to 70, 1 to 70, 2 to 70),
        )

        val first = ShadowingScoredSegment(0, "aaa", 70)
        assertEquals(first, result.highest)
        assertEquals(first, result.lowest)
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

    private fun segments(count: Int): List<ShadowingSegment> =
        segmentsOf(*Array(count) { "segment $it" })

    private fun segmentsOf(vararg texts: String): List<ShadowingSegment> =
        texts.mapIndexed { index, text ->
            ShadowingSegment(
                id = "s$index",
                text = text,
                audio = MediaSource.Asset("audio/demo.mp3"),
                startMs = index * 1_000L,
                endMs = (index + 1) * 1_000L,
            )
        }
}
