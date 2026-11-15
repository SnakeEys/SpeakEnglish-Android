package com.english.app.data.lesson

import com.english.app.domain.model.DictationQuestion
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.SingleChoiceQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonJsonParserTest {

    @Test
    fun parse_validLesson_extractsAllFields() {
        val result = LessonJsonParser.parse(SOURCE_ID, lessonJson())

        val lesson = (result as LessonParseResult.Success).lesson
        assertEquals("lesson_01", lesson.id)
        assertEquals("日常问候", lesson.title)
        assertEquals("A1", lesson.level)
        assertEquals(90, lesson.durationSeconds)
        assertEquals(2, lesson.questions.size)

        val choice = lesson.questions[0] as SingleChoiceQuestion
        assertEquals("q1", choice.id)
        assertEquals("选一个", choice.prompt)
        assertEquals(listOf("A", "B"), choice.options)
        assertEquals(0, choice.answerIndex)
        assertEquals(MediaSource.Asset("audio/placeholder_tone.wav"), choice.audio)

        val dictation = lesson.questions[1] as DictationQuestion
        assertEquals("q2", dictation.id)
        assertEquals("How are you", dictation.answer)
    }

    @Test
    fun parse_assetUri_mapsToAssetSource() {
        val result = LessonJsonParser.parse(SOURCE_ID, lessonJson())

        val lesson = (result as LessonParseResult.Success).lesson
        assertEquals(
            MediaSource.Asset("audio/placeholder_tone.wav"),
            lesson.questions.first().audio,
        )
    }

    @Test
    fun parse_httpsUri_mapsToRemoteSource() {
        val json = lessonJson(audio = "https://example.com/a.mp3")

        val result = LessonJsonParser.parse(SOURCE_ID, json)

        val lesson = (result as LessonParseResult.Success).lesson
        assertEquals(MediaSource.Remote("https://example.com/a.mp3"), lesson.questions.first().audio)
    }

    @Test
    fun parse_unsupportedScheme_returnsUnsupportedScheme() {
        val json = lessonJson(audio = "file:///x.mp3")

        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, json))

        assertEquals(
            LessonError.InvalidField(
                SOURCE_ID,
                "questions[0].audio",
                FieldErrorReason.UNSUPPORTED_SCHEME,
            ),
            error,
        )
    }

    @Test
    fun parse_malformedJson_returnsMalformedJson() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, "{ \"id\": \"bad\" "))

        assertEquals(LessonError.MalformedJson(SOURCE_ID), error)
    }

    @Test
    fun parse_missingTitle_returnsMissingField() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(title = null)))

        assertEquals(
            LessonError.InvalidField(SOURCE_ID, "title", FieldErrorReason.MISSING),
            error,
        )
    }

    @Test
    fun parse_answerIndexOutOfRange_returnsOutOfRange() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(answerIndex = 2)))

        assertEquals(
            LessonError.InvalidField(
                SOURCE_ID,
                "questions[0].answerIndex",
                FieldErrorReason.OUT_OF_RANGE,
            ),
            error,
        )
    }

    @Test
    fun parse_blankDictationAnswer_returnsBlank() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(dictationAnswer = "  ")))

        assertEquals(
            LessonError.InvalidField(SOURCE_ID, "questions[1].answer", FieldErrorReason.BLANK),
            error,
        )
    }

    @Test
    fun parse_unknownType_returnsUnknownType() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(choiceType = "match")))

        assertEquals(
            LessonError.InvalidField(SOURCE_ID, "questions[0].type", FieldErrorReason.UNKNOWN_TYPE),
            error,
        )
    }

    @Test
    fun parse_duplicateQuestionId_returnsDuplicateQuestionId() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(dictationId = "q1")))

        assertEquals(
            LessonError.InvalidField(
                SOURCE_ID,
                "questions[1].id",
                FieldErrorReason.DUPLICATE_QUESTION_ID,
            ),
            error,
        )
    }

    @Test
    fun parse_uppercaseLessonId_returnsInvalidFormat() {
        val error = failureOf(LessonJsonParser.parse(SOURCE_ID, lessonJson(id = "Lesson_01")))

        assertEquals(
            LessonError.InvalidField(SOURCE_ID, "id", FieldErrorReason.INVALID_FORMAT),
            error,
        )
    }

    @Test
    fun parse_explanationOnChoiceQuestion_extracted() {
        val json = lessonJson(explanation = "A 是最常见的回应。")

        val result = LessonJsonParser.parse(SOURCE_ID, json)

        val lesson = (result as LessonParseResult.Success).lesson
        assertEquals("A 是最常见的回应。", lesson.questions[0].explanation)
        assertEquals(null, lesson.questions[1].explanation)
    }

    @Test
    fun parse_absentExplanation_isNull() {
        val result = LessonJsonParser.parse(SOURCE_ID, lessonJson())

        val lesson = (result as LessonParseResult.Success).lesson
        assertEquals(null, lesson.questions[0].explanation)
    }

    @Test
    fun parse_blankExplanation_returnsBlank() {
        val error = failureOf(
            LessonJsonParser.parse(SOURCE_ID, lessonJson(explanation = "   ")),
        )

        assertEquals(
            LessonError.InvalidField(SOURCE_ID, "questions[0].explanation", FieldErrorReason.BLANK),
            error,
        )
    }

    private fun lessonJson(
        id: String = "lesson_01",
        title: String? = "日常问候",
        audio: String = "asset://audio/placeholder_tone.wav",
        choiceType: String = "single_choice",
        answerIndex: Int = 0,
        dictationId: String = "q2",
        dictationAnswer: String = "How are you",
        explanation: String? = null,
    ): String {
        val titleLine = title?.let { "  \"title\": \"$it\"," } ?: ""
        val explanationSuffix = explanation?.let { ",\n          \"explanation\": \"$it\"" }.orEmpty()
        return """
            {
              "id": "$id",
            $titleLine
              "level": "A1",
              "durationSeconds": 90,
              "questions": [
                {
                  "id": "q1",
                  "type": "$choiceType",
                  "prompt": "选一个",
                  "audio": "$audio",
                  "options": ["A", "B"],
                  "answerIndex": $answerIndex$explanationSuffix
                },
                {
                  "id": "$dictationId",
                  "type": "dictation",
                  "prompt": "听写",
                  "audio": "$audio",
                  "answer": "$dictationAnswer"
                }
              ]
            }
        """.trimIndent()
    }

    private fun failureOf(result: LessonParseResult): LessonError {
        assertTrue("Expected failure but was $result", result is LessonParseResult.Failure)
        return (result as LessonParseResult.Failure).error
    }

    private companion object {
        const val SOURCE_ID = "lessons/lesson_01.json"
    }
}
