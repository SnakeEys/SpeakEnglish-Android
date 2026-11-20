package com.english.app.domain.pronunciation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 与 `resources/scripts/test_align.py` 同构的确定性用例：
 * 50 帧、4 类，三个音素各占 10 帧高置信区间。
 */
class CtcAlignerTest {

    private val vocab = mapOf("<pad>" to 0, "a" to 1, "b" to 2, "c" to 3)
    private val aligner = CtcAligner(vocab)

    private fun referenceLogPost(): Array<FloatArray> {
        val frames = 50
        val classes = 4
        val base = Array(frames) { FloatArray(classes) { -3.0f } }
        for (t in 10..19) base[t][1] = -0.2f
        for (t in 20..29) base[t][2] = -0.2f
        for (t in 30..39) base[t][3] = -0.2f
        return base
    }

    @Test
    fun align_placesEachPhoneOnItsHighConfidenceRegion() {
        val result = aligner.align(referenceLogPost(), listOf("a", "b", "c"))

        assertEquals(3, result.framesPerPhone.size)
        val expectedStarts = listOf(10, 20, 30)
        for ((k, frames) in result.framesPerPhone.withIndex()) {
            assertTrue("音素 $k 未分到帧", frames.size >= 2)
            assertEquals("音素 $k 帧非升序", frames.sorted(), frames)
            assertTrue(
                "音素 $k 起点偏离: ${frames.first()}",
                kotlin.math.abs(frames.first() - expectedStarts[k]) <= 2,
            )
            val end = frames.last()
            assertTrue("音素 $k 终点越界: $end", end in expectedStarts[k] - 2..expectedStarts[k] + 9)
        }
        for (k in 1 until result.framesPerPhone.size) {
            val prev = result.framesPerPhone[k - 1]
            val cur = result.framesPerPhone[k]
            assertTrue("音素区间重叠", prev.last() < cur.first())
        }
        assertTrue("对齐分数偏离参考实现", kotlin.math.abs(result.score - (-38.38104113535003)) < 1e-6)
    }

    @Test
    fun align_rejectsPhonemeOutsideVocab() {
        val error = assertThrows(MissingPhonemeException::class.java) {
            aligner.align(referenceLogPost(), listOf("a", "z"))
        }

        assertEquals("z", error.phone)
    }

    @Test
    fun align_throwsWhenFramesCannotCoverStates() {
        val oneFrame = arrayOf(floatArrayOf(-0.1f, -1f, -1f, -1f))

        assertThrows(AlignmentException::class.java) {
            aligner.align(oneFrame, listOf("a"))
        }
    }
}
