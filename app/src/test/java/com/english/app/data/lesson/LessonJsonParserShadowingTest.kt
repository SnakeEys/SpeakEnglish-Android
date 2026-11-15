package com.english.app.data.lesson

import com.english.app.domain.model.Lesson
import com.english.app.domain.model.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonJsonParserShadowingTest {

    @Test
    fun parse_absentShadowing_leavesNull() {
        val lesson = lessonOf(LessonJsonParser.parse(SOURCE_ID, lessonJson()))

        assertNull(lesson.shadowing)
    }

    @Test
    fun parse_lrcShadowing_extractsAudioAndLrcPath() {
        val lesson = lessonOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """{"audio":"asset://audio/placeholder_tone.wav","lrc":"asset://shadowing/lesson.lrc"}""",
                ),
            ),
        )

        val shadowing = requireNotNull(lesson.shadowing)
        assertEquals(MediaSource.Asset("audio/placeholder_tone.wav"), shadowing.audio)
        assertEquals("shadowing/lesson.lrc", shadowing.lrcAssetPath)
        assertTrue(shadowing.sentences.isEmpty())
    }

    @Test
    fun parse_sentenceShadowing_inheritsBlockAudio() {
        val lesson = lessonOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """
                    {"audio":"asset://audio/placeholder_tone.wav",
                     "sentences":[{"id":"s1","text":"A table for two","startMs":0,"endMs":1000}]}
                    """.trimIndent(),
                ),
            ),
        )

        val sentence = requireNotNull(lesson.shadowing).sentences.single()
        assertEquals("s1", sentence.id)
        assertEquals(MediaSource.Asset("audio/placeholder_tone.wav"), sentence.audio)
        assertEquals(0L, sentence.startMs)
        assertEquals(1000L, sentence.endMs)
    }

    @Test
    fun parse_sentenceWithoutAudioOrBlockAudio_returnsMissing() {
        val error = failureOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson("""{"sentences":[{"id":"s1","text":"Hi"}]}"""),
            ),
        )

        assertInvalidField(error, "shadowing.sentences[0].audio", FieldErrorReason.MISSING)
    }

    @Test
    fun parse_duplicateSentenceId_returnsDuplicateSentenceId() {
        val error = failureOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """
                    {"sentences":[
                      {"id":"s1","text":"One","audio":"asset://audio/tone.wav"},
                      {"id":"s1","text":"Two","audio":"asset://audio/tone.wav"}]}
                    """.trimIndent(),
                ),
            ),
        )

        assertInvalidField(error, "shadowing.sentences[1].id", FieldErrorReason.DUPLICATE_SENTENCE_ID)
    }

    @Test
    fun parse_endNotAfterStart_returnsOutOfRange() {
        val error = failureOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """{"sentences":[{"id":"s1","text":"Hi","audio":"asset://audio/tone.wav","startMs":1000,"endMs":1000}]}""",
                ),
            ),
        )

        assertInvalidField(error, "shadowing.sentences[0].endMs", FieldErrorReason.OUT_OF_RANGE)
    }

    @Test
    fun parse_negativeStartMs_returnsOutOfRange() {
        val error = failureOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """{"sentences":[{"id":"s1","text":"Hi","audio":"asset://audio/tone.wav","startMs":-1}]}""",
                ),
            ),
        )

        assertInvalidField(error, "shadowing.sentences[0].startMs", FieldErrorReason.OUT_OF_RANGE)
    }

    @Test
    fun parse_shadowingWithoutLrcAndSentences_returnsMissing() {
        val error = failureOf(
            LessonJsonParser.parse(SOURCE_ID, lessonJson("""{"audio":"asset://audio/tone.wav"}""")),
        )

        assertInvalidField(error, "shadowing", FieldErrorReason.MISSING)
    }

    @Test
    fun parse_lrcWithoutAudio_returnsMissing() {
        val error = failureOf(
            LessonJsonParser.parse(SOURCE_ID, lessonJson("""{"lrc":"asset://shadowing/lesson.lrc"}""")),
        )

        assertInvalidField(error, "shadowing.audio", FieldErrorReason.MISSING)
    }

    @Test
    fun parse_nonAssetLrc_returnsUnsupportedScheme() {
        val error = failureOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """{"audio":"asset://audio/tone.wav","lrc":"https://example.com/lesson.lrc"}""",
                ),
            ),
        )

        assertInvalidField(error, "shadowing.lrc", FieldErrorReason.UNSUPPORTED_SCHEME)
    }

    @Test
    fun parse_unknownShadowingFields_areIgnored() {
        val lesson = lessonOf(
            LessonJsonParser.parse(
                SOURCE_ID,
                lessonJson(
                    """
                    {"audio":"asset://audio/tone.wav","note":"ignored",
                     "sentences":[{"id":"s1","text":"Hi","startMs":0,"extra":true}]}
                    """.trimIndent(),
                ),
            ),
        )

        assertEquals("s1", requireNotNull(lesson.shadowing).sentences.single().id)
    }

    private fun lessonOf(result: LessonParseResult): Lesson {
        assertTrue(result is LessonParseResult.Success)
        return (result as LessonParseResult.Success).lesson
    }

    private fun failureOf(result: LessonParseResult): LessonError {
        assertTrue(result is LessonParseResult.Failure)
        return (result as LessonParseResult.Failure).error
    }

    private fun assertInvalidField(
        error: LessonError,
        path: String,
        reason: FieldErrorReason,
    ) {
        assertTrue(error is LessonError.InvalidField)
        val invalid = error as LessonError.InvalidField
        assertEquals(path, invalid.path)
        assertEquals(reason, invalid.reason)
    }

    private fun lessonJson(shadowing: String? = null): String {
        val shadowingField = shadowing?.let { ",\n  \"shadowing\": $it" }.orEmpty()
        return """
            {
              "id": "lesson_01",
              "title": "日常问候",
              "level": "A1",
              "durationSeconds": 90,
              "questions": [
                {"id":"q1","type":"dictation","prompt":"听写","audio":"asset://audio/placeholder_tone.wav","answer":"Hi"}
              ]$shadowingField
            }
        """.trimIndent()
    }

    private companion object {
        const val SOURCE_ID = "lessons/lesson_01.json"
    }
}
