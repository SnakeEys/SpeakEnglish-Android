package com.english.app.domain.progress

import com.english.app.domain.model.ArticleProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowingProgressRulesTest {

    @Test
    fun resume_null_startsAtZero() {
        assertEquals(ShadowingResume(0, 0L, false), ShadowingProgressRules.resume(null, 5))
    }

    @Test
    fun resume_completed_signalsResetToZero() {
        val progress = ArticleProgress("a", 4, 900L, true, 100L, 100L)

        val resume = ShadowingProgressRules.resume(progress, 10)

        assertEquals(0, resume.index)
        assertEquals(0L, resume.positionMs)
        assertTrue(resume.reset)
    }

    @Test
    fun resume_inProgress_returnsStoredIndexAndPosition() {
        val progress = ArticleProgress("a", 3, 1234L, false, 100L, null)

        val resume = ShadowingProgressRules.resume(progress, 10)

        assertEquals(3, resume.index)
        assertEquals(1234L, resume.positionMs)
        assertFalse(resume.reset)
    }

    @Test
    fun resume_indexBeyondLast_clampsToLast() {
        val progress = ArticleProgress("a", 99, 0L, false, 100L, null)

        assertEquals(4, ShadowingProgressRules.resume(progress, 4).index)
    }

    @Test
    fun resume_negativeIndex_clampsToZero() {
        val progress = ArticleProgress("a", -3, 0L, false, 100L, null)

        assertEquals(0, ShadowingProgressRules.resume(progress, 4).index)
    }
}
