package com.english.app.domain.progress

import com.english.app.domain.model.CompletionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentCompletionRulesTest {

    @Test
    fun requiresScore_enabledAndAvailable_true() {
        assertTrue(SegmentCompletionRules.requiresScore(true, true))
    }

    @Test
    fun requiresScore_disabled_false() {
        assertFalse(SegmentCompletionRules.requiresScore(false, true))
    }

    @Test
    fun requiresScore_unavailable_false() {
        assertFalse(SegmentCompletionRules.requiresScore(true, false))
    }

    @Test
    fun recordingCompletionMode_enabledAndAvailable_returnsNull() {
        assertNull(SegmentCompletionRules.recordingCompletionMode(true, true))
    }

    @Test
    fun recordingCompletionMode_disabled_returnsRecord() {
        assertEquals(
            CompletionMode.RECORD,
            SegmentCompletionRules.recordingCompletionMode(false, true),
        )
    }

    @Test
    fun recordingCompletionMode_unavailable_returnsRecord() {
        assertEquals(
            CompletionMode.RECORD,
            SegmentCompletionRules.recordingCompletionMode(true, false),
        )
    }

    @Test
    fun missingIndices_returnsAscendingGaps() {
        assertEquals(listOf(1, 3), SegmentCompletionRules.missingIndices(4, setOf(0, 2)))
    }

    @Test
    fun missingIndices_allCompleted_empty() {
        assertTrue(SegmentCompletionRules.missingIndices(3, setOf(0, 1, 2)).isEmpty())
    }

    @Test
    fun missingIndices_ignoresOutOfRangeCompleted() {
        assertEquals(listOf(0, 2), SegmentCompletionRules.missingIndices(3, setOf(1, 5)))
    }
}
