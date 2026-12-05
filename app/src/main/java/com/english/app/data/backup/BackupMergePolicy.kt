package com.english.app.data.backup

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.SavedWord
import com.english.app.domain.model.SegmentCompletion
import com.english.app.domain.model.SegmentScore

/**
 * 合并导入的裁决规则（见设计文档 §4）。纯函数，无 Android 依赖，可直接单测。
 *
 * 幂等：同一份远端记录重复应用，结果不变。
 */
object BackupMergePolicy {

    /** 进度按 `last_practiced_at_ms` 择新；完成标记取或，首次完成时间取小。 */
    fun mergeProgress(local: ArticleProgress?, remote: ArticleProgress): ArticleProgress {
        if (local == null) return remote
        val newer = if (remote.lastPracticedAtMs >= local.lastPracticedAtMs) remote else local
        return ArticleProgress(
            articleId = local.articleId,
            lastSegmentIndex = newer.lastSegmentIndex,
            lastPositionMs = newer.lastPositionMs,
            completed = local.completed || remote.completed,
            lastPracticedAtMs = newer.lastPracticedAtMs,
            completedAtMs = earliest(local.completedAtMs, remote.completedAtMs),
            totalSegments = maxOf(local.totalSegments, remote.totalSegments),
        )
    }

    /** 评分只认更晚的 `scored_at_ms`；相等时保留本机。 */
    fun shouldTakeRemoteScore(local: SegmentScore?, remote: SegmentScore): Boolean =
        local == null || remote.scoredAtMs > local.scoredAtMs

    /** 完成记录按优先级 `SCORE > RECORD > SCORE_FAILED` 取值；同级取更早完成时间（保留本机 mode）。 */
    fun mergeCompletion(
        local: SegmentCompletion?,
        remote: SegmentCompletion,
    ): SegmentCompletion = if (local == null) {
        remote
    } else {
        when {
            remote.mode.priority() > local.mode.priority() -> remote
            remote.mode.priority() < local.mode.priority() -> local
            else -> local.copy(completedAtMs = minOf(local.completedAtMs, remote.completedAtMs))
        }
    }

    /** 单词本按 word 去重：取收藏时间较早者（同时间保留本机），避免覆盖用户本地快照。 */
    fun mergeSavedWord(local: SavedWord?, remote: SavedWord): SavedWord =
        if (local == null || remote.createdAtMs < local.createdAtMs) remote else local

    /** 事件无自然键，用「文章 + 类型 + 选段 + 发生时间」去重。 */
    fun eventKey(event: PracticeEvent): String = buildString {
        append(event.articleId)
        append(SEPARATOR)
        append(event.type.name)
        append(SEPARATOR)
        append(event.segmentIndex?.toString().orEmpty())
        append(SEPARATOR)
        append(event.occurredAtMs)
    }

    fun earliest(first: Long?, second: Long?): Long? = when {
        first == null -> second
        second == null -> first
        else -> minOf(first, second)
    }

    private const val SEPARATOR = '\u001F'
}