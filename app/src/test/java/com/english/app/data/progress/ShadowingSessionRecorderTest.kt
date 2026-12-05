package com.english.app.data.progress

import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import com.english.app.domain.model.SegmentCompletion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowingSessionRecorderTest {

    private val progressStore = FakeArticleProgressStore()
    private val completionRepository = FakeSegmentCompletionRepository()
    private val eventRepository = FakePracticeEventRepository()
    private var now = 1_000L

    private fun recorder(articleId: String? = "a1") = ShadowingSessionRecorder(
        articleId = articleId,
        progressRepository = DefaultArticleProgressRepository(progressStore),
        completionRepository = completionRepository,
        eventRepository = eventRepository,
        clock = { now },
    )

    @Test
    fun load_readsCompletionsWithoutEvent() {
        completionRepository.markCompleted(
            SegmentCompletion("a1", 1, CompletionMode.SCORE, 10L),
        )

        val completed = recorder().load(3)

        assertEquals(setOf(1), completed)
        assertTrue(eventRepository.events.isEmpty())
    }

    @Test
    fun savePosition_doesNotAppendEvent() {
        val recorder = recorder()
        recorder.load(3)

        recorder.savePosition(2, 123L)

        val row = requireNotNull(progressStore.get("a1"))
        assertEquals(2, row.lastSegmentIndex)
        assertEquals(123L, row.lastPositionMs)
        assertEquals(3, row.totalSegments)
        assertFalse(row.completed)
        assertTrue(eventRepository.events.isEmpty())
        assertTrue(completionRepository.rows.isEmpty())
    }

    @Test
    fun recordingSucceeded_appendsSegmentEvent() {
        val recorder = recorder()
        recorder.load(3)
        now = 77L

        recorder.recordingSucceeded(2)

        assertEquals(
            listOf(PracticeEvent("a1", PracticeEventType.SEGMENT_RECORDED, 2, 77L)),
            eventRepository.events,
        )
    }

    @Test
    fun markCompleted_persistsModeAndIndex() {
        val recorder = recorder()
        recorder.load(3)
        now = 88L

        recorder.markCompleted(1, CompletionMode.SCORE)

        assertEquals(setOf(1), recorder.completedIndices)
        assertEquals(
            listOf(SegmentCompletion("a1", 1, CompletionMode.SCORE, 88L)),
            completionRepository.loadForArticle("a1"),
        )
    }

    @Test
    fun markCompleted_sameIndexTwice_keepsOneCompletion() {
        val recorder = recorder()
        recorder.load(3)

        recorder.markCompleted(1, CompletionMode.RECORD)
        recorder.markCompleted(1, CompletionMode.SCORE)

        assertEquals(1, completionRepository.rows.size)
        assertEquals(
            CompletionMode.SCORE,
            completionRepository.loadForArticle("a1").single().mode,
        )
    }

    @Test
    fun markCompleted_lowerPriorityDoesNotDowngrade() {
        val recorder = recorder()
        recorder.load(3)

        recorder.markCompleted(1, CompletionMode.SCORE)
        recorder.markCompleted(1, CompletionMode.SCORE_FAILED)
        recorder.markCompleted(1, CompletionMode.RECORD)

        assertEquals(CompletionMode.SCORE, recorder.completedModes()[1])
        assertEquals(
            CompletionMode.SCORE,
            completionRepository.loadForArticle("a1").single().mode,
        )
    }

    @Test
    fun markCompleted_failedThenScored_upgradesToScore() {
        val recorder = recorder()
        recorder.load(3)

        recorder.markCompleted(1, CompletionMode.SCORE_FAILED)
        assertEquals(CompletionMode.SCORE_FAILED, recorder.completedModes()[1])

        recorder.markCompleted(1, CompletionMode.SCORE)

        assertEquals(CompletionMode.SCORE, recorder.completedModes()[1])
        assertEquals(
            CompletionMode.SCORE,
            completionRepository.loadForArticle("a1").single().mode,
        )
    }

    @Test
    fun load_restoresCompletionModeFromDatabase() {
        completionRepository.markCompleted(
            SegmentCompletion("a1", 2, CompletionMode.SCORE_FAILED, 30L),
        )
        val recorder = recorder()

        recorder.load(3)

        assertEquals(CompletionMode.SCORE_FAILED, recorder.completedModes()[2])
        assertEquals(setOf(2), recorder.completedIndices)
    }

    @Test
    fun completeArticle_writesCompletedProgressAndOneEvent() {
        val recorder = recorder()
        recorder.load(4)
        now = 500L

        recorder.completeArticle(3)

        val row = requireNotNull(progressStore.get("a1"))
        assertTrue(row.completed)
        assertEquals(3, row.lastSegmentIndex)
        assertEquals(4, row.totalSegments)
        assertEquals(500L, row.completedAtMs)
        assertEquals(
            listOf(PracticeEvent("a1", PracticeEventType.ARTICLE_COMPLETED, 3, 500L)),
            eventRepository.events,
        )
    }

    @Test
    fun assetArticle_persistsNothing() {
        val recorder = recorder(articleId = null)
        recorder.load(2)

        recorder.savePosition(1, 50L)
        recorder.recordingSucceeded(1)
        recorder.markCompleted(1, CompletionMode.RECORD)
        recorder.completeArticle(1)

        assertTrue(progressStore.loadAll().isEmpty())
        assertTrue(completionRepository.rows.isEmpty())
        assertTrue(eventRepository.events.isEmpty())
        assertEquals(setOf(1), recorder.completedIndices)
    }

    @Test
    fun resetAndLoad_clearsCompletionsButKeepsEvents() {
        val recorder = recorder()
        recorder.load(2)
        recorder.markCompleted(0, CompletionMode.RECORD)
        recorder.recordingSucceeded(0)

        recorder.resetAndLoad(5)

        assertTrue(recorder.completedIndices.isEmpty())
        assertTrue(completionRepository.loadForArticle("a1").isEmpty())
        assertEquals(1, eventRepository.events.size)
        val row = requireNotNull(progressStore.get("a1"))
        assertFalse(row.completed)
        assertEquals(0, row.lastSegmentIndex)
        assertEquals(5, row.totalSegments)
    }

    private class FakeSegmentCompletionRepository : SegmentCompletionRepository {
        val rows = LinkedHashMap<Pair<String, Int>, SegmentCompletion>()

        override fun loadForArticle(articleId: String): List<SegmentCompletion> =
            rows.values.filter { it.articleId == articleId }.sortedBy { it.segmentIndex }

        override fun loadCounts(): Map<String, Int> =
            rows.values.groupingBy { it.articleId }.eachCount()

        override fun markCompleted(completion: SegmentCompletion) {
            rows[completion.articleId to completion.segmentIndex] = completion
        }

        override fun clearForArticle(articleId: String) {
            rows.keys.removeAll { it.first == articleId }
        }
    }

    private class FakePracticeEventRepository : PracticeEventRepository {
        val events = mutableListOf<PracticeEvent>()

        override fun append(event: PracticeEvent) {
            events += event
        }

        override fun loadForArticle(articleId: String): List<PracticeEvent> =
            events.filter { it.articleId == articleId }

        override fun loadBetween(startMs: Long, endMs: Long): List<PracticeEvent> =
            events.filter { it.occurredAtMs in startMs until endMs }
    }
}
