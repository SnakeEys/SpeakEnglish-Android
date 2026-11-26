package com.english.app.data.pronunciation

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * 模型包解压：先清空 staging，再逐条目解压并做 zip-slip 校验，最后校验必需文件齐备。
 *
 * zip 内允许模型文件位于唯一一层子目录中（按 `model_version.txt` 定位并上移，最多两层）。
 */
object ModelUnzipper {

    fun unzipInto(zip: File, staging: File): Result<Unit> = try {
        staging.deleteRecursively()
        staging.mkdirs()
        extract(zip, staging)
        flattenModelDirectory(staging)
        val missing = ModelFiles.REQUIRED.filterNot { File(staging, it).isFile }
        if (missing.isEmpty()) {
            Result.success(Unit)
        } else {
            staging.deleteRecursively()
            Result.failure(IOException("模型包缺少文件：${missing.joinToString()}"))
        }
    } catch (e: IOException) {
        staging.deleteRecursively()
        Result.failure(e)
    } catch (e: SecurityException) {
        staging.deleteRecursively()
        Result.failure(e)
    }

    private fun extract(zip: File, staging: File) {
        val root = staging.canonicalFile
        ZipFile(zip).use { archive ->
            val entries = archive.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val target = File(staging, entry.name)
                if (!target.canonicalPath.startsWith(root.path)) {
                    throw IOException("模型包路径非法：${entry.name}")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                    continue
                }
                target.parentFile?.mkdirs()
                archive.getInputStream(entry).use { input ->
                    target.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }

    /** 根目录已含版本文件时不动；否则沿唯一的子目录向下找，最多 [MAX_FLATTEN_DEPTH] 层。 */
    private fun flattenModelDirectory(staging: File) {
        if (File(staging, ModelFiles.VERSION_FILE).isFile) return
        var current = staging
        repeat(MAX_FLATTEN_DEPTH) {
            val dirs = current.listFiles()?.filter { it.isDirectory } ?: emptyList()
            val files = current.listFiles()?.filter { !it.isDirectory } ?: emptyList()
            if (dirs.size != 1 || files.isNotEmpty()) {
                throw IOException("模型包结构不正确")
            }
            current = dirs.single()
            if (File(current, ModelFiles.VERSION_FILE).isFile) {
                moveChildrenTo(current, staging)
                deleteEmptyChain(current, staging)
                return
            }
        }
        throw IOException("模型包结构不正确")
    }

    private fun moveChildrenTo(from: File, to: File) {
        val children = from.listFiles() ?: return
        for (child in children) {
            val target = File(to, child.name)
            if (!child.renameTo(target)) {
                child.copyRecursively(target, overwrite = true)
                child.deleteRecursively()
            }
        }
    }

    /** 上移后删掉残留的空子目录链。 */
    private fun deleteEmptyChain(from: File, stopAt: File) {
        var dir: File? = from
        while (dir != null && dir != stopAt) {
            val parent: File? = dir.parentFile
            dir.delete()
            dir = parent
        }
    }

    private const val MAX_FLATTEN_DEPTH = 2
}
