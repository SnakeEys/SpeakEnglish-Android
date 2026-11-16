package com.english.app.data.library

import java.io.File
import java.security.MessageDigest

/** filesDir 下的缓存文件命名规则：library.json、lrc/<sha>.lrc、audio/<sha>.mp3、text/<sha>.txt。 */
object CacheFiles {
    fun lrcFile(filesDir: File, url: String): File = File(File(filesDir, "lrc"), sha256Hex(url) + ".lrc")

    fun audioFile(filesDir: File, url: String): File = File(File(filesDir, "audio"), sha256Hex(url) + ".mp3")

    fun textFile(filesDir: File, url: String): File = File(File(filesDir, "text"), sha256Hex(url) + ".txt")

    fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
