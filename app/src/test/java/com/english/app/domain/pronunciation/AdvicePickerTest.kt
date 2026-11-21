package com.english.app.domain.pronunciation

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AdvicePickerTest {

    @Test
    fun pick_staysWithinVariantRangePerBand() {
        val random = Random(42)
        for (band in ScoreBand.entries) {
            repeat(20) {
                val variant = AdvicePicker.pick(band, random)
                assertTrue("band=$band variant=$variant", variant in 1..3)
            }
        }
    }

    @Test
    fun pick_usesAtLeastTwoVariants() {
        val random = Random(7)
        for (band in ScoreBand.entries) {
            val variants = List(20) { AdvicePicker.pick(band, random) }.distinct()
            assertTrue("band=$band variants=$variants", variants.size >= 2)
        }
    }
}
