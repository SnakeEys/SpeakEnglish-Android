package com.english.app.data.backup

import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupEventDedupeTest {

    private fun event(
        articleId: String = "a",
        type: PracticeEventType = PracticeEventType.SEGMENT_RECORDED,
        segmentIndex: Int? = 1,
        occurredAtMs: Long = 1_000,
    ) = PracticeEvent(articleId, type, segmentIndex, occurredAtMs)

    @Test
    fun `same fields produce the same key`() {
        assertEquals(
            BackupMergePolicy.eventKey(event()),
            BackupMergePolicy.eventKey(event()),
        )
    }

    @Test
    fun `any field change produces a different key`() {
        val base = BackupMergePolicy.eventKey(event())

        assertNotEquals(base, BackupMergePolicy.eventKey(event(articleId = "b")))
        assertNotEquals(
            base,
            BackupMergePolicy.eventKey(event(type = PracticeEventType.ARTICLE_COMPLETED)),
        )
        assertNotEquals(base, BackupMergePolicy.eventKey(event(segmentIndex = null)))
        assertNotEquals(base, BackupMergePolicy.eventKey(event(occurredAtMs = 1_001)))
    }

    @Test
    fun `null segment index does not collide with zero`() {
        assertNotEquals(
            BackupMergePolicy.eventKey(event(segmentIndex = null)),
            BackupMergePolicy.eventKey(event(segmentIndex = 0)),
        )
    }

    @Test
    fun `importing the same batch twice keeps one event per key`() {
        val batch = listOf(
            event(occurredAtMs = 1_000),
            event(occurredAtMs = 2_000),
            event(occurredAtMs = 2_000),
        )
        val keys = HashSet<String>()

        val firstPass = batch.count { keys.add(BackupMergePolicy.eventKey(it)) }
        val secondPass = batch.count { keys.add(BackupMergePolicy.eventKey(it)) }

        assertEquals(2, firstPass)
        assertEquals(0, secondPass)
        assertEquals(2, keys.size)
        assertTrue(keys.contains(BackupMergePolicy.eventKey(event(occurredAtMs = 1_000))))
    }
}