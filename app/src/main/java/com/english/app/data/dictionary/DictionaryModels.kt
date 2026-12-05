package com.english.app.data.dictionary

import com.google.gson.JsonParser
import java.io.File

/** 远端词典清单：版本、整包 SHA-256 与字节数。 */
data class DictionaryManifest(
    val version: Int,
    val sha256: String,
    val sizeBytes: Long,
)

object DictionaryManifestParser {

    /** 解析失败或字段缺失抛 [IllegalArgumentException]。 */
    fun parse(json: String): DictionaryManifest {
        val root = JsonParser.parseString(json).asJsonObject
        val version = root.get("version").asInt
        val sha256 = root.get("sha256").asString
        val size = root.get("size").asLong
        require(version > 0) { "词典版本非法: $version" }
        require(sha256.length == 64) { "sha256 非法: $sha256" }
        require(size > 0) { "词典大小非法: $size" }
        return DictionaryManifest(version, sha256.lowercase(), size)
    }
}

/** 词典安装结果。 */
sealed interface DictionaryInstallResult {
    data class Ready(val version: Int) : DictionaryInstallResult
    data class Failed(val reason: String) : DictionaryInstallResult
}

/** UI 消费的词典状态。 */
sealed interface DictionaryState {
    data object NotInstalled : DictionaryState
    data class Downloading(val percent: Int) : DictionaryState
    data object Installing : DictionaryState
    data class Ready(val version: Int) : DictionaryState
    data class Failed(val message: String) : DictionaryState
}

/** 查词结果：命中/未命中/词典未就绪。 */
sealed interface LookupOutcome {
    data class Found(val meaning: String) : LookupOutcome
    data object NotFound : LookupOutcome
    data class NotReady(val state: DictionaryState) : LookupOutcome
}

/** 词典文件布局：`filesDir/dictionary/` 为安装目录，staging 与下载目录为临时区。 */
object DictionaryFiles {

    const val DICTIONARY_DIR = "dictionary"
    const val STAGING_DIR = "dictionary-staging"
    const val DOWNLOAD_DIR = "dictionary-download"
    const val DB_FILE = "dictionary.db"
    const val VERSION_FILE = "version.txt"
    const val ZIP_FILE = "dictionary.zip"
    const val PART_FILE = "dictionary.zip.part"

    fun dictionaryDir(filesDir: File): File = File(filesDir, DICTIONARY_DIR)
    fun stagingDir(filesDir: File): File = File(filesDir, STAGING_DIR)
    fun downloadDir(filesDir: File): File = File(filesDir, DOWNLOAD_DIR)
    fun dbFile(dir: File): File = File(dir, DB_FILE)

    fun localVersion(filesDir: File): Int? {
        val file = File(dictionaryDir(filesDir), VERSION_FILE)
        if (!file.isFile) return null
        return file.readText().trim().toIntOrNull()
    }

    /** 必需文件齐备（版本文件在安装时写入）。 */
    fun isInstalled(filesDir: File): Boolean {
        val dir = dictionaryDir(filesDir)
        return File(dir, DB_FILE).isFile && File(dir, VERSION_FILE).isFile
    }
}

object DictionaryRemote {
    const val BASE_URL =
        "https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/dictionary/"
    const val MANIFEST_FILE = "dictionary_manifest.json"

    fun manifestUrl(): String = BASE_URL + MANIFEST_FILE
    fun zipUrl(): String = BASE_URL + DictionaryFiles.ZIP_FILE
}