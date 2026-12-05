package com.english.app.data.progress

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import com.english.app.domain.model.SegmentCompletion

/**
 * 跟读会话的唯一写入口：文章进度、逐选段完成状态与练习事件在同一处编排。
 * 资产课程没有 articleId，只维护内存完成集合，不落库。
 */
class ShadowingSessionRecorder(
    private val articleId: String?,
    private val progressRepository: ArticleProgressRepository,
    private val completionRepository: SegmentCompletionRepository,
    private val eventRepository: PracticeEventRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val completed = mutableMapOf<Int, CompletionMode>()
    private var total = 0

    val totalSegments: Int
        get() = total

    val completedIndices: Set<Int>
        get() = completed.keys.toSet()

    /** 当前会话的完成口径快照（选段列表三态用）。 */
    fun completedModes(): Map<Int, CompletionMode> = completed.toMap()

    fun load(totalSegments: Int): Set<Int> {
        total = totalSegments
        completed.clear()
        val id = articleId ?: return emptySet()
        completionRepository.loadForArticle(id).forEach { completed[it.segmentIndex] = it.mode }
        return completedIndices
    }

    fun resetAndLoad(totalSegments: Int): Set<Int> {
        total = totalSegments
        completed.clear()
        val id = articleId ?: return emptySet()
        progressRepository.reset(id, clock(), totalSegments)
        completionRepository.clearForArticle(id)
        return emptySet()
    }

    fun savePosition(index: Int, positionMs: Long) {
        val id = articleId ?: return
        progressRepository.save(
            ArticleProgress(
                articleId = id,
                lastSegmentIndex = index,
                lastPositionMs = positionMs,
                completed = false,
                lastPracticedAtMs = clock(),
                completedAtMs = null,
                totalSegments = total,
            ),
        )
    }

    fun isCompleted(index: Int): Boolean = index in completed

    fun recordingSucceeded(index: Int) {
        val id = articleId ?: return
        eventRepository.append(
            PracticeEvent(
                articleId = id,
                type = PracticeEventType.SEGMENT_RECORDED,
                segmentIndex = index,
                occurredAtMs = clock(),
            ),
        )
    }

    fun markCompleted(index: Int, mode: CompletionMode) {
        val existing = completed[index]
        if (existing != null && existing.priority() >= mode.priority()) return
        completed[index] = mode
        val id = articleId ?: return
        completionRepository.markCompleted(
            SegmentCompletion(
                articleId = id,
                segmentIndex = index,
                mode = mode,
                completedAtMs = clock(),
            ),
        )
    }

    fun completeArticle(lastIndex: Int) {
        val id = articleId ?: return
        val now = clock()
        progressRepository.save(
            ArticleProgress(
                articleId = id,
                lastSegmentIndex = lastIndex,
                lastPositionMs = 0L,
                completed = true,
                lastPracticedAtMs = now,
                completedAtMs = now,
                totalSegments = total,
            ),
        )
        eventRepository.append(
            PracticeEvent(
                articleId = id,
                type = PracticeEventType.ARTICLE_COMPLETED,
                segmentIndex = lastIndex,
                occurredAtMs = now,
            ),
        )
    }
}
