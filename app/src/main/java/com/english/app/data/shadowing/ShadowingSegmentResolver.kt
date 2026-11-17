package com.english.app.data.shadowing

import com.english.app.domain.model.ShadowingContent
import com.english.app.domain.model.ShadowingSegment

sealed interface ShadowingLoadResult {
    data object Empty : ShadowingLoadResult
    data class Success(val segments: List<ShadowingSegment>) : ShadowingLoadResult
    data class Failure(val error: ShadowingLoadError) : ShadowingLoadResult
}

enum class ShadowingLoadError { LRC_MISSING, NO_SEGMENTS, LRC_UNAVAILABLE, ITEM_UNAVAILABLE, OFFLINE_NO_CACHE }

/** 把课程跟读声明与 LRC 行合成分段；纯函数，不触碰 Android API。 */
object ShadowingSegmentResolver {

    fun resolve(block: ShadowingContent, lrcLines: List<LrcLine>): ShadowingLoadResult {
        if (block.lrcAssetPath != null && lrcLines.isNotEmpty()) {
            val audio = block.audio ?: return ShadowingLoadResult.Failure(
                ShadowingLoadError.LRC_MISSING,
            )
            val segments = lrcLines.mapIndexed { index, line ->
                ShadowingSegment(
                    id = "lrc_$index",
                    text = line.text,
                    audio = audio,
                    startMs = line.startMs,
                    endMs = lrcLines.getOrNull(index + 1)?.startMs,
                )
            }
            return ShadowingLoadResult.Success(segments)
        }

        if (block.sentences.isEmpty()) {
            return ShadowingLoadResult.Failure(
                if (block.lrcAssetPath != null) {
                    ShadowingLoadError.LRC_MISSING
                } else {
                    ShadowingLoadError.NO_SEGMENTS
                },
            )
        }

        return ShadowingLoadResult.Success(
            block.sentences.map { sentence ->
                ShadowingSegment(
                    id = sentence.id,
                    text = sentence.text,
                    audio = sentence.audio,
                    startMs = sentence.startMs ?: 0L,
                    endMs = sentence.endMs,
                )
            },
        )
    }
}
