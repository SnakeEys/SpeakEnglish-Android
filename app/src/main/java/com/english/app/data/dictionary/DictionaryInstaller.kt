package com.english.app.data.dictionary

import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * 词典安装：解压 staging → 必需文件与 `PRAGMA quick_check` → 版本校验 → 关闭旧连接 → 原子替换。
 *
 * 安装前调用方必须停止使用旧的 [SQLiteDatabase]（[DictionaryRepository.close]）。
 * 失败保留旧版本目录不动。
 */
class DictionaryInstaller(private val filesDir: File) {

    fun installFromZip(zip: File, manifest: DictionaryManifest): DictionaryInstallResult {
        if (!zip.isFile) return DictionaryInstallResult.Failed("词典包不存在")
        if (manifest.sizeBytes > 0 && zip.length() != manifest.sizeBytes) {
            return DictionaryInstallResult.Failed("词典包大小不符")
        }
        val actualSha = sha256Of(zip)
        if (!actualSha.equals(manifest.sha256, ignoreCase = true)) {
            return DictionaryInstallResult.Failed("词典包校验失败")
        }
        val staging = DictionaryFiles.stagingDir(filesDir)
        staging.deleteRecursively()
        staging.mkdirs()
        val db = unzipDictionary(zip, staging)
            ?: return DictionaryInstallResult.Failed("词典包结构不合法")
        if (!validateDatabase(db, manifest.version)) {
            staging.deleteRecursively()
            return DictionaryInstallResult.Failed("词典数据库校验失败")
        }
        return try {
            File(staging, DictionaryFiles.VERSION_FILE).writeText(manifest.version.toString())
            swapIntoPlace(staging)
            DictionaryInstallResult.Ready(manifest.version)
        } catch (e: IOException) {
            Log.w(TAG, "词典安装失败", e)
            staging.deleteRecursively()
            DictionaryInstallResult.Failed(e.message ?: "词典安装失败")
        }
    }

    /** 安装来自 assets 的 fixture（debug 变体）。 */
    fun installFromDatabase(dbFile: File, version: Int): DictionaryInstallResult {
        if (!dbFile.isFile) return DictionaryInstallResult.Failed("未找到内置词典")
        val staging = DictionaryFiles.stagingDir(filesDir)
        staging.deleteRecursively()
        staging.mkdirs()
        val target = File(staging, DictionaryFiles.DB_FILE)
        dbFile.copyTo(target, overwrite = true)
        if (!validateDatabase(target, version)) {
            staging.deleteRecursively()
            return DictionaryInstallResult.Failed("内置词典校验失败")
        }
        return try {
            File(staging, DictionaryFiles.VERSION_FILE).writeText(version.toString())
            swapIntoPlace(staging)
            DictionaryInstallResult.Ready(version)
        } catch (e: IOException) {
            staging.deleteRecursively()
            DictionaryInstallResult.Failed(e.message ?: "词典安装失败")
        }
    }

    /** 只读打开 + `PRAGMA quick_check` + `meta.dictionary_version` 对齐。 */
    fun validateDatabase(dbFile: File, expectedVersion: Int): Boolean {
        var database: SQLiteDatabase? = null
        return try {
            database = SQLiteDatabase.openDatabase(
                dbFile.path,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            val quickOk = database.rawQuery("PRAGMA quick_check", null).use { cursor ->
                cursor.moveToFirst() && cursor.getString(0) == "ok"
            }
            if (!quickOk) return false
            val version = database.rawQuery(
                "SELECT value FROM meta WHERE key = 'dictionary_version'",
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() else null
            }
            version == expectedVersion
        } catch (e: Exception) {
            Log.w(TAG, "词典数据库校验异常", e)
            false
        } finally {
            database?.close()
        }
    }

    private fun swapIntoPlace(staging: File) {
        val target = DictionaryFiles.dictionaryDir(filesDir)
        val backup = File(filesDir, "${DictionaryFiles.DICTIONARY_DIR}-backup")
        backup.deleteRecursively()
        if (target.exists() && !target.renameTo(backup)) {
            throw IOException("旧词典目录无法移动")
        }
        if (!staging.renameTo(target)) {
            // 回滚旧目录，避免留下空词典。
            backup.renameTo(target)
            throw IOException("词典目录替换失败")
        }
        backup.deleteRecursively()
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TAG = "DictionaryInstaller"
    }
}