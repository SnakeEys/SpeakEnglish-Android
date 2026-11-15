package com.english.app.data.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlayerStateMachine {
    private val mutableState = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    fun prepare() {
        mutableState.value = PlaybackState(status = PlaybackStatus.PREPARING)
    }

    fun prepared(durationMs: Long) {
        val current = mutableState.value
        if (current.status != PlaybackStatus.PREPARING) return
        mutableState.value = current.copy(
            status = PlaybackStatus.PREPARED,
            durationMs = durationMs,
            positionMs = 0L,
            error = null,
        )
    }

    fun play(): Boolean {
        val current = mutableState.value
        return when (current.status) {
            PlaybackStatus.PREPARED, PlaybackStatus.PAUSED -> {
                mutableState.value = current.copy(status = PlaybackStatus.PLAYING, error = null)
                true
            }
            PlaybackStatus.COMPLETED -> {
                mutableState.value = current.copy(status = PlaybackStatus.PLAYING, positionMs = 0L)
                true
            }
            else -> false
        }
    }

    fun pause(positionMs: Long) {
        val current = mutableState.value
        if (current.status != PlaybackStatus.PLAYING) return
        mutableState.value = current.copy(status = PlaybackStatus.PAUSED, positionMs = positionMs)
    }

    fun updatePosition(positionMs: Long) {
        val current = mutableState.value
        when (current.status) {
            PlaybackStatus.PREPARED,
            PlaybackStatus.PLAYING,
            PlaybackStatus.PAUSED -> mutableState.value = current.copy(positionMs = positionMs)
            else -> Unit
        }
    }

    fun completed() {
        val current = mutableState.value
        if (current.status != PlaybackStatus.PLAYING && current.status != PlaybackStatus.PAUSED) return
        mutableState.value = current.copy(
            status = PlaybackStatus.COMPLETED,
            positionMs = current.durationMs,
        )
    }

    fun fail(error: PlayerError) {
        mutableState.value = mutableState.value.copy(
            status = PlaybackStatus.ERROR,
            error = error,
        )
    }

    fun released() {
        mutableState.value = PlaybackState()
    }
}
