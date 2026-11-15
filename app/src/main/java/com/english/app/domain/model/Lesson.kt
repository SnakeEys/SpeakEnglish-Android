package com.english.app.domain.model

data class Lesson(
    val id: String,
    val title: String,
    val level: String,
    val durationSeconds: Int,
    val questions: List<Question>,
    val shadowing: ShadowingContent? = null,
)

sealed interface Question {
    val id: String
    val prompt: String
    val audio: MediaSource
}

data class SingleChoiceQuestion(
    override val id: String,
    override val prompt: String,
    override val audio: MediaSource,
    val options: List<String>,
    val answerIndex: Int,
) : Question

data class DictationQuestion(
    override val id: String,
    override val prompt: String,
    override val audio: MediaSource,
    val answer: String,
) : Question
