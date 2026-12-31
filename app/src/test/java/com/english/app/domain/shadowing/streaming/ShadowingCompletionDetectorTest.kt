package com.english.app.domain.shadowing.streaming

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowingCompletionDetectorTest {

    @Test
    fun silenceOnlyNeverCompletes() {
        val detector = ShadowingCompletionDetector(endSilenceFrames = 5)
        repeat(1000) {
            assertFalse(detector.onFrame(false))
        }
    }

    @Test
    fun completesAfterEnoughSilenceFollowingWordsOnce() {
        val detector = ShadowingCompletionDetector(endSilenceFrames = 5)
        assertFalse(detector.onFrame(true))
        assertFalse(detector.onFrame(true))
        repeat(4) { assertFalse(detector.onFrame(false)) }
        assertTrue(detector.onFrame(false))
        // 触发后不再重复触发
        repeat(10) { assertFalse(detector.onFrame(false)) }
    }

    @Test
    fun resumedWordsResetSilenceCount() {
        val detector = ShadowingCompletionDetector(endSilenceFrames = 5)
        detector.onFrame(true)
        repeat(4) { assertFalse(detector.onFrame(false)) }
        detector.onFrame(true)
        repeat(4) { assertFalse(detector.onFrame(false)) }
        assertTrue(detector.onFrame(false))
    }

    @Test
    fun waitsForDemoEndBeforeCompleting() {
        val detector = ShadowingCompletionDetector(endSilenceFrames = 3)
        detector.onFrame(true)
        repeat(10) { assertFalse(detector.onFrame(false, canComplete = false)) }
        assertTrue(detector.onFrame(false, canComplete = true))
    }

    @Test
    fun resetAllowsDetectionAgain() {
        val detector = ShadowingCompletionDetector(endSilenceFrames = 3)
        detector.onFrame(true)
        repeat(3) { detector.onFrame(false) }
        detector.reset()
        repeat(10) { assertFalse(detector.onFrame(false)) }
        detector.onFrame(true)
        assertFalse(detector.onFrame(false))
        assertFalse(detector.onFrame(false))
        assertTrue(detector.onFrame(false))
    }
}
