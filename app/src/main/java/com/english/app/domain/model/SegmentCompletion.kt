package com.english.app.domain.model

/**
 * 选段完成口径，按优先级 `SCORE > RECORD > SCORE_FAILED`（值越大越优）。
 *
 * `SCORE_FAILED` 表示文本本身不可评（非 TOO_SHORT），可重录但不再阻断完成提示；
 * 该顺序是跨版本契约，后续版本不得改变。
 */
enum class CompletionMode {
    SCORE,
    RECORD,
    SCORE_FAILED,
    ;

    fun priority(): Int = when (this) {
        SCORE -> 3
        RECORD -> 2
        SCORE_FAILED -> 1
    }
}

data class SegmentCompletion(
    val articleId: String,
    val segmentIndex: Int,
    val mode: CompletionMode,
    val completedAtMs: Long,
)
