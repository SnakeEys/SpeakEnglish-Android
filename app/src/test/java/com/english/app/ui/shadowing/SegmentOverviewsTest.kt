package com.english.app.ui.shadowing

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

        val items = SegmentOverviews.build(segments, emptySet())

        assertEquals(50, items.size)
        assertEquals((0..49).toList(), items.map { it.index })
        assertEquals(segments.map { it.text }, items.map { it.text })
    }

    @Test
    fun build_marksCompletedIndices() {
        val items = SegmentOverviews.build((0 until 5).map { segment(it) }, setOf(0, 3))

        assertTrue(items[0].completed)
        assertFalse(items[1].completed)
        assertFalse(items[2].completed)
        assertTrue(items[3].completed)
        assertFalse(items[4].completed)
    }

    @Test
    fun build_emptySegments_returnsEmpty() {
        assertTrue(SegmentOverviews.build(emptyList(), setOf(1)).isEmpty())
    }

    private fun segment(index: Int) = ShadowingSegment(
        id = "s$index",
        text = "text-$index",
        audio = MediaSource.LocalFile("demo-$index.mp3"),
        startMs = index * 1_000L,
        endMs = (index + 1) * 1_000L,
    )
}
