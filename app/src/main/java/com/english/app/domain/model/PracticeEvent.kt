package com.english.app.domain.model

/** 练习事件类型；只记录「录音成功」与「全文完成」两类动作。 */
enum class PracticeEventType { SEGMENT_RECORDED, ARTICLE_COMPLETED }

data class PracticeEvent(
    val articleId: String,
    val type: PracticeEventType,
    val segmentIndex: Int?,
    val occurredAtMs: Long,
)
