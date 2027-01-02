package com.english.app.domain.shadowing.streaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingCountdownPolicyTest {

    @Test
    fun startCountdownIsThreeSeconds() {
        assertEquals(3, StreamingCountdownPolicy.START_SECONDS)
    }

    @Test
    fun autoNextCountdownIsFiveSeconds() {
        assertEquals(5, StreamingCountdownPolicy.AUTO_NEXT_SECONDS)
    }

    @Test
    fun autoNextHidesStartCountdown() {
        assertFalse(StreamingCountdownPolicy.showsStartCountdown(isAutoNext = true))
    }

    @Test
    fun manualSwitchShowsStartCountdown() {
        assertTrue(StreamingCountdownPolicy.showsStartCountdown(isAutoNext = false))
    }
}
