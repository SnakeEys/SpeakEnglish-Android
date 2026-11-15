package com.english.app.data.lesson

import com.english.app.domain.model.DictationQuestion
import com.english.app.domain.model.Lesson
import com.english.app.domain.model.MediaSource
import com.english.app.domain.model.Question
import com.english.app.domain.model.ShadowingContent
import com.english.app.domain.model.ShadowingSentence
import com.english.app.domain.model.SingleChoiceQuestion
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

sealed interface LessonError {
    val sourceId: String

    data class SourceMissing(override val sourceId: String) : LessonError

    data class MalformedJson(override val sourceId: String) : LessonError

    data class InvalidField(
        override val sourceId: String,
        val path: String,
        val reason: FieldErrorReason,
    ) : LessonError
}

enum class FieldErrorReason {
    MISSING,
    BLANK,
    INVALID_FORMAT,
    OUT_OF_RANGE,
    UNKNOWN_TYPE,
    DUPLICATE_QUESTION_ID,
    DUPLICATE_SENTENCE_ID,
    TOO_FEW_OPTIONS,
    UNSUPPORTED_SCHEME,
}

sealed interface LessonParseResult {
    data class Success(val lesson: Lesson) : LessonParseResult
    data class Failure(val error: LessonError) : LessonParseResult
}

object LessonJsonParser {
    private val lessonIdPattern = Regex("^[a-z0-9_]+$")

    fun parse(sourceId: String, json: String): LessonParseResult {
        val rootElement = try {
            JsonParser.parseString(json)
        } catch (e: JsonParseException) {
            return LessonParseResult.Failure(LessonError.MalformedJson(sourceId))
        }
        val root = rootElement.takeIf { it.isJsonObject }?.asJsonObject
            ?: return invalid(sourceId, "$", FieldErrorReason.INVALID_FORMAT)

        return try {
            LessonParseResult.Success(parseLesson(sourceId, root))
        } catch (failure: FieldParseFailure) {
            LessonParseResult.Failure(failure.error)
        }
    }

    private fun parseLesson(sourceId: String, root: JsonObject): Lesson {
        val id = root.stringField(sourceId, "id", "id")
        if (!lessonIdPattern.matches(id)) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "id", FieldErrorReason.INVALID_FORMAT),
            )
        }
        val title = root.stringField(sourceId, "title", "title")
        val level = root.stringField(sourceId, "level", "level")
        val durationSeconds = root.intField(sourceId, "durationSeconds", "durationSeconds")
        if (durationSeconds <= 0) {
            throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    "durationSeconds",
                    FieldErrorReason.OUT_OF_RANGE,
                ),
            )
        }

        val questionsElement = root.get("questions")
            ?: throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "questions", FieldErrorReason.MISSING),
            )
        if (!questionsElement.isJsonArray) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "questions", FieldErrorReason.INVALID_FORMAT),
            )
        }
        val questionsArray = questionsElement.asJsonArray
        if (questionsArray.size() == 0) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "questions", FieldErrorReason.INVALID_FORMAT),
            )
        }

        val seenIds = mutableSetOf<String>()
        val questions = questionsArray.mapIndexed { index, element ->
            val path = "questions[$index]"
            if (!element.isJsonObject) {
                throw FieldParseFailure(
                    LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
                )
            }
            val question = parseQuestion(sourceId, element.asJsonObject, path)
            if (!seenIds.add(question.id)) {
                throw FieldParseFailure(
                    LessonError.InvalidField(
                        sourceId,
                        "$path.id",
                        FieldErrorReason.DUPLICATE_QUESTION_ID,
                    ),
                )
            }
            question
        }

        return Lesson(
            id = id,
            title = title,
            level = level,
            durationSeconds = durationSeconds,
            questions = questions,
            shadowing = parseShadowing(sourceId, root),
        )
    }

    private fun parseShadowing(sourceId: String, root: JsonObject): ShadowingContent? {
        val element = root.get("shadowing") ?: return null
        if (!element.isJsonObject) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "shadowing", FieldErrorReason.INVALID_FORMAT),
            )
        }
        val json = element.asJsonObject
        val audio = json.get("audio")?.let {
            parseMediaSource(
                sourceId = sourceId,
                path = "shadowing.audio",
                value = it.nonBlankString(sourceId, "shadowing.audio"),
            )
        }
        val lrcAssetPath = json.get("lrc")?.let {
            val lrcMedia = parseMediaSource(
                sourceId = sourceId,
                path = "shadowing.lrc",
                value = it.nonBlankString(sourceId, "shadowing.lrc"),
            )
            when (lrcMedia) {
                is MediaSource.Asset -> lrcMedia.path
                is MediaSource.Remote, is MediaSource.LocalFile -> throw FieldParseFailure(
                    LessonError.InvalidField(
                        sourceId,
                        "shadowing.lrc",
                        FieldErrorReason.UNSUPPORTED_SCHEME,
                    ),
                )
            }
        }

        val sentencesElement = json.get("sentences")
        val sentences = if (sentencesElement == null) {
            emptyList()
        } else {
            if (!sentencesElement.isJsonArray) {
                throw FieldParseFailure(
                    LessonError.InvalidField(
                        sourceId,
                        "shadowing.sentences",
                        FieldErrorReason.INVALID_FORMAT,
                    ),
                )
            }
            val seenIds = mutableSetOf<String>()
            sentencesElement.asJsonArray.mapIndexed { index, sentenceElement ->
                val path = "shadowing.sentences[$index]"
                if (!sentenceElement.isJsonObject) {
                    throw FieldParseFailure(
                        LessonError.InvalidField(
                            sourceId,
                            path,
                            FieldErrorReason.INVALID_FORMAT,
                        ),
                    )
                }
                val sentenceJson = sentenceElement.asJsonObject
                val id = sentenceJson.stringField(sourceId, "id", "$path.id")
                if (!seenIds.add(id)) {
                    throw FieldParseFailure(
                        LessonError.InvalidField(
                            sourceId,
                            "$path.id",
                            FieldErrorReason.DUPLICATE_SENTENCE_ID,
                        ),
                    )
                }
                val text = sentenceJson.stringField(sourceId, "text", "$path.text")
                val sentenceAudio = sentenceJson.get("audio")?.let {
                    parseMediaSource(
                        sourceId = sourceId,
                        path = "$path.audio",
                        value = it.nonBlankString(sourceId, "$path.audio"),
                    )
                } ?: audio ?: throw FieldParseFailure(
                    LessonError.InvalidField(
                        sourceId,
                        "$path.audio",
                        FieldErrorReason.MISSING,
                    ),
                )
                val startMs = sentenceJson.longField(sourceId, "startMs", "$path.startMs")
                val endMs = sentenceJson.longField(sourceId, "endMs", "$path.endMs")
                if (startMs != null && endMs != null && endMs <= startMs) {
                    throw FieldParseFailure(
                        LessonError.InvalidField(
                            sourceId,
                            "$path.endMs",
                            FieldErrorReason.OUT_OF_RANGE,
                        ),
                    )
                }
                ShadowingSentence(
                    id = id,
                    text = text,
                    audio = sentenceAudio,
                    startMs = startMs,
                    endMs = endMs,
                )
            }
        }

        if (lrcAssetPath == null && sentences.isEmpty()) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "shadowing", FieldErrorReason.MISSING),
            )
        }
        if (lrcAssetPath != null && audio == null) {
            throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    "shadowing.audio",
                    FieldErrorReason.MISSING,
                ),
            )
        }

        return ShadowingContent(
            audio = audio,
            lrcAssetPath = lrcAssetPath,
            sentences = sentences,
        )
    }

    private fun parseQuestion(sourceId: String, json: JsonObject, path: String): Question {
        val id = json.stringField(sourceId, "id", "$path.id")
        val type = json.stringField(sourceId, "type", "$path.type")
        val prompt = json.stringField(sourceId, "prompt", "$path.prompt")
        val audio = parseMediaSource(
            sourceId = sourceId,
            path = "$path.audio",
            value = json.stringField(sourceId, "audio", "$path.audio"),
        )
        val explanation = json.optionalNonBlankString(sourceId, "explanation", "$path.explanation")

        return when (type) {
            TYPE_SINGLE_CHOICE -> parseSingleChoice(
                sourceId = sourceId,
                json = json,
                path = path,
                id = id,
                prompt = prompt,
                audio = audio,
                explanation = explanation,
            )
            TYPE_DICTATION -> DictationQuestion(
                id = id,
                prompt = prompt,
                audio = audio,
                answer = json.stringField(sourceId, "answer", "$path.answer"),
                explanation = explanation,
            )
            else -> throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "$path.type", FieldErrorReason.UNKNOWN_TYPE),
            )
        }
    }

    private fun parseSingleChoice(
        sourceId: String,
        json: JsonObject,
        path: String,
        id: String,
        prompt: String,
        audio: MediaSource,
        explanation: String?,
    ): SingleChoiceQuestion {
        val optionsElement = json.get("options")
            ?: throw FieldParseFailure(
                LessonError.InvalidField(sourceId, "$path.options", FieldErrorReason.MISSING),
            )
        if (!optionsElement.isJsonArray) {
            throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    "$path.options",
                    FieldErrorReason.INVALID_FORMAT,
                ),
            )
        }
        val optionsArray = optionsElement.asJsonArray
        if (optionsArray.size() < 2) {
            throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    "$path.options",
                    FieldErrorReason.TOO_FEW_OPTIONS,
                ),
            )
        }
        val options = optionsArray.mapIndexed { index, element ->
            element.nonBlankString(sourceId, "$path.options[$index]")
        }

        val answerIndex = json.intField(sourceId, "answerIndex", "$path.answerIndex")
        if (answerIndex < 0 || answerIndex >= options.size) {
            throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    "$path.answerIndex",
                    FieldErrorReason.OUT_OF_RANGE,
                ),
            )
        }

        return SingleChoiceQuestion(
            id = id,
            prompt = prompt,
            audio = audio,
            options = options,
            answerIndex = answerIndex,
            explanation = explanation,
        )
    }

    private fun parseMediaSource(sourceId: String, path: String, value: String): MediaSource {
        return when {
            value.startsWith(ASSET_PREFIX) -> {
                val assetPath = value.removePrefix(ASSET_PREFIX)
                if (assetPath.isBlank()) {
                    throw FieldParseFailure(
                        LessonError.InvalidField(
                            sourceId,
                            path,
                            FieldErrorReason.INVALID_FORMAT,
                        ),
                    )
                }
                MediaSource.Asset(assetPath)
            }
            value.startsWith("http://") || value.startsWith("https://") -> {
                MediaSource.Remote(value)
            }
            else -> throw FieldParseFailure(
                LessonError.InvalidField(
                    sourceId,
                    path,
                    FieldErrorReason.UNSUPPORTED_SCHEME,
                ),
            )
        }
    }

    private fun invalid(sourceId: String, path: String, reason: FieldErrorReason): LessonParseResult {
        return LessonParseResult.Failure(LessonError.InvalidField(sourceId, path, reason))
    }

    private fun JsonObject.stringField(sourceId: String, name: String, path: String): String {
        return get(name).nonBlankString(sourceId, path)
    }

    private fun JsonObject.optionalNonBlankString(
        sourceId: String,
        name: String,
        path: String,
    ): String? {
        val element = get(name) ?: return null
        return element.nonBlankString(sourceId, path)
    }

    private fun JsonElement?.nonBlankString(sourceId: String, path: String): String {
        if (this == null) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.MISSING),
            )
        }
        if (!isJsonPrimitive || !asJsonPrimitive.isString) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
            )
        }
        val value = asString
        if (value.isBlank()) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.BLANK),
            )
        }
        return value
    }

    private fun JsonObject.intField(sourceId: String, name: String, path: String): Int {
        val element = get(name)
            ?: throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.MISSING),
            )
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
            )
        }
        return try {
            element.asInt
        } catch (e: NumberFormatException) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
            )
        }
    }

    private fun JsonObject.longField(sourceId: String, name: String, path: String): Long? {
        val element = get(name) ?: return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
            )
        }
        val value = try {
            element.asLong
        } catch (e: NumberFormatException) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.INVALID_FORMAT),
            )
        }
        if (value < 0L) {
            throw FieldParseFailure(
                LessonError.InvalidField(sourceId, path, FieldErrorReason.OUT_OF_RANGE),
            )
        }
        return value
    }

    private class FieldParseFailure(val error: LessonError) : RuntimeException()

    private const val TYPE_SINGLE_CHOICE = "single_choice"
    private const val TYPE_DICTATION = "dictation"
    private const val ASSET_PREFIX = "asset://"
}
