package com.english.app.domain.model

import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView

/** 某篇文章某一句的评测存档：跟读页重进时直接复用，不重复跑模型。 */
data class SegmentScore(
    val articleId: String,
    val segmentIndex: Int,
    val sentenceScore: Int,
    val band: ScoreBand,
    val words: List<WordScoreView>,
    val scoredAtMs: Long,
)
