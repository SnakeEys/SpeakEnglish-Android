package com.english.app.domain.progress

import com.english.app.domain.model.CompletionMode
import com.english.app.domain.pronunciation.InvalidReason

/**
 * 选段完成口径：评分开启且可用时必须以评分成功为准；
 * 关闭或不可用时退回录音成功。
 */
object SegmentCompletionRules {

    fun requiresScore(scoringEnabled: Boolean, scoringAvailable: Boolean): Boolean =
        scoringEnabled && scoringAvailable

    /** null 表示「必须等评分成功」，非空表示录音成功即可完成。 */
    fun recordingCompletionMode(
        scoringEnabled: Boolean,
        scoringAvailable: Boolean,
    ): CompletionMode? =
        if (requiresScore(scoringEnabled, scoringAvailable)) null else CompletionMode.RECORD

    fun missingIndices(totalSegments: Int, completedIndices: Set<Int>): List<Int> =
        (0 until totalSegments).filterNot(completedIndices::contains)

    /**
     * 评分失败时的完成口径：`TOO_SHORT` 保持未完成（鼓励重录），其余不可评原因记为
     * `SCORE_FAILED`（可重录但不阻断完成提示）。
     */
    fun invalidCompletionMode(reason: InvalidReason): CompletionMode? =
        if (reason == InvalidReason.TOO_SHORT) null else CompletionMode.SCORE_FAILED
}
