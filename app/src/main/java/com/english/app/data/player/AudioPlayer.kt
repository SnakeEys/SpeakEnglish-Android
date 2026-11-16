package com.english.app.data.player

import com.english.app.domain.model.MediaSource
import kotlinx.coroutines.flow.StateFlow

enum class PlaybackStatus { IDLE, PREPARING, PREPARED, PLAYING, PAUSED, COMPLETED, ERROR }

sealed interface PlayerError {
    data class AssetMissing(val assetPath: String) : PlayerError
    data class FileMissing(val path: String) : PlayerError
    data class UnsupportedSource(val source: MediaSource) : PlayerError
    data class RemoteFailed(val url: String) : PlayerError
    data class PlaybackFailed(val what: Int, val extra: Int) : PlayerError
}

data class PlaybackState(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: PlayerError? = null,
)

interface AudioPlayer {
    val state: StateFlow<PlaybackState>
    fun prepare(source: MediaSource)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun currentPositionMs(): Long
    fun release()
}
