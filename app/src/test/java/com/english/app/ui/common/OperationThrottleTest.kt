package com.english.app.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OperationThrottleTest {

    @Test
    fun tryAcquire_firstCallAlwaysPasses() {
        val throttle = OperationThrottle(clock = { 0L })

        assertTrue(throttle.tryAcquire("key"))
    }

    @Test
    fun tryAcquire_windowNotElapsed_returnsFalse() {
        var now = 0L
        val throttle = OperationThrottle(clock = { now })

        assertTrue(throttle.tryAcquire("key"))
        now = 799L
        assertFalse(throttle.tryAcquire("key"))
        now = 800L
        assertTrue(throttle.tryAcquire("key"))
    }

    @Test
    fun tryAcquire_differentKeys_areIndependent() {
        val throttle = OperationThrottle(clock = { 0L })

        assertTrue(throttle.tryAcquire("a"))
        assertTrue(throttle.tryAcquire("b"))
    }
}
