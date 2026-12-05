package com.english.app.ui.shadowing

import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.ShadowingSegment

/** 选段三态：已完成 / 评分失败（文本不可评但仍算已处理）/ 未完成。 */
enum class SegmentStatus { COMPLETED, SCORE_FAILED, INCOMPLETE }

/** 选段弹窗的一行：顺序、文本与当前会话内的完成状态。 */
data class SegmentUi(
    val index: Int,
    val text: String,
    val status: SegmentStatus,
) {
    val completed: Boolean get() = status != SegmentStatus.INCOMPLETE
}

/** 不加排序/去重，严格按跟读顺序映射；SCORE_FAILED 独立成态、仍可点入重录。 */
object SegmentOverviews {

    fun build(
        segments: List<ShadowingSegment>,
        completedModes: Map<Int, CompletionMode>,
    ): List<SegmentUi> = segments.mapIndexed { index, segment ->
        SegmentUi(
            index = index,
            text = segment.text,
            status = when (completedModes[index]) {
                CompletionMode.SCORE, CompletionMode.RECORD -> SegmentStatus.COMPLETED
                CompletionMode.SCORE_FAILED -> SegmentStatus.SCORE_FAILED
                null -> SegmentStatus.INCOMPLETE
            },
        )
    }
}