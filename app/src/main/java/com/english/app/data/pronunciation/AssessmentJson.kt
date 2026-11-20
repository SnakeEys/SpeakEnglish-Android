package com.english.app.data.pronunciation

import com.english.app.domain.pronunciation.AccentResult
import com.english.app.domain.pronunciation.HalfEven
import com.english.app.domain.pronunciation.PhoneScore
import com.english.app.domain.pronunciation.PronunciationAssessor
import com.english.app.domain.pronunciation.SentenceResult
import com.english.app.domain.pronunciation.WordResult
import com.english.app.domain.pronunciation.WordScore
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject

/**
 * 评测结果的 JSON 契约。字段与顺序逐项对齐 `pipeline.py` 的 dict 构造顺序，
 * 保证同一个 Android 输出可以和 PC 参考实现的 JSON 做逐字段 diff。
 */
object AssessmentJson {

    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .serializeNulls()
        .disableHtmlEscaping()
        .create()

    fun word(result: WordResult, modelVersion: String): String =
        gson.toJson(wordObject(result, modelVersion))

    fun sentence(result: SentenceResult): String = gson.toJson(sentenceObject(result))

    fun wordObject(result: WordResult, modelVersion: String): JsonObject {
        val root = JsonObject()
        root.addProperty("word", result.word)
        root.add("en-gb", wordAccent(result.enGb, modelVersion))
        root.add("en-us", wordAccent(result.enUs, modelVersion))
        root.add("best", result.best?.let { com.google.gson.JsonPrimitive(it) } ?: JsonNull.INSTANCE)
        if (result.best == null) {
            root.addProperty(
                "reason",
                result.reason ?: PronunciationAssessor.DEFAULT_FAILURE_REASON,
            )
        }
        return root
    }

    fun sentenceObject(result: SentenceResult): JsonObject {
        val root = JsonObject()
        root.addProperty("text", result.text)
        root.add("en-gb", sentenceAccent(result.enGb))
        root.add("en-us", sentenceAccent(result.enUs))
        root.add("best", result.best?.let { com.google.gson.JsonPrimitive(it) } ?: JsonNull.INSTANCE)
        if (result.best == null) {
            root.addProperty(
                "reason",
                result.reason ?: PronunciationAssessor.DEFAULT_FAILURE_REASON,
            )
        }
        return root
    }

    private fun wordAccent(result: AccentResult, modelVersion: String): JsonObject =
        when (result) {
            is AccentResult.Valid -> JsonObject().apply {
                addProperty("valid", true)
                addProperty("model_version", modelVersion)
                addProperty("speech_seconds", HalfEven.round2(result.speechSeconds))
                add("phones", phones(result.phones))
                addProperty("word_score", result.wordScore)
                addProperty("align_score", HalfEven.round2(result.alignScore))
            }
            is AccentResult.ValidSentence -> sentenceAccent(result)
            is AccentResult.Invalid -> invalid(result)
        }

    private fun sentenceAccent(result: AccentResult): JsonObject =
        when (result) {
            is AccentResult.ValidSentence -> JsonObject().apply {
                addProperty("valid", true)
                addProperty("speech_seconds", HalfEven.round2(result.speechSeconds))
                add("words", words(result.words))
                addProperty("sentence_score", result.sentenceScore)
                addProperty("align_score", HalfEven.round2(result.alignScore))
            }
            is AccentResult.Valid -> throw IllegalStateException("句子结果中出现了单词结果块")
            is AccentResult.Invalid -> invalid(result)
        }

    private fun invalid(result: AccentResult.Invalid): JsonObject = JsonObject().apply {
        addProperty("valid", false)
        addProperty("reason", result.reason)
    }

    private fun words(items: List<WordScore>): JsonArray = JsonArray().apply {
        for (item in items) {
            add(JsonObject().apply {
                addProperty("word", item.word)
                addProperty("score", item.score)
                add("frames", frames(item.frames))
                add("phones", phones(item.phones))
            })
        }
    }

    private fun phones(items: List<PhoneScore>): JsonArray = JsonArray().apply {
        for (item in items) {
            add(JsonObject().apply {
                addProperty("phone", item.phone)
                addProperty("gop", item.gop)
                addProperty("score", item.score)
                addProperty("label", item.label)
                add("frames", frames(item.frames))
            })
        }
    }

    /** 参考实现只输出帧区间的首尾两点，未分到帧时为空数组。 */
    private fun frames(frames: List<Int>): JsonArray = JsonArray().apply {
        if (frames.isNotEmpty()) {
            add(frames.first())
            add(frames.last())
        }
    }
}
