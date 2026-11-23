package com.english.app.domain.shadowing

data class ShadowingScoredSegment(
    val index: Int,
    val text: String,
    val score: Int,
)

data class ShadowingResult(
    val overallScore: Int?,
    val totalSegments: Int,
    val scoredSegments: Int,
    val highest: ShadowingScoredSegment?,
    val lowest: ShadowingScoredSegment?,
)
