package com.english.app.ui.shadowing

import com.english.app.domain.model.ShadowingSegment

/** 选段弹窗的一行：顺序、文本与当前会话内的完成状态。 */
data class SegmentUi(
    val index: Int,
    val text: String,
    val completed: Boolean,
)

/** 不加排序/去重，严格按跟读顺序映射。 */
object SegmentOverviews {

    fun build(
        segments: List<ShadowingSegment>,
        completedIndices: Set<Int>,
    ): List<SegmentUi> = segments.mapIndexed { index, segment ->
        SegmentUi(
            index = index,
            text = segment.text,
            completed = index in completedIndices,
        )
    }
}
