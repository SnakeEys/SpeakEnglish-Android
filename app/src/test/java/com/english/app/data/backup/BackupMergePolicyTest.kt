package com.english.app.data.backup

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.SegmentCompletion
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergePolicyTest {

    private fun progress(
        lastSegmentIndex: Int,
        lastPositionMs: Long,
        completed: Boolean,
        lastPracticedAtMs: Long,
        completedAtMs: Long?,
        totalSegments: Int,
    ) = ArticleProgress(
        articleId = "a",
        lastSegmentIndex = lastSegmentIndex,
        lastPositionMs = lastPositionMs,
        completed = completed,
        lastPracticedAtMs = lastPracticedAtMs,
        completedAtMs = completedAtMs,
        totalSegments = totalSegments,
    )

    @Test
    fun `remote newer position wins`() {
        val local = progress(1, 1_000, completed = false, 100, null, 5)
        val remote = progress(4, 9_000, completed = false, 200, null, 5)

        val merged = BackupMergePolicy.mergeProgress(local, remote)

        assertEquals(4, merged.lastSegmentIndex)
        assertEquals(9_000, merged.lastPositionMs)
        assertEquals(200, merged.lastPracticedAtMs)
    }

    @Test
    fun `local newer position is kept`() {
        val local = progress(7, 70_000, completed = false, 300, null, 5)
        val remote = progress(2, 2_000, completed = false, 200, null, 5)

        val merged = BackupMergePolicy.mergeProgress(local, remote)

        assertEquals(7, merged.lastSegmentIndex)
        assertEquals(70_000, merged.lastPositionMs)
        assertEquals(300, merged.lastPracticedAtMs)
    }

    @Test
    fun `completion flag is unioned and first completion time kept`() {
        val local = progress(1, 1_000, completed = false, 100, null, 5)
        val remote = progress(2, 2_000, completed = true, 200, 5_000, 8)

        val merged = BackupMergePolicy.mergeProgress(local, remote)

        assertTrue(merged.completed)
        assertEquals(5_000L, merged.completedAtMs)
        assertEquals(8, merged.totalSegments)
    }

    @Test
    fun `earlier completion time wins when both sides completed`() {
        val local = progress(1, 1_000, completed = true, 300, 9_000, 5)
        val remote = progress(2, 2_000, completed = true, 200, 4_000, 5)

        val merged = BackupMergePolicy.mergeProgress(local, remote)

        assertEquals(4_000L, merged.completedAtMs)
        assertEquals(300, merged.lastPracticedAtMs)
    }

    @Test
    fun `merge is idempotent`() {
        val local = progress(3, 3_000, completed = true, 300, 1_000, 6)
        val remote = progress(2, 2_000, completed = false, 200, null, 9)

        val once = BackupMergePolicy.mergeProgress(local, remote)
        val twice = BackupMergePolicy.mergeProgress(once, remote)

        assertEquals(once, twice)
    }

    @Test
    fun `score from remote wins only when strictly newer`() {
        val local = score(scoredAtMs = 200)
        val older = score(scoredAtMs = 100)
        val same = score(scoredAtMs = 200)

        assertFalse(BackupMergePolicy.shouldTakeRemoteScore(local, older))
        assertFalse(BackupMergePolicy.shouldTakeRemoteScore(local, same))
        assertTrue(BackupMergePolicy.shouldTakeRemoteScore(local, score(scoredAtMs = 300)))
        assertTrue(BackupMergePolicy.shouldTakeRemoteScore(null, older))
    }

    @Test
    fun `completion keeps local mode when it has higher priority`() {
        val local = SegmentCompletion("a", 1, CompletionMode.SCORE, 5_000)
        val remote = SegmentCompletion("a", 1, CompletionMode.RECORD, 3_000)

        val merged = BackupMergePolicy.mergeCompletion(local, remote)

        assertEquals(CompletionMode.SCORE, merged.mode)
        assertEquals(5_000L, merged.completedAtMs)
        assertEquals(remote, BackupMergePolicy.mergeCompletion(null, remote))
    }

    @Test
    fun `completion takes higher priority mode from remote`() {
        val local = SegmentCompletion("a", 1, CompletionMode.RECORD, 5_000)
        val remote = SegmentCompletion("a", 1, CompletionMode.SCORE, 9_000)

        val merged = BackupMergePolicy.mergeCompletion(local, remote)

        assertEquals(CompletionMode.SCORE, merged.mode)
        assertEquals(9_000L, merged.completedAtMs)
    }

    @Test
    fun `completion keeps local when remote has lower priority`() {
        val local = SegmentCompletion("a", 1, CompletionMode.RECORD, 5_000)
        val remote = SegmentCompletion("a", 1, CompletionMode.SCORE_FAILED, 1_000)

        assertEquals(local, BackupMergePolicy.mergeCompletion(local, remote))
    }

    @Test
    fun `completion same mode keeps earlier timestamp`() {
        val local = SegmentCompletion("a", 1, CompletionMode.SCORE_FAILED, 5_000)
        val remote = SegmentCompletion("a", 1, CompletionMode.SCORE_FAILED, 2_000)

        val merged = BackupMergePolicy.mergeCompletion(local, remote)

        assertEquals(CompletionMode.SCORE_FAILED, merged.mode)
        assertEquals(2_000L, merged.completedAtMs)
    }

    @Test
    fun `merge completion is idempotent`() {
        val local = SegmentCompletion("a", 1, CompletionMode.SCORE, 5_000)
        val remote = SegmentCompletion("a", 1, CompletionMode.RECORD, 3_000)

        val once = BackupMergePolicy.mergeCompletion(local, remote)

        assertEquals(once, BackupMergePolicy.mergeCompletion(once, remote))
    }

    private fun score(scoredAtMs: Long) = SegmentScore(
        articleId = "a",
        segmentIndex = 1,
        sentenceScore = 80,
        band = ScoreBand.GOOD,
        words = listOf(WordScoreView("hi", 80, ScoreBand.GOOD)),
        scoredAtMs = scoredAtMs,
    )
}