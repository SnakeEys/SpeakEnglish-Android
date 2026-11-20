package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneScorerTest {

    @Test
    fun to100_mapsRangeEndpointsAndClamps() {
        assertEquals(0.0, PhoneScorer.to100(-4.0), 1e-12)
        assertEquals(100.0, PhoneScorer.to100(0.0), 1e-12)
        assertEquals(50.0, PhoneScorer.to100(-2.0), 1e-12)
        assertEquals(0.0, PhoneScorer.to100(-9.0), 1e-12)
        assertEquals(100.0, PhoneScorer.to100(0.5), 1e-12)
    }

    @Test
    fun label_usesReferenceThresholdsInclusively() {
        assertEquals("correct", PhoneScorer.label(-2.2))
        assertEquals("ok-ish", PhoneScorer.label(-2.2001))
        assertEquals("ok-ish", PhoneScorer.label(-4.5))
        assertEquals("wrong", PhoneScorer.label(-4.5001))
    }

    @Test
    fun score_roundsHalfToEven() {
        // -3.5 -> 12.5 -> 12（银行家舍入；四舍五入会得到 13）
        assertEquals(12, PhoneScorer.score(-3.5))
        // -3.9 的浮点运算结果是 2.5000000000000022 -> 3，与 Python 一致
        assertEquals(3, PhoneScorer.score(-3.9))
        assertEquals(0, PhoneScorer.score(-4.0))
        assertEquals(100, PhoneScorer.score(0.0))
    }

    @Test
    fun halfEven_roundsOnExactBinaryValue() {
        // 1.0005 的二进制略小于中点 -> 1.0；2.0005 略大于中点 -> 2.001
        assertEquals(1.0, HalfEven.round3(1.0005), 0.0)
        assertEquals(2.001, HalfEven.round3(2.0005), 0.0)
        assertEquals(0, HalfEven.roundInt(0.5))
        assertEquals(2, HalfEven.roundInt(1.5))
        assertEquals(2, HalfEven.roundInt(2.5))
        assertEquals(2.46, HalfEven.round2(2.4550000000000001), 0.0)
    }
}
