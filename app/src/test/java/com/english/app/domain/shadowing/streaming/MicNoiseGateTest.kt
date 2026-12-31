package com.english.app.domain.shadowing.streaming

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MicNoiseGateTest {

    @Test
    fun quietNoiseNeverOpens() {
        val gate = MicNoiseGate()
        assertFalse(gate.onFrame(-56.0))
        repeat(100) {
            assertFalse(gate.onFrame(-55.5 + (it % 5) * 0.2))
        }
    }

    @Test
    fun shortBurstDoesNotOpen() {
        val gate = MicNoiseGate()
        assertFalse(gate.onFrame(-56.0))
        assertFalse(gate.onFrame(-20.0))
        assertFalse(gate.onFrame(-20.0))
        assertFalse(gate.onFrame(-56.0))
    }

    @Test
    fun speechOpensOnThirdFrameAndHolds() {
        val gate = MicNoiseGate()
        assertFalse(gate.onFrame(-56.0))
        assertFalse(gate.onFrame(-20.0))
        assertFalse(gate.onFrame(-20.0))
        assertTrue(gate.onFrame(-20.0))
        repeat(39) { assertTrue(gate.onFrame(-56.0)) }
        assertFalse(gate.onFrame(-56.0))
    }

    @Test
    fun floorAdaptsToRaisedAmbient() {
        val gate = MicNoiseGate()
        assertFalse(gate.onFrame(-56.0))
        repeat(300) { assertFalse(gate.onFrame(-48.0)) }
        repeat(5) { assertFalse(gate.onFrame(-35.0)) }
        assertFalse(gate.onFrame(-30.0))
        assertFalse(gate.onFrame(-30.0))
        assertTrue(gate.onFrame(-30.0))
    }
}
