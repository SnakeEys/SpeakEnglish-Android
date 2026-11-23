package com.english.app.domain.progress

import com.english.app.domain.model.CompletionMode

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
}
