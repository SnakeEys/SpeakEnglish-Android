package com.english.app.data.shadowing

import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.ShadowingContent
import com.english.app.domain.model.ShadowingSegment
import com.english.app.domain.model.ShadowingSentence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowingSegmentResolverTest {

    @Test
    fun resolve_lrcLines_buildSegmentsEndingAtNextLine() {
        val result = ShadowingSegmentResolver.resolve(
            block = lrcBlock(),
            lrcLines = listOf(
                LrcLine(0L, "Good morning"),
                LrcLine(1000L, "How are you"),
                LrcLine(2500L, "I am fine"),
            ),
        )

        val segments = segmentsOf(result)
        assertEquals(3, segments.size)
        assertEquals(listOf("lrc_0", "lrc_1", "lrc_2"), segments.map { it.id })
        assertEquals(listOf(0L, 1000L, 2500L), segments.map { it.startMs })
        assertEquals(listOf(1000L, 2500L), segments.dropLast(1).map { it.endMs })
        assertNull(segments.last().endMs)
        assertEquals(MediaSource.Asset("audio/tone.wav"), segments.first().audio)
    }

    @Test
    fun resolve_emptyLrcLines_fallsBackToSentences() {
        val result = ShadowingSegmentResolver.resolve(
            block = lrcBlock().copy(sentences = listOf(sentence("s1"))),
            lrcLines = emptyList(),
        )

        val segments = segmentsOf(result)
        assertEquals(listOf("s1"), segments.map { it.id })
        assertEquals("A table for two", segments.single().text)
    }

    @Test
    fun resolve_sentenceWithoutStartDefaultToZero() {
        val result = ShadowingSegmentResolver.resolve(
            block = ShadowingContent(audio = null, lrcAssetPath = null, sentences = listOf(sentence("s1"))),
            lrcLines = emptyList(),
        )

        assertEquals(0L, segmentsOf(result).single().startMs)
        assertNull(segmentsOf(result).single().endMs)
    }

    @Test
    fun resolve_lrcMissingAndNoSentences_returnsLrcMissing() {
        val result = ShadowingSegmentResolver.resolve(
            block = ShadowingContent(
                audio = MediaSource.Asset("audio/tone.wav"),
                lrcAssetPath = "shadowing/missing.lrc",
                sentences = emptyList(),
            ),
            lrcLines = emptyList(),
        )

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.LRC_MISSING), result)
    }

    @Test
    fun resolve_noSegmentsAndNoLrc_returnsNoSegments() {
        val result = ShadowingSegmentResolver.resolve(
            block = ShadowingContent(audio = null, lrcAssetPath = null, sentences = emptyList()),
            lrcLines = emptyList(),
        )

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.NO_SEGMENTS), result)
    }

    @Test
    fun resolve_lrcLinesWithoutBlockAudio_returnsLrcMissing() {
        val result = ShadowingSegmentResolver.resolve(
            block = ShadowingContent(
                audio = null,
                lrcAssetPath = "shadowing/lesson.lrc",
                sentences = emptyList(),
            ),
            lrcLines = listOf(LrcLine(0L, "Hi")),
        )

        assertEquals(ShadowingLoadResult.Failure(ShadowingLoadError.LRC_MISSING), result)
    }

    private fun segmentsOf(result: ShadowingLoadResult): List<ShadowingSegment> {
        assertTrue(result is ShadowingLoadResult.Success)
        return (result as ShadowingLoadResult.Success).segments
    }

    private fun lrcBlock() = ShadowingContent(
        audio = MediaSource.Asset("audio/tone.wav"),
        lrcAssetPath = "shadowing/lesson.lrc",
        sentences = emptyList(),
    )

    private fun sentence(id: String) = ShadowingSentence(
        id = id,
        text = "A table for two",
        audio = MediaSource.Asset("audio/tone.wav"),
        startMs = null,
        endMs = null,
    )
}
