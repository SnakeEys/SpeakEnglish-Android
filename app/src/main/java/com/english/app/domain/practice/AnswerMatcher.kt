package com.english.app.domain.practice

import java.util.Locale

object AnswerMatcher {
    private val whitespace = Regex("\\s+")

    fun normalize(text: String): String {
        return text.trim().lowercase(Locale.ROOT).replace(whitespace, " ")
    }

    fun matches(expected: String, actual: String): Boolean {
        return normalize(expected) == normalize(actual)
    }
}
