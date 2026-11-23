package com.english.app.domain.model

/** 选段完成口径：评分成功，或评分不可用时录音成功。 */
enum class CompletionMode { SCORE, RECORD }

data class SegmentCompletion(
    val articleId: String,
    val segmentIndex: Int,
    val mode: CompletionMode,
    val completedAtMs: Long,
)
