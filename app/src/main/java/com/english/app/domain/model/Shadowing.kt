package com.english.app.domain.model

/** 课程的跟读内容：示范音频 + 分段来源（LRC 或自带起止毫秒）。 */
data class ShadowingContent(
    val audio: MediaSource?,
    val lrcAssetPath: String?,
    val sentences: List<ShadowingSentence>,
)

/** 课程 JSON 中声明的跟读句；[audio] 在解析期已回退到课程级音频。 */
data class ShadowingSentence(
    val id: String,
    val text: String,
    val audio: MediaSource,
    val startMs: Long?,
    val endMs: Long?,
)

/** 跟读页可直接播放的一段示范。 */
data class ShadowingSegment(
    val id: String,
    val text: String,
    val audio: MediaSource,
    val startMs: Long,
    val endMs: Long?,
)
