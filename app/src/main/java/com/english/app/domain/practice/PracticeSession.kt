package com.english.app.domain.practice

import com.english.app.domain.model.DictationQuestion
import com.english.app.domain.model.Lesson
import com.english.app.domain.model.Question
import com.english.app.domain.model.SingleChoiceQuestion
import kotlin.math.roundToInt

sealed interface PracticeAnswer {
    data class Choice(val index: Int) : PracticeAnswer
    data class Text(val value: String) : PracticeAnswer
}

data class AnswerOutcome(val correct: Boolean, val correctAnswerText: String)

class PracticeSession(private val lesson: Lesson) {

    val total: Int = lesson.questions.size

    var currentIndex: Int = 0
        private set

    var correctCount: Int = 0
        private set

    private val mutableWrongPrompts = mutableListOf<String>()
    val wrongPrompts: List<String> get() = mutableWrongPrompts.toList()

    private val mutableWrongAnswers = mutableListOf<String>()
    val wrongAnswers: List<String> get() = mutableWrongAnswers.toList()

    private var submittedForCurrent = false

    val isFinished: Boolean get() = currentIndex >= total

    fun currentQuestion(): Question {
        check(!isFinished) { "Practice session is finished" }
        return lesson.questions[currentIndex]
    }

    fun submit(answer: PracticeAnswer): AnswerOutcome {
        check(!isFinished) { "Practice session is finished" }
        check(!submittedForCurrent) { "Answer already submitted" }

        val question = lesson.questions[currentIndex]
        val correctAnswerText = when (question) {
            is SingleChoiceQuestion -> question.options[question.answerIndex]
            is DictationQuestion -> question.answer
        }
        val correct = when (answer) {
            is PracticeAnswer.Choice -> {
                question is SingleChoiceQuestion && answer.index == question.answerIndex
            }
            is PracticeAnswer.Text -> {
                question is DictationQuestion && AnswerMatcher.matches(question.answer, answer.value)
            }
        }

        submittedForCurrent = true
        if (correct) {
            correctCount++
        } else {
            mutableWrongPrompts.add(question.prompt)
            mutableWrongAnswers.add(correctAnswerText)
        }
        return AnswerOutcome(correct = correct, correctAnswerText = correctAnswerText)
    }

    fun advance(): Boolean {
        if (isFinished) return false
        currentIndex++
        submittedForCurrent = false
        return !isFinished
    }

    fun scorePercent(): Int {
        if (total == 0) return 0
        return (correctCount * 100.0 / total).roundToInt()
    }
}
