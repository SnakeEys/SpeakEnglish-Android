package com.english.app.domain.shadowing.streaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingSessionPlannerTest {

    @Test
    fun middleSegmentMapsToSampleRange() {
        // 2000 ms..3500 ms → 32000..56000 样本
        val range = StreamingSessionPlanner.sampleRange(2_000L, 3_500L, 96_000)

        assertEquals(32_000, range.first)
        assertEquals(55_999, range.last)
    }

    @Test
    fun nullEndTakesAudioEnd() {
        val range = StreamingSessionPlanner.sampleRange(2_000L, null, 96_000)

        assertEquals(32_000, range.first)
        assertEquals(95_999, range.last)
    }

    @Test
    fun startBeyondAudioIsEmpty() {
        val range = StreamingSessionPlanner.sampleRange(10_000L, 12_000L, 96_000)

        assertTrue(range.isEmpty())
        assertEquals(1, StreamingSessionPlanner.captureFrames(range) - 799)
    }

    @Test
    fun tenSecondSegmentAddsTailFrames() {
        // 10 s = 160000 样本 = 1000 帧；尾部 8 s = 800 帧
        val range = StreamingSessionPlanner.sampleRange(0L, 10_000L, 160_000)

        assertEquals(1000 + 800, StreamingSessionPlanner.captureFrames(range))
    }
}
