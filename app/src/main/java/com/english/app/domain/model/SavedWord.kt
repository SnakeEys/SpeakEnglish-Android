package com.english.app.domain.model

/**
 * 单词本收藏项。`word` 为主键（按原词大小写不敏感去重，写入前统一小写）；
 * 音标是收藏时的快照，释义为空表示词典未就绪或未命中（`2.11.0` 回填）。
 */
data class SavedWord(
    val word: String,
    val ipaGb: String,
    val ipaUs: String,
    val meaning: String,
    val sourceArticleId: String?,
    val createdAtMs: Long,
)