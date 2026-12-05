package com.english.app.domain.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SilenceDetectorTest {

    private fun feed(detector: SilenceDetector, level: Int, frames: Int): List<SilenceDecision> =
        (1..frames).map { detector.onFrame(level) }

    @Test
    fun leadingSilence_stopsAfterThreeSecondsWithoutSpeech() {
        val detector = SilenceDetector()

        val decisions = feed(detector, level = 0, frames = 15)

        assertEquals(SilenceDecision.STOP_NO_SPEECH, decisions.last())
        assertEquals(SilenceDecision.STOP_NO_SPEECH, decisions[14])
        assertTrue(decisions.dropLast(1).all { it == SilenceDecision.CONTINUE })
    }

    @Test
    fun trailingSilence_stopsAndCompletesAfterSpeech() {
        val detector = SilenceDetector()

        feed(detector, level = 60, frames = 5) // 1s 有效语音
        val decisions = feed(detector, level = 0, frames = 15)

        assertEquals(SilenceDecision.STOP_COMPLETE, decisions.last())
        assertTrue(decisions.dropLast(1).all { it == SilenceDecision.CONTINUE })
    }

    @Test
    fun shortSpeechUnder500ms_isTreatedAsNoSpeech() {
        val detector = SilenceDetector()

        feed(detector, level = 1, frames = 2) // 噪声底采样，不算语音
        feed(detector, level = 60, frames = 2) // 400ms 有效语音，低于 500ms
        val decisions = feed(detector, level = 0, frames = 15)

        assertEquals(SilenceDecision.STOP_NO_SPEECH, decisions.first { it != SilenceDecision.CONTINUE })
    }

    @Test
    fun continuousSpeech_hitsThirtySecondCap() {
        val detector = SilenceDetector()

        val decisions = feed(detector, level = 60, frames = 150)

        assertEquals(SilenceDecision.STOP_MAX_DURATION, decisions.last())
        assertTrue(decisions.dropLast(1).all { it == SilenceDecision.CONTINUE })
    }

    @Test
    fun noisyEnvironment_adaptsThreshold() {
        val detector = SilenceDetector()

        feed(detector, level = 20, frames = 2) // 噪声底 20 → 阈值 25（上限）
        assertEquals(25, detector.threshold)
        feed(detector, level = 60, frames = 5)
        val decisions = feed(detector, level = 10, frames = 15)

        assertEquals(SilenceDecision.STOP_COMPLETE, decisions.last())
    }

    @Test
    fun quietEnvironment_usesLowThreshold() {
        val detector = SilenceDetector()

        feed(detector, level = 1, frames = 2)

        assertEquals(4, detector.threshold) // 1×2=2，抬到下限 4
    }

    @Test
    fun afterStop_furtherFramesAreIgnored() {
        val detector = SilenceDetector()

        feed(detector, level = 60, frames = 5)
        val decisions = feed(detector, level = 0, frames = 15)
        assertEquals(SilenceDecision.STOP_COMPLETE, decisions.last())

        assertEquals(SilenceDecision.CONTINUE, detector.onFrame(60))
    }
}