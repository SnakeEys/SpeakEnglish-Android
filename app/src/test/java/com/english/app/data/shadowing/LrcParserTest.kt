package com.english.app.data.shadowing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parse_standardLines_returnsLinesSortedByTime() {
        val lines = LrcParser.parse(
            """
            [00:02.00]Second
            [00:00.00]First
            [00:01.00]Middle
            """.trimIndent(),
        )

        assertEquals(listOf(0L, 1000L, 2000L), lines.map { it.startMs })
        assertEquals(listOf("First", "Middle", "Second"), lines.map { it.text })
    }

    @Test
    fun parse_fractionDigits_scaleToMillis() {
        val lines = LrcParser.parse(
            """
            [00:01.5]Tenths
            [00:02.50]Hundredths
            [00:03.500]Millis
            """.trimIndent(),
        )

        assertEquals(listOf(1500L, 2500L, 3500L), lines.map { it.startMs })
    }

    @Test
    fun parse_colonFractionSeparator_isAccepted() {
        val lines = LrcParser.parse("[00:01:500]Hi")

        assertEquals(listOf(LrcLine(1500L, "Hi")), lines)
    }

    @Test
    fun parse_metadataAndBlankText_areSkipped() {
        val lines = LrcParser.parse(
            """
            [ar:SpeakEnglish]
            [ti:Greetings]
            [00:01.00]
            [00:02.00]   Keep me
            """.trimIndent(),
        )

        assertEquals(listOf(LrcLine(2000L, "Keep me")), lines)
    }

    @Test
    fun parse_invalidLines_areIgnored() {
        val lines = LrcParser.parse(
            """
            not a timestamped line
            [00:99.00]Bad seconds
            [abc]Bad tag
            [00:01.00]Good
            """.trimIndent(),
        )

        assertEquals(listOf(LrcLine(1000L, "Good")), lines)
    }

    @Test
    fun parse_emptyInput_returnsEmptyList() {
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
