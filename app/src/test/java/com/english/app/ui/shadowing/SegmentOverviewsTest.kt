package com.english.app.ui.shadowing

import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentOverviewsTest {

    @Test
    fun build_preservesOrderAndCount() {
        val segments = (0 until 50).map { segment(it) }

        val items = SegmentOverviews.build(segments, emptyMap())

        assertEquals(50, items.size)
        assertEquals((0..49).toList(), items.map { it.index })
        assertEquals(segments.map { it.text }, items.map { it.text })
    }

    @Test
    fun build_marksCompletedIndices() {
        val items = SegmentOverviews.build(
            (0 until 5).map { segment(it) },
            mapOf(0 to CompletionMode.SCORE, 3 to CompletionMode.RECORD),
        )

        assertTrue(items[0].completed)
        assertFalse(items[1].completed)
        assertFalse(items[2].completed)
        assertTrue(items[3].completed)
        assertFalse(items[4].completed)
        assertEquals(SegmentStatus.COMPLETED, items[0].status)
    }

    @Test
    fun build_marksScoreFailedSeparatelyFromIncomplete() {
        val items = SegmentOverviews.build(
            (0 until 3).map { segment(it) },
            mapOf(1 to CompletionMode.SCORE_FAILED),
        )

        assertEquals(SegmentStatus.INCOMPLETE, items[0].status)
        assertEquals(SegmentStatus.SCORE_FAILED, items[1].status)
        assertTrue("SCORE_FAILED 算已处理", items[1].completed)
        assertEquals(SegmentStatus.INCOMPLETE, items[2].status)
    }

    @Test
    fun build_emptySegments_returnsEmpty() {
        assertTrue(SegmentOverviews.build(emptyList(), mapOf(1 to CompletionMode.SCORE)).isEmpty())
    }

    private fun segment(index: Int) = ShadowingSegment(
        id = "s$index",
        text = "sentence-$index",
        audio = MediaSource.LocalFile("/tmp/$index.wav"),
        startMs = 0L,
        endMs = 1000L,
    )
}