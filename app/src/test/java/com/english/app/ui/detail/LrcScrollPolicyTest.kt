package com.english.app.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LrcScrollPolicyTest {

    private val viewport = 1800
    private val content = 6000
    private val lineHeight = 90
    private val band = (viewport * LrcScrollPolicy.CENTER_BAND_FRACTION).toInt()

    /** 让该行中心正好落在视口中心所需的 scrollY。 */
    private fun centeredScroll(lineTop: Int) = lineTop - (viewport / 2 - lineHeight / 2)

    private fun target(lineTop: Int, scrollY: Int) =
        LrcScrollPolicy.targetScroll(lineTop, lineHeight, scrollY, viewport, content)

    @Test
    fun insideCenterBand_doesNotScroll() {
        val lineTop = 3000
        val centered = centeredScroll(lineTop)
        assertNull(target(lineTop, centered))
        // 行中心在视口中心下方 / 上方 band-1 处仍在带内。
        assertNull(target(lineTop, centered - (band - 1)))
        assertNull(target(lineTop, centered + (band - 1)))
    }

    @Test
    fun outsideCenterBand_requestsScroll() {
        val lineTop = 3000
        val centered = centeredScroll(lineTop)
        assertNotNull(target(lineTop, centered - (band + 1)))
        assertNotNull(target(lineTop, centered + (band + 1)))
    }

    @Test
    fun scrollsLineBackToCenter() {
        val lineTop = 3000
        val result = target(lineTop, 0)!!
        val lineCenterAfter = lineTop + lineHeight / 2f - result
        assertEquals(viewport / 2f, lineCenterAfter, 1f)
    }

    @Test
    fun aboveTop_clampsToZero() {
        val lineTop = 200
        val result = target(lineTop, 1200)
        assertEquals(0, result)
    }

    @Test
    fun nearContentBottom_clampsToMaxScroll() {
        val result = target(content - lineHeight, 0)!!
        assertEquals(content - viewport, result)
    }

    @Test
    fun unmeasuredViewportOrLine_doesNotScroll() {
        assertNull(LrcScrollPolicy.targetScroll(1000, lineHeight, 0, 0, content))
        assertNull(LrcScrollPolicy.targetScroll(1000, 0, 0, viewport, content))
    }

    @Test
    fun contentShorterThanViewport_neverScrollsBeyondZero() {
        val result = LrcScrollPolicy.targetScroll(100, lineHeight, 0, viewport, 600)
        assertEquals(0, result)
    }
}
