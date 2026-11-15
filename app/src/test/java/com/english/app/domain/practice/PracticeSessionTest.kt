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
        val session = PracticeSession(
            lessonOf(choiceQuestion(), dictationQuestion(), choiceQuestion(id = "q3", prompt = "再选一个")),
        )

        session.submit(PracticeAnswer.Choice(0))
        session.goToNext()
        session.submit(PracticeAnswer.Text("How are you"))
        session.goToNext()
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
    fun submit_twiceForSameQuestion_throwsEvenAfterNavigatingAway() {
        val session = PracticeSession(lessonOf(choiceQuestion(), dictationQuestion()))
        session.submit(PracticeAnswer.Choice(1))
        session.goToNext()
        session.goToPrevious()

        val error = runCatching { session.submit(PracticeAnswer.Choice(1)) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertEquals(1, session.correctCount)
        assertEquals(1, session.answeredCount)
    }

    @Test
    fun scorePercent_emptyLesson_returnsZero() {
        val session = PracticeSession(lessonOf())

        assertEquals(0, session.scorePercent())
    }

    @Test
    fun goToPrevious_afterAnswer_preservesRecordAndOutcome() {
        val session = PracticeSession(lessonOf(choiceQuestion(), dictationQuestion()))

        session.submit(PracticeAnswer.Choice(1))
        session.goToNext()
        session.goToPrevious()

        assertEquals(PracticeAnswer.Choice(1), session.recordAt(0)?.answer)
        assertEquals(true, session.recordAt(0)?.outcome?.correct)
        assertEquals(1, session.answeredCount)
        assertEquals(0, session.currentIndex)
    }

    @Test
    fun goToNextUnanswered_skipsAnsweredAndWraps() {
        val session = PracticeSession(
            lessonOf(choiceQuestion(), dictationQuestion(), choiceQuestion(id = "q3", prompt = "再选一个")),
        )
        session.submit(PracticeAnswer.Choice(1))
        session.goTo(2)
        session.submit(PracticeAnswer.Choice(1))

        assertTrue(session.goToNextUnanswered())
        assertEquals(1, session.currentIndex)

        session.submit(PracticeAnswer.Text("How are you"))
        assertFalse(session.goToNextUnanswered())
    }

    @Test
    fun allAnswered_falseUntilEveryQuestionAnswered() {
        val session = PracticeSession(lessonOf(choiceQuestion(), dictationQuestion()))

        session.submit(PracticeAnswer.Choice(1))
        assertFalse(session.allAnswered)

        session.goToNext()
        session.submit(PracticeAnswer.Text("How are you"))
        assertTrue(session.allAnswered)
    }

    @Test
    fun wrongLists_followQuestionOrderAfterOutOfOrderAnswering() {
        val session = PracticeSession(
            lessonOf(choiceQuestion(), dictationQuestion(), choiceQuestion(id = "q3", prompt = "再选一个")),
        )

        session.goTo(2)
        session.submit(PracticeAnswer.Choice(0))
        session.goTo(0)
        session.submit(PracticeAnswer.Choice(0))

        assertEquals(listOf("选一个", "再选一个"), session.wrongPrompts)
        assertEquals(listOf("Good night", "Good night"), session.wrongAnswers)
    }

    @Test
    fun scorePercent_outOfOrderAnswers_matchesPerQuestionOutcomes() {
        val session = PracticeSession(
            lessonOf(choiceQuestion(), dictationQuestion(), choiceQuestion(id = "q3", prompt = "再选一个")),
        )

        session.goTo(2)
        session.submit(PracticeAnswer.Choice(1))
        session.goTo(0)
        session.submit(PracticeAnswer.Choice(1))
        session.goTo(1)
        session.submit(PracticeAnswer.Text("wrong"))

        assertEquals(2, session.correctCount)
        assertEquals(67, session.scorePercent())
    }

    @Test
    fun goTo_outOfRange_throws() {
        val session = PracticeSession(lessonOf(choiceQuestion()))

        val error = runCatching { session.goTo(1) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun goToNext_atLastIndexAndPreviousAtFirstIndex_returnFalse() {
        val session = PracticeSession(lessonOf(choiceQuestion(), dictationQuestion()))

        assertFalse(session.goToPrevious())
        session.goTo(1)
        assertFalse(session.goToNext())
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

    private fun choiceQuestion(
        id: String = "q1",
        prompt: String = "选一个",
    ): SingleChoiceQuestion {
        return SingleChoiceQuestion(
            id = id,
            prompt = prompt,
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
