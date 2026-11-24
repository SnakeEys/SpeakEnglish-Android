package com.english.app.domain.shadowing

import com.english.app.domain.model.ShadowingSegment
import kotlin.math.roundToInt

/** 把当次会话的选段评分收敛成完成页结果；不读取历史分数。 */
object ShadowingResultCalculator {

    fun calculate(
        segments: List<ShadowingSegment>,
        scores: Map<Int, Int>,
    ): ShadowingResult {
        val valid = scores.entries
            .filter { it.key in segments.indices && it.value in 0..100 }
            .sortedBy { it.key }
        if (valid.isEmpty()) {
            return ShadowingResult(
                overallScore = null,
                totalSegments = segments.size,
                scoredSegments = 0,
                highest = null,
                lowest = null,
            )
        }
        val overall = valid.map { it.value }
            .average()
            .roundToInt()
            .coerceIn(0, 100)
        val scored = valid.map { (index, score) ->
            ShadowingScoredSegment(
                index = index,
                text = segments[index].text,
                score = score,
            )
        }
        val highest = scored.reduce { best, candidate ->
            when {
                candidate.score > best.score -> candidate
                candidate.score == best.score &&
                    candidate.text.length > best.text.length -> candidate
                else -> best
            }
        }
        val lowest = scored.reduce { worst, candidate ->
            when {
                candidate.score < worst.score -> candidate
                candidate.score == worst.score &&
                    candidate.text.length > worst.text.length -> candidate
                else -> worst
            }
        }
        return ShadowingResult(
            overallScore = overall,
            totalSegments = segments.size,
            scoredSegments = valid.size,
            highest = highest,
            lowest = lowest,
        )
    }
}
