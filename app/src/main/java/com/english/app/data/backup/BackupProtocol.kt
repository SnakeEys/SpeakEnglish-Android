package com.english.app.data.backup

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 备份文件协议常量与规范化摘要。
 *
 * `SCHEMA_VERSION` 与 [com.english.app.data.library.LibraryDatabase.DATABASE_VERSION] 正交：
 * 前者约束文件格式，后者约束本地库结构，两者不互相推导。
 */
object BackupProtocol {

    const val FORMAT = "speakenglish.backup"
    const val SCHEMA_VERSION = 2
    const val MIME_TYPE = "application/json"

    const val SECTION_PROGRESS = "progress"
    const val SECTION_SCORES = "scores"
    const val SECTION_COMPLETIONS = "completions"
    const val SECTION_EVENTS = "events"
    const val SECTION_WORDS = "words"

    const val KEY_FORMAT = "format"
    const val KEY_SCHEMA_VERSION = "schema_version"
    const val KEY_APP_VERSION_NAME = "app_version_name"
    const val KEY_APP_VERSION_CODE = "app_version_code"
    const val KEY_EXPORTED_AT_MS = "exported_at_ms"
    const val KEY_COUNTS = "counts"
    const val KEY_INTEGRITY = "integrity"
    const val KEY_DATA = "data"

    const val KEY_ARTICLE_ID = "article_id"
    const val KEY_LAST_SEGMENT_INDEX = "last_segment_index"
    const val KEY_LAST_POSITION_MS = "last_position_ms"
    const val KEY_COMPLETED = "completed"
    const val KEY_LAST_PRACTICED_AT_MS = "last_practiced_at_ms"
    const val KEY_COMPLETED_AT_MS = "completed_at_ms"
    const val KEY_TOTAL_SEGMENTS = "total_segments"
    const val KEY_SEGMENT_INDEX = "segment_index"
    const val KEY_SENTENCE_SCORE = "sentence_score"
    const val KEY_BAND = "band"
    const val KEY_WORDS = "words"
    const val KEY_WORD = "w"
    const val KEY_WORD_SCORE = "s"
    const val KEY_SCORED_AT_MS = "scored_at_ms"
    const val KEY_MODE = "mode"
    const val KEY_EVENT_TYPE = "event_type"
    const val KEY_OCCURRED_AT_MS = "occurred_at_ms"
    const val KEY_WORD_TEXT = "word"
    const val KEY_IPA_GB = "ipa_gb"
    const val KEY_IPA_US = "ipa_us"
    const val KEY_MEANING = "meaning"
    const val KEY_SOURCE_ARTICLE_ID = "source_article_id"
    const val KEY_CREATED_AT_MS = "created_at_ms"

    const val FILE_NAME_PREFIX = "speakenglish-backup-"
    const val FILE_NAME_SUFFIX = ".json"
    private const val FILE_TIME_PATTERN = "yyyyMMdd-HHmmss"

    /** 文件名里的时间只为方便人读，权威时间戳在包内 `exported_at_ms`。 */
    fun defaultFileName(nowMs: Long): String {
        val format = SimpleDateFormat(FILE_TIME_PATTERN, Locale.US)
        return FILE_NAME_PREFIX + format.format(Date(nowMs)) + FILE_NAME_SUFFIX
    }
}

/**
 * 规范化摘要：逐条记录按「字段长度 + `:` + 字段字节」拼接，记录之间用 `|` 分隔。
 *
 * 与 JSON 空白、键顺序无关；空值单独标记，避免与空字符串撞车。
 * 导出与导入共用同一套字段顺序，任何字段改动都会命中完整性校验。
 */
class BackupDigest {

    private val sha = MessageDigest.getInstance("SHA-256")

    fun addRecord(fields: List<String?>) {
        for (field in fields) {
            if (field == null) {
                sha.update(NULL_MARKER)
            } else {
                val bytes = field.toByteArray(Charsets.UTF_8)
                sha.update(bytes.size.toString().toByteArray(Charsets.UTF_8))
                sha.update(SEPARATOR)
                sha.update(bytes)
            }
            sha.update(FIELD_END)
        }
    }

    fun hex(): String {
        val bytes = sha.digest()
        val builder = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            builder.append(HEX[value shr 4])
            builder.append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    private companion object {
        val SEPARATOR = byteArrayOf(':'.code.toByte())
        val FIELD_END = byteArrayOf('|'.code.toByte())
        val NULL_MARKER = "-1:".toByteArray(Charsets.UTF_8)
        const val HEX = "0123456789abcdef"
    }
}