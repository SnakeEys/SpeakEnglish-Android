package com.english.app.domain.shadowing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReplayRuleTest {

    @Test
    fun isEnabled_nullDefaultsToTrue() {
        assertTrue(AutoReplayRule.isEnabled(null))
    }

    @Test
    fun isEnabled_falseStaysFalse() {
        assertFalse(AutoReplayRule.isEnabled(false))
        assertTrue(AutoReplayRule.isEnabled(true))
    }

    @Test
    fun shouldAutoReplay_skipsWhenDisabled() {
        assertFalse(AutoReplayRule.shouldAutoReplay(false, "a.wav", null))
    }

    @Test
    fun shouldAutoReplay_skipsAlreadyPlayedRecording() {
        assertFalse(AutoReplayRule.shouldAutoReplay(true, "a.wav", "a.wav"))
        assertTrue(AutoReplayRule.shouldAutoReplay(true, "b.wav", "a.wav"))
    }

    @Test
    fun shouldAutoReplay_nullCurrentReturnsFalse() {
        assertFalse(AutoReplayRule.shouldAutoReplay(true, null, null))
    }
}
