package com.english.app.data.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateMachineTest {

    private val machine = PlayerStateMachine()

    @Test
    fun initialState_isIdle() {
        assertEquals(PlaybackStatus.IDLE, machine.state.value.status)
        assertEquals(0L, machine.state.value.positionMs)
        assertEquals(0L, machine.state.value.durationMs)
    }

    @Test
    fun prepare_movesToPreparing() {
        machine.prepare()

        assertEquals(PlaybackStatus.PREPARING, machine.state.value.status)
    }

    @Test
    fun play_beforePrepared_returnsFalseAndStaysIdle() {
        val started = machine.play()

        assertFalse(started)
        assertEquals(PlaybackStatus.IDLE, machine.state.value.status)
    }

    @Test
    fun playPauseResume_roundTrip() {
        machine.prepare()
        machine.prepared(3000L)

        assertTrue(machine.play())
        assertEquals(PlaybackStatus.PLAYING, machine.state.value.status)

        machine.pause(1000L)
        assertEquals(PlaybackStatus.PAUSED, machine.state.value.status)
        assertEquals(1000L, machine.state.value.positionMs)

        assertTrue(machine.play())
        assertEquals(PlaybackStatus.PLAYING, machine.state.value.status)
    }

    @Test
    fun play_afterCompleted_restartsFromZero() {
        machine.prepare()
        machine.prepared(3000L)
        machine.play()
        machine.updatePosition(3000L)
        machine.completed()
        assertEquals(PlaybackStatus.COMPLETED, machine.state.value.status)

        assertTrue(machine.play())

        assertEquals(PlaybackStatus.PLAYING, machine.state.value.status)
        assertEquals(0L, machine.state.value.positionMs)
    }

    @Test
    fun released_fromPlaying_returnsToIdle() {
        machine.prepare()
        machine.prepared(3000L)
        machine.play()

        machine.released()

        assertEquals(PlaybackStatus.IDLE, machine.state.value.status)
        assertEquals(0L, machine.state.value.positionMs)
        assertEquals(0L, machine.state.value.durationMs)
    }

    @Test
    fun fail_fromAnyState_movesToError() {
        machine.prepare()
        machine.prepared(3000L)
        machine.play()

        machine.fail(PlayerError.PlaybackFailed(what = 1, extra = -1004))

        assertEquals(PlaybackStatus.ERROR, machine.state.value.status)
        assertEquals(
            PlayerError.PlaybackFailed(what = 1, extra = -1004),
            machine.state.value.error,
        )
    }
}
