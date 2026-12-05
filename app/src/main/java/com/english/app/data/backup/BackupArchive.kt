package com.english.app.data.backup

import com.english.app.domain.model.ArticleProgress
import com.english.app.domain.model.CompletionMode
import com.english.app.domain.model.PracticeEvent
import com.english.app.domain.model.PracticeEventType
import com.english.app.domain.model.SegmentCompletion
import com.english.app.domain.model.SegmentScore
import com.english.app.domain.model.SavedWord
import com.english.app.domain.pronunciation.ScoreBand
import com.english.app.domain.pronunciation.WordScoreView
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter

/** 一次导出涉及五张用户表快照（v1 备份没有 words，导入时视为 0 条）。 */
class BackupSections(
    val progress: List<ArticleProgress>,
    val scores: List<SegmentScore>,
    val completions: List<SegmentCompletion>,
    val events: List<PracticeEvent>,
    val words: List<SavedWord> = emptyList(),
) {
    val total: Int
        get() = progress.size + scores.size + completions.size + events.size + words.size

    val counts: Map<String, Int>
        get() = linkedMapOf(
            BackupProtocol.SECTION_PROGRESS to progress.size,
            BackupProtocol.SECTION_SCORES to scores.size,
            BackupProtocol.SECTION_COMPLETIONS to completions.size,
            BackupProtocol.SECTION_EVENTS to events.size,
            BackupProtocol.SECTION_WORDS to words.size,
        )
}

/** 解析出的包头；`counts` 为包内声明值，`integrity` 为已校验通过的摘要。 */
data class BackupHeader(
    val appVersionName: String,
    val appVersionCode: Int,
    val exportedAtMs: Long,
    val integrity: String,
    val counts: Map<String, Int>,
) {
    val totalRecords: Int get() = counts.values.sum()
}

/** 四道预检各自对应的失败原因。 */
enum class BackupProblem {
    /** `format` 不是 `speakenglish.backup`。 */
    NOT_BACKUP,

    /** 包内 `schema_version` 高于本端支持版本。 */
    VERSION_TOO_NEW,

    /** 摘要不符：文件被截断或改写。 */
    INTEGRITY_MISMATCH,

    /** `counts` 与实际条数不符。 */
    COUNT_MISMATCH,

    /** 结构不合法（缺字段、JSON 截断、数组未闭合等）。 */
    MALFORMED,
}

sealed interface BackupReadOutcome {

    data class Ok(
        val header: BackupHeader,
        /** 枚举值不被本端认识而跳过的记录数；计入导入摘要的「跳过」。 */
        val unsupported: Int,
    ) : BackupReadOutcome

    data class Failed(val problem: BackupProblem) : BackupReadOutcome
}

/** 逐条回调；导入时用它把记录即时写入。 */
interface BackupVisitor {

    fun onProgressRecord(record: ArticleProgress) = Unit

    fun onScoreRecord(record: SegmentScore) = Unit

    fun onCompletionRecord(record: SegmentCompletion) = Unit

    fun onEventRecord(record: PracticeEvent) = Unit

    fun onWordRecord(record: SavedWord) = Unit
}

/**
 * 备份文件的读写。
 *
 * 写：逐条序列化到数据段缓冲区（不构对象树），摘要算完后再拼包头，避免半包落盘。
 * 读：按记录流式解析，只在单条内构树，内存与总条数无关。
 */
object BackupArchive {

    private val gson = Gson()

    fun write(
        out: OutputStream,
        appVersionName: String,
        appVersionCode: Int,
        exportedAtMs: Long,
        sections: BackupSections,
        onProgress: (done: Int, total: Int) -> Unit,
    ) {
        val digest = BackupDigest()
        val dataBytes = ByteArrayOutputStream()
        val writer = JsonWriter(OutputStreamWriter(dataBytes, Charsets.UTF_8))
        val total = sections.total
        var done = 0

        fun advance() {
            done += 1
            onProgress(done, total)
        }

        writer.beginObject()

        writer.name(BackupProtocol.SECTION_PROGRESS).beginArray()
        for (row in sections.progress.sortedBy { it.articleId }) {
            writeProgress(writer, row, digest)
            advance()
        }
        writer.endArray()

        writer.name(BackupProtocol.SECTION_SCORES).beginArray()
        for (row in sections.scores.sortedWith(compareBy({ it.articleId }, { it.segmentIndex }))) {
            writeScore(writer, row, digest)
            advance()
        }
        writer.endArray()

        writer.name(BackupProtocol.SECTION_COMPLETIONS).beginArray()
        for (row in sections.completions.sortedWith(compareBy({ it.articleId }, { it.segmentIndex }))) {
            writeCompletion(writer, row, digest)
            advance()
        }
        writer.endArray()

        writer.name(BackupProtocol.SECTION_EVENTS).beginArray()
        for (row in sections.events.sortedWith(
            compareBy({ it.occurredAtMs }, { it.articleId }, { it.segmentIndex ?: -1 }),
        )) {
            writeEvent(writer, row, digest)
            advance()
        }
        writer.endArray()

        writer.name(BackupProtocol.SECTION_WORDS).beginArray()
        for (row in sections.words.sortedBy { it.word }) {
            writeWord(writer, row, digest)
            advance()
        }
        writer.endArray()

        writer.endObject()
        writer.close()

        val header = buildString {
            append('{')
            append('"').append(BackupProtocol.KEY_FORMAT).append("\":")
            append(gson.toJson(BackupProtocol.FORMAT)).append(',')
            append('"').append(BackupProtocol.KEY_SCHEMA_VERSION).append("\":")
            append(BackupProtocol.SCHEMA_VERSION).append(',')
            append('"').append(BackupProtocol.KEY_APP_VERSION_NAME).append("\":")
            append(gson.toJson(appVersionName)).append(',')
            append('"').append(BackupProtocol.KEY_APP_VERSION_CODE).append("\":")
            append(appVersionCode).append(',')
            append('"').append(BackupProtocol.KEY_EXPORTED_AT_MS).append("\":")
            append(exportedAtMs).append(',')
            append('"').append(BackupProtocol.KEY_COUNTS).append("\":")
            append(gson.toJson(sections.counts)).append(',')
            append('"').append(BackupProtocol.KEY_INTEGRITY).append("\":")
            append(gson.toJson(digest.hex())).append(',')
            append('"').append(BackupProtocol.KEY_DATA).append("\":")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        dataBytes.writeTo(out)
        out.write(CLOSING_BRACE)
        out.flush()
    }

    fun read(
        input: InputStream,
        visitor: BackupVisitor?,
        includeEvents: Boolean = true,
        progressTotal: Int = 0,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): BackupReadOutcome {
        val digest = BackupDigest()
        var format: String? = null
        var schemaVersion: Int? = null
        var appVersionName = ""
        var appVersionCode = 0
        var exportedAtMs = 0L
        var integrity: String? = null
        var declaredCounts: Map<String, Int>? = null
        val actual = intArrayOf(0, 0, 0, 0, 0)
        var unsupported = 0
        var done = 0

        fun advance() {
            done += 1
            onProgress(done, progressTotal)
        }

        try {
            JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                if (reader.peek() != com.google.gson.stream.JsonToken.BEGIN_OBJECT) {
                    return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
                }
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        BackupProtocol.KEY_FORMAT -> {
                            format = reader.nextString()
                            if (format != BackupProtocol.FORMAT) {
                                return BackupReadOutcome.Failed(BackupProblem.NOT_BACKUP)
                            }
                        }

                        BackupProtocol.KEY_SCHEMA_VERSION -> {
                            schemaVersion = reader.nextInt()
                            if (schemaVersion!! > BackupProtocol.SCHEMA_VERSION) {
                                return BackupReadOutcome.Failed(BackupProblem.VERSION_TOO_NEW)
                            }
                        }

                        BackupProtocol.KEY_APP_VERSION_NAME -> appVersionName = reader.nextString()
                        BackupProtocol.KEY_APP_VERSION_CODE -> appVersionCode = reader.nextInt()
                        BackupProtocol.KEY_EXPORTED_AT_MS -> exportedAtMs = reader.nextLong()
                        BackupProtocol.KEY_INTEGRITY -> integrity = reader.nextString()
                        BackupProtocol.KEY_COUNTS -> declaredCounts = readCounts(reader)
                        BackupProtocol.KEY_DATA -> readData(
                            reader = reader,
                            digest = digest,
                            visitor = visitor,
                            includeEvents = includeEvents,
                            actual = actual,
                            onUnsupported = { unsupported += 1 },
                            onRecord = { advance() },
                        )
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
        } catch (e: MalformedBackupException) {
            return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        } catch (e: com.google.gson.JsonParseException) {
            return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        } catch (e: java.io.IOException) {
            return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        } catch (e: IllegalStateException) {
            return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        } catch (e: NumberFormatException) {
            return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        }

        if (format == null || format != BackupProtocol.FORMAT) {
            return BackupReadOutcome.Failed(BackupProblem.NOT_BACKUP)
        }
        val version = schemaVersion ?: return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        if (version > BackupProtocol.SCHEMA_VERSION) {
            return BackupReadOutcome.Failed(BackupProblem.VERSION_TOO_NEW)
        }
        val expectedIntegrity = integrity ?: return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        val counts = declaredCounts ?: return BackupReadOutcome.Failed(BackupProblem.MALFORMED)
        if (digest.hex() != expectedIntegrity) {
            return BackupReadOutcome.Failed(BackupProblem.INTEGRITY_MISMATCH)
        }
        if (!countsMatch(counts, actual)) {
            return BackupReadOutcome.Failed(BackupProblem.COUNT_MISMATCH)
        }
        return BackupReadOutcome.Ok(
            header = BackupHeader(
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                exportedAtMs = exportedAtMs,
                integrity = expectedIntegrity,
                counts = counts,
            ),
            unsupported = unsupported,
        )
    }

    private fun readData(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        includeEvents: Boolean,
        actual: IntArray,
        onUnsupported: () -> Unit,
        onRecord: () -> Unit,
    ) {
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupProtocol.SECTION_PROGRESS -> readProgressSection(
                    reader, digest, visitor, actual, onRecord,
                )

                BackupProtocol.SECTION_SCORES -> readScoreSection(
                    reader, digest, visitor, actual, onRecord,
                )

                BackupProtocol.SECTION_COMPLETIONS -> readCompletionSection(
                    reader, digest, visitor, actual, onUnsupported, onRecord,
                )

                BackupProtocol.SECTION_EVENTS -> readEventSection(
                    reader, digest, visitor.takeIf { includeEvents }, actual, onUnsupported, onRecord,
                )

                BackupProtocol.SECTION_WORDS -> readWordSection(
                    reader, digest, visitor, actual, onRecord,
                )

                else -> reader.skipValue()
            }
        }
        reader.endObject()
    }

    private fun readProgressSection(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        actual: IntArray,
        onRecord: () -> Unit,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            val obj = JsonParser.parseReader(reader).asJsonObject
            val record = obj.toProgress()
            digest.addRecord(record.digestFields())
            actual[0] += 1
            visitor?.onProgressRecord(record)
            onRecord()
        }
        reader.endArray()
    }

    private fun readScoreSection(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        actual: IntArray,
        onRecord: () -> Unit,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            val obj = JsonParser.parseReader(reader).asJsonObject
            val record = obj.toScore()
            digest.addRecord(record.digestFields())
            actual[1] += 1
            visitor?.onScoreRecord(record)
            onRecord()
        }
        reader.endArray()
    }

    private fun readCompletionSection(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        actual: IntArray,
        onUnsupported: () -> Unit,
        onRecord: () -> Unit,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            val obj = JsonParser.parseReader(reader).asJsonObject
            val mode = obj.stringOrNull(BackupProtocol.KEY_MODE)
                ?.let { name -> CompletionMode.entries.firstOrNull { it.name == name } }
            val articleId = obj.nonBlank(BackupProtocol.KEY_ARTICLE_ID) ?: throw MalformedBackupException()
            val segmentIndex = obj.intOrNull(BackupProtocol.KEY_SEGMENT_INDEX)
                ?: throw MalformedBackupException()
            val completedAtMs = obj.longOrNull(BackupProtocol.KEY_COMPLETED_AT_MS)
                ?: throw MalformedBackupException()
            digest.addRecord(
                listOf(
                    articleId,
                    segmentIndex.toString(),
                    obj.stringOrNull(BackupProtocol.KEY_MODE),
                    completedAtMs.toString(),
                ),
            )
            actual[2] += 1
            if (mode == null) {
                onUnsupported()
            } else {
                visitor?.onCompletionRecord(
                    SegmentCompletion(
                        articleId = articleId,
                        segmentIndex = segmentIndex,
                        mode = mode,
                        completedAtMs = completedAtMs,
                    ),
                )
            }
            onRecord()
        }
        reader.endArray()
    }

    private fun readEventSection(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        actual: IntArray,
        onUnsupported: () -> Unit,
        onRecord: () -> Unit,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            val obj = JsonParser.parseReader(reader).asJsonObject
            val articleId = obj.nonBlank(BackupProtocol.KEY_ARTICLE_ID) ?: throw MalformedBackupException()
            val typeName = obj.stringOrNull(BackupProtocol.KEY_EVENT_TYPE) ?: throw MalformedBackupException()
            val segmentIndex = obj.optionalInt(BackupProtocol.KEY_SEGMENT_INDEX)
            val occurredAtMs = obj.longOrNull(BackupProtocol.KEY_OCCURRED_AT_MS)
                ?: throw MalformedBackupException()
            digest.addRecord(
                listOf(
                    articleId,
                    typeName,
                    segmentIndex?.toString(),
                    occurredAtMs.toString(),
                ),
            )
            actual[3] += 1
            val type = PracticeEventType.entries.firstOrNull { it.name == typeName }
            if (type == null) {
                onUnsupported()
            } else {
                visitor?.onEventRecord(
                    PracticeEvent(
                        articleId = articleId,
                        type = type,
                        segmentIndex = segmentIndex,
                        occurredAtMs = occurredAtMs,
                    ),
                )
            }
            onRecord()
        }
        reader.endArray()
    }

    private fun readCounts(reader: JsonReader): Map<String, Int> {
        val counts = linkedMapOf<String, Int>()
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            counts[name] = reader.nextInt()
        }
        reader.endObject()
        return counts
    }

    private fun countsMatch(declared: Map<String, Int>, actual: IntArray): Boolean =
        declared[BackupProtocol.SECTION_PROGRESS] == actual[0] &&
            declared[BackupProtocol.SECTION_SCORES] == actual[1] &&
            declared[BackupProtocol.SECTION_COMPLETIONS] == actual[2] &&
            declared[BackupProtocol.SECTION_EVENTS] == actual[3] &&
            // v1 备份没有 words 分区：缺失声明视为 0，实际也必须是 0。
            (declared[BackupProtocol.SECTION_WORDS] ?: 0) == actual[4]

    private fun readWordSection(
        reader: JsonReader,
        digest: BackupDigest,
        visitor: BackupVisitor?,
        actual: IntArray,
        onRecord: () -> Unit,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            val obj = JsonParser.parseReader(reader).asJsonObject
            val record = obj.toSavedWord()
            digest.addRecord(record.digestFields())
            actual[4] += 1
            visitor?.onWordRecord(record)
            onRecord()
        }
        reader.endArray()
    }

    private fun writeProgress(writer: JsonWriter, row: ArticleProgress, digest: BackupDigest) {
        writer.beginObject()
        writer.name(BackupProtocol.KEY_ARTICLE_ID).value(row.articleId)
        writer.name(BackupProtocol.KEY_LAST_SEGMENT_INDEX).value(row.lastSegmentIndex.toLong())
        writer.name(BackupProtocol.KEY_LAST_POSITION_MS).value(row.lastPositionMs)
        writer.name(BackupProtocol.KEY_COMPLETED).value(row.completed)
        writer.name(BackupProtocol.KEY_LAST_PRACTICED_AT_MS).value(row.lastPracticedAtMs)
        writer.name(BackupProtocol.KEY_COMPLETED_AT_MS)
        if (row.completedAtMs == null) writer.nullValue() else writer.value(row.completedAtMs)
        writer.name(BackupProtocol.KEY_TOTAL_SEGMENTS).value(row.totalSegments.toLong())
        writer.endObject()
        digest.addRecord(row.digestFields())
    }

    private fun writeScore(writer: JsonWriter, row: SegmentScore, digest: BackupDigest) {
        writer.beginObject()
        writer.name(BackupProtocol.KEY_ARTICLE_ID).value(row.articleId)
        writer.name(BackupProtocol.KEY_SEGMENT_INDEX).value(row.segmentIndex.toLong())
        writer.name(BackupProtocol.KEY_SENTENCE_SCORE).value(row.sentenceScore.toLong())
        writer.name(BackupProtocol.KEY_BAND).value(row.band.name)
        writer.name(BackupProtocol.KEY_WORDS).beginArray()
        for (word in row.words) {
            writer.beginObject()
            writer.name(BackupProtocol.KEY_WORD).value(word.word)
            writer.name(BackupProtocol.KEY_WORD_SCORE).value(word.score.toLong())
            writer.endObject()
        }
        writer.endArray()
        writer.name(BackupProtocol.KEY_SCORED_AT_MS).value(row.scoredAtMs)
        writer.endObject()
        digest.addRecord(row.digestFields())
    }

    private fun writeCompletion(writer: JsonWriter, row: SegmentCompletion, digest: BackupDigest) {
        writer.beginObject()
        writer.name(BackupProtocol.KEY_ARTICLE_ID).value(row.articleId)
        writer.name(BackupProtocol.KEY_SEGMENT_INDEX).value(row.segmentIndex.toLong())
        writer.name(BackupProtocol.KEY_MODE).value(row.mode.name)
        writer.name(BackupProtocol.KEY_COMPLETED_AT_MS).value(row.completedAtMs)
        writer.endObject()
        digest.addRecord(row.digestFields())
    }

    private fun writeEvent(writer: JsonWriter, row: PracticeEvent, digest: BackupDigest) {
        writer.beginObject()
        writer.name(BackupProtocol.KEY_ARTICLE_ID).value(row.articleId)
        writer.name(BackupProtocol.KEY_EVENT_TYPE).value(row.type.name)
        writer.name(BackupProtocol.KEY_SEGMENT_INDEX)
        if (row.segmentIndex == null) writer.nullValue() else writer.value(row.segmentIndex.toLong())
        writer.name(BackupProtocol.KEY_OCCURRED_AT_MS).value(row.occurredAtMs)
        writer.endObject()
        digest.addRecord(row.digestFields())
    }

    private fun writeWord(writer: JsonWriter, row: SavedWord, digest: BackupDigest) {
        writer.beginObject()
        writer.name(BackupProtocol.KEY_WORD_TEXT).value(row.word)
        writer.name(BackupProtocol.KEY_IPA_GB).value(row.ipaGb)
        writer.name(BackupProtocol.KEY_IPA_US).value(row.ipaUs)
        writer.name(BackupProtocol.KEY_MEANING).value(row.meaning)
        writer.name(BackupProtocol.KEY_SOURCE_ARTICLE_ID)
        if (row.sourceArticleId == null) {
            writer.nullValue()
        } else {
            writer.value(row.sourceArticleId)
        }
        writer.name(BackupProtocol.KEY_CREATED_AT_MS).value(row.createdAtMs)
        writer.endObject()
        digest.addRecord(row.digestFields())
    }

    private val CLOSING_BRACE = "}".toByteArray(Charsets.UTF_8)

    private class MalformedBackupException : RuntimeException()

    // 摘要字段顺序：写入与读取必须一致，且不包含由分数派生的 `band`。
    private fun ArticleProgress.digestFields(): List<String?> = listOf(
        articleId,
        lastSegmentIndex.toString(),
        lastPositionMs.toString(),
        if (completed) "1" else "0",
        lastPracticedAtMs.toString(),
        completedAtMs?.toString(),
        totalSegments.toString(),
    )

    private fun SegmentScore.digestFields(): List<String?> = buildList {
        add(articleId)
        add(segmentIndex.toString())
        add(sentenceScore.toString())
        add(words.size.toString())
        for (word in words) {
            add(word.word)
            add(word.score.toString())
        }
        add(scoredAtMs.toString())
    }

    private fun SegmentCompletion.digestFields(): List<String?> = listOf(
        articleId,
        segmentIndex.toString(),
        mode.name,
        completedAtMs.toString(),
    )

    private fun PracticeEvent.digestFields(): List<String?> = listOf(
        articleId,
        type.name,
        segmentIndex?.toString(),
        occurredAtMs.toString(),
    )

    private fun SavedWord.digestFields(): List<String?> = listOf(
        word,
        ipaGb,
        ipaUs,
        meaning,
        sourceArticleId,
        createdAtMs.toString(),
    )

    private fun JsonObject.toSavedWord(): SavedWord {
        val word = nonBlank(BackupProtocol.KEY_WORD_TEXT) ?: throw MalformedBackupException()
        return SavedWord(
            word = word,
            ipaGb = stringOrNull(BackupProtocol.KEY_IPA_GB).orEmpty(),
            ipaUs = stringOrNull(BackupProtocol.KEY_IPA_US).orEmpty(),
            meaning = stringOrNull(BackupProtocol.KEY_MEANING).orEmpty(),
            sourceArticleId = stringOrNull(BackupProtocol.KEY_SOURCE_ARTICLE_ID),
            createdAtMs = longOrNull(BackupProtocol.KEY_CREATED_AT_MS)
                ?: throw MalformedBackupException(),
        )
    }

    private fun JsonObject.toProgress(): ArticleProgress {
        val articleId = nonBlank(BackupProtocol.KEY_ARTICLE_ID) ?: throw MalformedBackupException()
        val lastSegmentIndex = intOrNull(BackupProtocol.KEY_LAST_SEGMENT_INDEX)
            ?: throw MalformedBackupException()
        val lastPositionMs = longOrNull(BackupProtocol.KEY_LAST_POSITION_MS)
            ?: throw MalformedBackupException()
        val completed = booleanOrNull(BackupProtocol.KEY_COMPLETED) ?: throw MalformedBackupException()
        val lastPracticedAtMs = longOrNull(BackupProtocol.KEY_LAST_PRACTICED_AT_MS)
            ?: throw MalformedBackupException()
        val completedAtMs = optionalLong(BackupProtocol.KEY_COMPLETED_AT_MS)
        val totalSegments = optionalInt(BackupProtocol.KEY_TOTAL_SEGMENTS) ?: 0
        return ArticleProgress(
            articleId = articleId,
            lastSegmentIndex = lastSegmentIndex,
            lastPositionMs = lastPositionMs,
            completed = completed,
            lastPracticedAtMs = lastPracticedAtMs,
            completedAtMs = completedAtMs,
            totalSegments = totalSegments,
        )
    }

    private fun JsonObject.toScore(): SegmentScore {
        val articleId = nonBlank(BackupProtocol.KEY_ARTICLE_ID) ?: throw MalformedBackupException()
        val segmentIndex = intOrNull(BackupProtocol.KEY_SEGMENT_INDEX) ?: throw MalformedBackupException()
        val sentenceScore = intOrNull(BackupProtocol.KEY_SENTENCE_SCORE)
            ?: throw MalformedBackupException()
        val scoredAtMs = longOrNull(BackupProtocol.KEY_SCORED_AT_MS) ?: throw MalformedBackupException()
        val words = readWords(get(BackupProtocol.KEY_WORDS))
        return SegmentScore(
            articleId = articleId,
            segmentIndex = segmentIndex,
            sentenceScore = sentenceScore,
            band = ScoreBand.of(sentenceScore),
            words = words.map { WordScoreView(it.first, it.second, ScoreBand.of(it.second)) },
            scoredAtMs = scoredAtMs,
        )
    }

    /** `words` 正常形态是数组；兼容早期实验产出的「转义字符串」形态。 */
    private fun readWords(element: JsonElement?): List<Pair<String, Int>> {
        val array = when {
            element == null || !element.isJsonArray -> legacyWords(element)
            else -> element.asJsonArray
        }
        val words = mutableListOf<Pair<String, Int>>()
        for (item in array) {
            if (!item.isJsonObject) throw MalformedBackupException()
            val obj = item.asJsonObject
            val word = obj.stringOrNull(BackupProtocol.KEY_WORD) ?: throw MalformedBackupException()
            val score = obj.intOrNull(BackupProtocol.KEY_WORD_SCORE) ?: throw MalformedBackupException()
            words += word to score
        }
        return words
    }

    private fun legacyWords(element: JsonElement?): JsonArray {
        if (element == null || !element.isJsonPrimitive || !element.asJsonPrimitive.isString) {
            throw MalformedBackupException()
        }
        return try {
            JsonParser.parseString(element.asString).asJsonArray
        } catch (e: RuntimeException) {
            throw MalformedBackupException()
        }
    }

    private fun JsonObject.nonBlank(key: String): String? =
        stringOrNull(key)?.takeIf { it.isNotBlank() }

    private fun JsonObject.stringOrNull(key: String): String? {
        val element = get(key) ?: return null
        if (element.isJsonNull || !element.isJsonPrimitive) return null
        return element.asString
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val element = get(key) ?: return null
        if (!element.isJsonPrimitive) return null
        return try {
            element.asInt
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val element = get(key) ?: return null
        if (!element.isJsonPrimitive) return null
        return try {
            element.asLong
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun JsonObject.booleanOrNull(key: String): Boolean? {
        val element = get(key) ?: return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isBoolean) return null
        return element.asBoolean
    }

    private fun JsonObject.optionalInt(key: String): Int? {
        val element = get(key) ?: return null
        if (element.isJsonNull) return null
        return intOrNull(key) ?: throw MalformedBackupException()
    }

    private fun JsonObject.optionalLong(key: String): Long? {
        val element = get(key) ?: return null
        if (element.isJsonNull) return null
        return longOrNull(key) ?: throw MalformedBackupException()
    }
}