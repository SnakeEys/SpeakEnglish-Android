package com.english.app.domain.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowingNavigationTest {

    @Test
    fun canGoPrevious_falseOnFirstSegment() {
        assertFalse(ShadowingNavigation.canGoPrevious(0))
        assertTrue(ShadowingNavigation.canGoPrevious(1))
    }

    @Test
    fun previousIndex_clampsAtZero() {
        assertEquals(0, ShadowingNavigation.previousIndex(0))
        assertEquals(1, ShadowingNavigation.previousIndex(2))
    }

    @Test
    fun isLast_matchesTotalBoundary() {
        assertTrue(ShadowingNavigation.isLast(0, 1))
        assertFalse(ShadowingNavigation.isLast(1, 3))
        assertTrue(ShadowingNavigation.isLast(2, 3))
    }
}
