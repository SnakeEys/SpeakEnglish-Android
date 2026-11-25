package com.english.app.ui.shadowing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShadowingCompletionMessagesTest {

    @Test
    fun pool_hasSixUniqueEntries() {
        assertEquals(6, ShadowingCompletionMessages.ALL.size)
        assertEquals(6, ShadowingCompletionMessages.ALL.toSet().size)
    }

    @Test
    fun pick_onlyReturnsPoolEntries() {
        val random = Random(7)
        repeat(50) {
            assertTrue(ShadowingCompletionMessages.pick(random) in ShadowingCompletionMessages.ALL)
        }
    }

    @Test
    fun pick_reachesEveryEntry() {
        val random = Random(11)
        val seen = (0 until 500).map { ShadowingCompletionMessages.pick(random) }.toSet()
        assertEquals(ShadowingCompletionMessages.ALL.toSet(), seen)
    }
}
