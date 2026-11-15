package com.english.app.domain.practice

import com.english.app.domain.model.DictationQuestion
import com.english.app.domain.model.Lesson
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.Question
import com.english.app.domain.model.SingleChoiceQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeSessionTest {

    @Test
    fun scorePercent_twoCorrectOfThree_roundsTo67() {
        val session = PracticeSession(lessonOf(choiceQuestion(), dictationQuestion(), choiceQuestion()))

        session.submit(PracticeAnswer.Choice(0))
        session.advance()
        session.submit(PracticeAnswer.Text("How are you"))
        session.advance()
        session.submit(PracticeAnswer.Choice(1))

        assertEquals(2, session.correctCount)
        assertEquals(67, session.scorePercent())
    }

    @Test
    fun wrongSingleChoice_recordsPromptAndCorrectOptionText() {
        val session = PracticeSession(lessonOf(choiceQuestion()))

        val outcome = session.submit(PracticeAnswer.Choice(0))

        assertFalse(outcome.correct)
        assertEquals("Good night", outcome.correctAnswerText)
        assertEquals(listOf("选一个"), session.wrongPrompts)
        assertEquals(listOf("Good night"), session.wrongAnswers)
    }

    @Test
    fun dictation_ignoresCaseAndExtraWhitespace() {
        val session = PracticeSession(lessonOf(dictationQuestion()))

        val outcome = session.submit(PracticeAnswer.Text("  How  ARE you "))

        assertTrue(outcome.correct)
        assertEquals("How are you", outcome.correctAnswerText)
    }

    @Test
    fun advance_onLastQuestion_returnsFalseAndFinishes() {
        val session = PracticeSession(lessonOf(choiceQuestion()))

        assertFalse(session.advance())
        assertTrue(session.isFinished)
    }

    @Test(expected = IllegalStateException::class)
    fun submit_twiceForSameQuestion_throws() {
        val session = PracticeSession(lessonOf(choiceQuestion()))
        session.submit(PracticeAnswer.Choice(1))

        session.submit(PracticeAnswer.Choice(1))
    }

    @Test
    fun scorePercent_emptyLesson_returnsZero() {
        val session = PracticeSession(lessonOf())

        assertEquals(0, session.scorePercent())
    }

    private fun lessonOf(vararg questions: Question): Lesson {
        return Lesson(
            id = "lesson_01",
            title = "日常问候",
            level = "A1",
            durationSeconds = 90,
            questions = questions.toList(),
        )
    }

    private fun choiceQuestion(): SingleChoiceQuestion {
        return SingleChoiceQuestion(
            id = "q1",
            prompt = "选一个",
            audio = MediaSource.Asset("audio/placeholder_tone.wav"),
            options = listOf("Good morning", "Good night"),
            answerIndex = 1,
        )
    }

    private fun dictationQuestion(): DictationQuestion {
        return DictationQuestion(
            id = "q2",
            prompt = "听写",
            audio = MediaSource.Asset("audio/placeholder_tone.wav"),
            answer = "How are you",
        )
    }
}
