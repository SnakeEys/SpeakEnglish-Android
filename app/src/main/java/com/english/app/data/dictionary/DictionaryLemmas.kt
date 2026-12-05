package com.english.app.data.dictionary

import java.util.zip.ZipFile

/**
 * 词形回退候选：原词 → 小写 → 常见屈折还原。
 *
 * 不引入词形库；只覆盖计划要求的「简单词形还原」：所有格、复数、-ed/-ing。
 */
object DictionaryLemmas {

    fun candidates(word: String): List<String> {
        val base = word.lowercase()
        val result = LinkedHashSet<String>()
        result += base
        if (base.endsWith("'s")) result += base.dropLast(2)
        if (base.endsWith("’s")) result += base.dropLast(2)
        when {
            base.endsWith("ies") && base.length > 4 -> result += base.dropLast(3) + "y"
            base.endsWith("es") && base.length > 3 -> {
                result += base.dropLast(2)
                result += base.dropLast(1)
            }
            base.endsWith("s") && base.length > 3 -> result += base.dropLast(1)
        }
        when {
            base.endsWith("ied") && base.length > 4 -> result += base.dropLast(3) + "y"
            base.endsWith("ed") && base.length > 3 -> {
                result += base.dropLast(2)
                result += base.dropLast(1)
                if (base.length > 4 && base[base.length - 3] == base[base.length - 4]) {
                    result += base.dropLast(3)
                }
            }
        }
        if (base.endsWith("ing") && base.length > 4) {
            result += base.dropLast(3)
            result += base.dropLast(3) + "e"
            if (base.length > 5 && base[base.length - 4] == base[base.length - 5]) {
                result += base.dropLast(4)
            }
        }
        return result.toList()
    }
}

/**
 * 解压词典包：只接受 `dictionary.db` 单一文件，拒绝目录与绝对路径（zip-slip）。
 *
 * @return 解压出的 DB 文件；包内缺少必需文件或路径非法时返回 null。
 */
internal fun unzipDictionary(zipFile: java.io.File, targetDir: java.io.File): java.io.File? {
    if (!zipFile.isFile) return null
    targetDir.mkdirs()
    return try {
        ZipFile(zipFile).use { zip ->
            var extracted: java.io.File? = null
            for (entry in zip.entries()) {
                if (entry.isDirectory) return null
                val name = entry.name.replace('\\', '/')
                if (name.contains("..") || name.startsWith("/")) return null
                if (name != DictionaryFiles.DB_FILE) return null
                val out = java.io.File(targetDir, DictionaryFiles.DB_FILE)
                zip.getInputStream(entry).use { input ->
                    out.outputStream().use { sink -> input.copyTo(sink) }
                }
                extracted = out
            }
            extracted?.takeIf { it.isFile && it.length() > 0 }
        }
    } catch (e: java.io.IOException) {
        null
    } catch (e: java.util.zip.ZipException) {
        null
    }
}