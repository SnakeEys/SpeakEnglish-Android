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

data class QuestionRecord(val answer: PracticeAnswer, val outcome: AnswerOutcome)

/**
 * 练习会话：按题目 id 保存作答记录，支持任意顺索引前后切换。
 * 重复提交同一题抛 [IllegalStateException] 且不重复计分；错题清单始终按题目原始顺序输出。
 */
class PracticeSession(private val lesson: Lesson) {

    val total: Int = lesson.questions.size

    var currentIndex: Int = 0
        private set

    private val recordsByQuestionId = mutableMapOf<String, QuestionRecord>()

    val answeredCount: Int get() = recordsByQuestionId.size

    val allAnswered: Boolean get() = total > 0 && answeredCount == total

    val correctCount: Int get() = recordsByQuestionId.values.count { it.outcome.correct }

    val wrongPrompts: List<String> get() = wrongQuestions().map { it.prompt }

    val wrongAnswers: List<String> get() = wrongQuestions().map { correctAnswerTextOf(it) }

    fun currentQuestion(): Question {
        check(currentIndex in lesson.questions.indices) { "No current question" }
        return lesson.questions[currentIndex]
    }

    fun recordAt(index: Int): QuestionRecord? =
        recordsByQuestionId[lesson.questions[index].id]

    fun currentRecord(): QuestionRecord? =
        if (currentIndex in lesson.questions.indices) recordAt(currentIndex) else null

    fun submit(answer: PracticeAnswer): AnswerOutcome {
        val question = currentQuestion()
        check(recordsByQuestionId[question.id] == null) { "Answer already submitted" }

        val correctAnswerText = correctAnswerTextOf(question)
        val correct = when (answer) {
            is PracticeAnswer.Choice -> {
                question is SingleChoiceQuestion && answer.index == question.answerIndex
            }
            is PracticeAnswer.Text -> {
                question is DictationQuestion && AnswerMatcher.matches(question.answer, answer.value)
            }
        }

        val outcome = AnswerOutcome(correct = correct, correctAnswerText = correctAnswerText)
        recordsByQuestionId[question.id] = QuestionRecord(answer, outcome)
        return outcome
    }

    fun goTo(index: Int) {
        require(index in lesson.questions.indices) { "Question index out of range: $index" }
        currentIndex = index
    }

    fun goToNext(): Boolean {
        if (currentIndex + 1 >= total) return false
        currentIndex++
        return true
    }

    fun goToPrevious(): Boolean {
        if (currentIndex <= 0) return false
        currentIndex--
        return true
    }

    /** 从当前题之后开始找第一道未作答的题，找不到则回绕到开头；全部已答返回 false。 */
    fun goToNextUnanswered(): Boolean {
        if (allAnswered) return false
        val order = (currentIndex + 1 until total) + (0 until currentIndex)
        currentIndex = order.first { recordAt(it) == null }
        return true
    }

    fun scorePercent(): Int {
        if (total == 0) return 0
        return (correctCount * 100.0 / total).roundToInt()
    }

    private fun wrongQuestions(): List<Question> =
        lesson.questions.filter { recordsByQuestionId[it.id]?.outcome?.correct == false }

    private fun correctAnswerTextOf(question: Question): String = when (question) {
        is SingleChoiceQuestion -> question.options[question.answerIndex]
        is DictationQuestion -> question.answer
    }
}
