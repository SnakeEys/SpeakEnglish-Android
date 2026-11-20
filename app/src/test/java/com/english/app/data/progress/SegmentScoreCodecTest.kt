package com.english.app.data.progress

import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import org.junit.Assert.assertEquals
import org.junit.Test

class SegmentScoreCodecTest {

    @Test
    fun encodeDecode_roundTripsWordsAndScores() {
        val words = listOf(
            WordScoreView("hello", 91, ScoreBand.EXCELLENT),
            WordScoreView("there", 64, ScoreBand.WEAK),
        )

        val decoded = SegmentScoreCodec.decodeWords(SegmentScoreCodec.encodeWords(words))

        assertEquals(listOf("hello", "there"), decoded.map { it.word })
        assertEquals(listOf(91, 64), decoded.map { it.score })
        assertEquals(listOf(ScoreBand.EXCELLENT, ScoreBand.WEAK), decoded.map { it.band })
    }

    @Test
    fun decode_derivesBandFromScoreInsteadOfStoredValue() {
        // 老数据里 band 字段可能与当前阈值不一致：读回只看分数。
        val decoded = SegmentScoreCodec.decodeWords("""[{"w":"go","s":85}]""")

        assertEquals(ScoreBand.GOOD, decoded.single().band)
    }

    @Test
    fun encode_emptyListIsEmptyJsonArray() {
        val json = SegmentScoreCodec.encodeWords(emptyList())

        assertEquals("[]", json)
        assertEquals(emptyList<WordScoreView>(), SegmentScoreCodec.decodeWords(json))
    }
}
